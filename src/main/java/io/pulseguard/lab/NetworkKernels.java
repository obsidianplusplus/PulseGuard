package io.pulseguard.lab;

import java.io.*;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.*;
import java.util.*;
import java.util.function.*;
import java.util.zip.Deflater;

/**
 * Explicit, synchronous operations on caller-owned snapshots. No packet listeners, server
 * hooks, asynchronous tasks or retained server data. Names refer to the catalog in the wiki.
 * Arrays, buffers and scratch objects must not alias or change during calls. An incomplete
 * operation may have emitted a prefix. Publish a private result only after success.
 */
public final class NetworkKernels {
    private NetworkKernels() {}

    private static void need(boolean condition) {
        if (!condition) throw new IllegalArgumentException("invalid network data or workspace");
    }

    private static final VarHandle LONG_BE = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.BIG_ENDIAN);
    private static final VarHandle INT_BE = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.BIG_ENDIAN);

    /** N001. Low 32 bits carry the value, high 32 bits the absolute next offset. */
    static long readVarInt(byte[] data, int at, int limit) throws EOFException {
        Objects.checkFromToIndex(at, limit, data.length);
        if (at == limit) throw new EOFException();
        int first = data[at++];
        if (first >= 0) return ((long) at << 32) | first;
        if (at == limit) throw new EOFException();
        int second = data[at++], value = (first & 127) | ((second & 127) << 7);
        if (second >= 0) return ((long) at << 32) | value;
        for (int shift = 14; shift <= 28; shift += 7) {
            if (at == limit) throw new EOFException();
            int b = data[at++];
            value |= (b & 127) << shift;
            if (b >= 0) return ((long) at << 32) | Integer.toUnsignedLong(value);
        }
        throw new IllegalArgumentException("VarInt too long");
    }

    @FunctionalInterface public interface Slice { void accept(int offset, int length); }

    /** N002. Emit complete frame ranges only, retaining any partial prefix at the returned index. */
    static int scanFrames(byte[] src, int begin, int end, int maxPayload, Slice sink) {
        Objects.checkFromToIndex(begin, end, src.length);
        Objects.requireNonNull(sink);
        need(maxPayload >= 0);
        while (begin < end) {
            int pos = begin, len = 0;
            for (int shift = 0; ; shift += 7) {
                if (pos == end) return begin;
                int b = src[pos++];
                len |= (b & 127) << shift;
                if (b >= 0) break;
                need(shift < 14);
            }
            need(len <= maxPayload);
            if (len > end - pos) return begin;
            if (len != 0) sink.accept(pos, len);
            begin = pos + len;
        }
        return begin;
    }

    /** N003. Byte count for String.getBytes(UTF_8), including '?' replacement for unpaired surrogates. */
    static long utf8Length(String text) {
        long n = text.length();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < 128) continue;
            if (c < 2048) n++;
            else if (!Character.isSurrogate(c)) n += 2;
            else if (Character.isHighSurrogate(c) && i + 1 < text.length()
                    && Character.isLowSurrogate(text.charAt(i + 1))) { n += 2; i++; }
        }
        return n;
    }

    /** N004. Reserve three bytes ahead of a finished body. Prepend its length and return the actual start. */
    static int prependFrame(byte[] output, int body, int length) {
        Objects.checkFromIndexSize(body, length, output.length);
        need(body >= 3 && length < (1 << 21));
        int start = body - (length < 128 ? 1 : length < 16384 ? 2 : 3);
        for (int p = start; p < body - 1; p++) {
            output[p] = (byte) (length | 128);
            length >>>= 7;
        }
        output[body - 1] = (byte) length;
        return start;
    }

    /** N005. Compress a sequence of outgoing slices as one zlib stream with bounded temporary space.
     * Use a dedicated standard zlib Deflater, closed by the caller. Input positions are consumed. */
    static void deflateSlices(ByteBuffer[] slices, Deflater deflater, byte[] scratch, OutputStream out)
            throws IOException {
        need(scratch.length > 0);
        Objects.requireNonNull(out);
        deflater.reset();
        try {
            for (ByteBuffer buf : slices) {
                if (!buf.hasRemaining()) continue;
                deflater.setInput(buf);
                while (!deflater.needsInput()) {
                    int written = deflater.deflate(scratch);
                    if (written != 0) out.write(scratch, 0, written);
                }
            }
            deflater.finish();
            while (!deflater.finished()) {
                int written = deflater.deflate(scratch);
                if (written != 0) out.write(scratch, 0, written);
            }
        } finally {
            deflater.reset();
        }
    }

    /** N006. Linear merge over two strictly increasing sets of numeric watcher IDs. */
    static void watcherDelta(int[] oldIds, int[] newIds, IntConsumer removed, IntConsumer added) {
        int a = 0, b = 0;
        while (a < oldIds.length && b < newIds.length) {
            int before = oldIds[a], after = newIds[b];
            if (before < after) { removed.accept(before); a++; }
            else if (before > after) { added.accept(after); b++; }
            else { a++; b++; }
        }
        while (a < oldIds.length) removed.accept(oldIds[a++]);
        while (b < newIds.length) added.accept(newIds[b++]);
    }

    /** N007. Consume a 255-field metadata mask in wire order without touching the caller's dirty state. */
    static int dirtyMetadata(long[] words, IntConsumer field) {
        need(words.length == 4 && words[3] >= 0);
        int count = 0;
        for (int k = 0; k < 4; k++) {
            long bits = words[k];
            while (bits != 0) {
                field.accept((k << 6) + Long.numberOfTrailingZeros(bits));
                count++;
                bits &= bits - 1;
            }
        }
        return count;
    }

    private static final byte[] DARK = new byte[2048];

    /** N008. Return masks for available nonzero and all-zero light payloads. Null denotes missing. */
    public record LightMasks(long data, long empty) {}
    static LightMasks lightMasks(byte[][] layers, long requested) {
        need(layers.length <= 64);
        long data = 0, empty = 0;
        for (int i = 0; i < layers.length; i++) {
            long flag = 1L << i;
            if ((requested & flag) == 0 || layers[i] == null) continue;
            need(layers[i].length == 2048);
            if (Arrays.equals(DARK, layers[i])) empty |= flag;
            else data |= flag;
        }
        return new LightMasks(data, empty);
    }

    /** N009. Select an inclusive local XYZ window from a plugin's own packed XZY snapshot.
     * Widen nibbles to isolated lanes before subtraction. Keep duplicates and encounter order.
     * Only use for regional queries. Never suppress required server or anti-xray updates. */
    static int sectionWindow(short[] local, int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ, int[] indices) {
        need(indices.length>=local.length && minX>=0 && minX<=maxX && maxX<16
                && minY>=0 && minY<=maxY && maxY<16 && minZ>=0 && minZ<=maxZ && maxZ<16);
        int lower=(minX<<16)|(minZ<<8)|minY;
        int upper=(maxX<<16)|(maxZ<<8)|maxY;
        int guards=0x101010, used=0;
        for(int i=0;i<local.length;i++){
            int p=local[i];
            need(p>=0 && p<4096);
            int lanes=((p&0xf00)<<8)|((p&0xf0)<<4)|(p&15);
            int above=(lanes|guards)-lower;
            int below=(upper|guards)-lanes;
            if((above & below & guards)==guards)indices[used++]=i;
        }
        return used;
    }

    /** N010. Unaligned, big-endian bulk UUID payload. Count prefix belongs to the caller. */
    static int writeUuids(UUID[] values, byte[] dst, int offset) {
        Objects.checkFromIndexSize(offset, Math.multiplyExact(values.length, 16), dst.length);
        for (UUID id : values) {
            LONG_BE.set(dst, offset, id.getMostSignificantBits());
            LONG_BE.set(dst, offset + 8, id.getLeastSignificantBits());
            offset += 16;
        }
        return offset;
    }

    /** N011. Pack a YZX-ordered expanded 16-cube into the low-first nibble layout. */
    static void packLight(byte[] source, byte[] payload, int offset) {
        need(source.length == 4096 && source != payload);
        Objects.checkFromIndexSize(offset, 2048, payload.length);
        for (int i = 0; i < source.length; i += 8) {
            int a=source[i], b=source[i+1], c=source[i+2], d=source[i+3];
            int e=source[i+4], f=source[i+5], g=source[i+6], h=source[i+7];
            need(((a|b|c|d|e|f|g|h) & ~15) == 0);
            INT_BE.set(payload, offset, ((a | (b << 4)) << 24) | ((c | (d << 4)) << 16)
                    | ((e | (f << 4)) << 8) | g | (h << 4));
            offset += 4;
        }
    }

    public record Rectangle(int x, int y, int width, int height) {}
    /** N012. Exact changed pixel bounds of two custom 128-square map snapshots. Null if identical. */
    static Rectangle mapDamage(byte[] before, byte[] after) {
        need(before.length == 16384 && after.length == 16384);
        int first = Arrays.mismatch(before, after);
        if (first < 0) return null;
        int top = first >>> 7, left = first & 127, right = left, bottom = top;
        for (int y = top; y < 128; y++) {
            int base = y << 7;
            int start = Arrays.mismatch(before, base, base+128, after, base, base+128);
            if (start < 0) continue;
            bottom = y;
            left = Math.min(left, start);
            if (right < 127) {
                for (int x = 127; x > right; x--) {
                    if (before[base+x] != after[base+x]) { right = x; break; }
                }
            }
        }
        return new Rectangle(left, top, right-left+1, bottom-top+1);
    }

    /** N013. Cache only the caller's fixed movement base. Returns XYZ shorts in low 48 bits,
     * or -1 for absolute movement. Caller still decides if relative motion is allowed. */
    public record MovementBase(long x, long y, long z) {
        public MovementBase {
            need(x >= -(1L<<60) && x <= (1L<<60) && y >= -(1L<<60) && y <= (1L<<60)
                    && z >= -(1L<<60) && z <= (1L<<60));
        }
        public long delta(double tx, double ty, double tz) {
            long dx = fixed(tx) - x, dy = fixed(ty) - y, dz = fixed(tz) - z;
            if (dx != (short)dx || dy != (short)dy || dz != (short)dz) return -1;
            return ((dx & 65535L) << 32) | ((dy & 65535L) << 16) | (dz & 65535L);
        }
    }
    private static long fixed(double x) {
        need(Math.abs(x) <= (1L << 48));
        return Math.round(x * 4096.0);
    }
    static MovementBase movementBase(double x, double y, double z) {
        return new MovementBase(fixed(x), fixed(y), fixed(z));
    }

    /** N014. Spatial pruning on a single-world, ascending-X snapshot of finite world coordinates.
     * Emits strict sphere hits in snapshot order. Apply visibility and permissions separately. */
    static void nearbyReceivers(double[] xs, double[] ys, double[] zs,
            double x, double y, double z, double radius, IntConsumer emit) {
        need(xs.length == ys.length && ys.length == zs.length && radius >= 0 && Double.isFinite(radius)
                && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z));
        int lo=0, hi=xs.length;
        while (lo<hi) {
            int mid=(lo+hi)>>>1;
            if (xs[mid] - x < -radius) lo=mid+1; else hi=mid;
        }
        double squared=radius*radius;
        for(int i=lo; i<xs.length; i++) {
            double dx=xs[i]-x;
            if (dx>radius) break;
            double dy=ys[i]-y, dz=zs[i]-z;
            if (dx*dx+dy*dy+dz*dz < squared) emit.accept(i);
        }
    }

    /** N015. Plan consecutive gathering-write ranges. Explicit barriers are after the given index.
     * A single payload larger than the preferred budget stays whole. No write is deferred. */
    static void gatherRanges(int[] sizes, BitSet barriers, int bytes, int vectors, Slice emit) {
        need(bytes>0 && vectors>0);
        int first=0, used=0;
        for (int i=0;i<sizes.length;i++) {
            int n=sizes[i];
            need(n>=0);
            if (i>first && (n>bytes-used || i-first==vectors || barriers.get(i-1))) {
                emit.accept(first,i-first);
                first=i;
                used=0;
            }
            used+=n;
        }
        if (first < sizes.length) emit.accept(first,sizes.length-first);
    }

    /** N016. Use exact immutable content versions to skip stable ranges, then compare replaced values.
     * Each version must change on any mutation. Not for hashes, mutable references or ordinary item IDs. */
    static <T> int slotChanges(long[] previous, long[] current, IntFunction<T> oldValue,
            IntFunction<T> newValue, BiPredicate<T,T> equivalent, IntConsumer changed) {
        need(previous.length == current.length);
        int n = current.length, updates = 0;
        for (int i=0; i<n; ) {
            int offset = Arrays.mismatch(previous,i,n,current,i,n);
            if (offset<0) break;
            i += offset;
            if (!equivalent.test(oldValue.apply(i),newValue.apply(i))) {
                changed.accept(i);
                updates++;
            }
            i++;
        }
        return updates;
    }

    /** N017. Per-call encoding cache for an approved audience already partitioned by ALL context.
     * Reuses immutable values only. Negative variant excludes a viewer. Never share personalized bytes. */
    static <T> void broadcastVariants(int[] variantByViewer, int variants,
            IntFunction<T> encode, BiConsumer<Integer,T> send) {
        need(variants>=0 && variants<=65536);
        Object[] encoded = new Object[variants];
        for (int i=0; i<variantByViewer.length; i++) {
            int key=variantByViewer[i];
            if (key<0) continue;
            need(key<variants);
            if(encoded[key]==null) encoded[key]=Objects.requireNonNull(encode.apply(key));
            @SuppressWarnings("unchecked") T item=(T)encoded[key];
            send.accept(i,item);
        }
    }

    /** N018. Partial UTF-16 filter mask only. Full suppression stays a separate policy. */
    static String maskRuns(String text, BitSet filter) {
        int from = filter.nextSetBit(0);
        if (from < 0 || from >= text.length()) return text;
        char[] chars=text.toCharArray();
        while (from >= 0 && from < chars.length) {
            int end=Math.min(chars.length,filter.nextClearBit(from));
            Arrays.fill(chars,from,end,'#');
            if (end == chars.length) break;
            from=filter.nextSetBit(end);
        }
        return new String(chars);
    }

    /** N019. Precompute section offsets once for a bounded unsent buffer, then encode by index.
     * Each writer returns its next absolute position. Never publish on a size mismatch. */
    @FunctionalInterface public interface SectionWriter {
        int put(int index, byte[] bytes, int position, int end);
    }
    static byte[] encodeSections(int count, IntUnaryOperator size, int maxBytes, SectionWriter writer) {
        need(count>=0 && count<=65536 && maxBytes>=0);
        int[] offsets=new int[count+1];
        for(int i=0;i<count;i++){
            int n=size.applyAsInt(i);
            need(n>=0 && n<=maxBytes-offsets[i]);
            offsets[i+1]=offsets[i]+n;
        }
        byte[] dst=new byte[offsets[count]];
        for(int i=0;i<count;i++) need(writer.put(i,dst,offsets[i],offsets[i+1])==offsets[i+1]);
        return dst;
    }

    /** N020. Per-call first-occurrence union of overlapping authorized groups of dense receiver IDs.
     * Workspace belongs to one caller and must be empty at entry. Never use for per-group event sends. */
    static int uniqueAudience(int[][] groups, int[] dst, BitSet marked) {
        need(marked.isEmpty());
        int used=0;
        try {
            for(int[] group:groups) for(int id:group){
                need(id>=0 && id<dst.length);
                if (marked.get(id)) continue;
                marked.set(id);
                dst[used++]=id;
            }
            return used;
        } finally {
            marked.clear();
        }
    }

    /** N021. DataOutput.writeUTF-compatible NBT string with caller-owned storage, including modified NUL. */
    static int writeModifiedUtf(String value, byte[] dst, int at) throws UTFDataFormatException {
        int len=0;
        for (int i=0;i<value.length();i++){
            char c=value.charAt(i);
            len += c!=0 && c<128 ? 1 : c<2048 ? 2 : 3;
            if (len>65535) throw new UTFDataFormatException("modified UTF exceeds 65535 bytes");
        }
        Objects.checkFromIndexSize(at,len+2,dst.length);
        dst[at++]=(byte)(len>>>8);
        dst[at++]=(byte)len;
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(c!=0 && c<128) dst[at++]=(byte)c;
            else {
                if(c<2048) dst[at++]=(byte)(192 | (c>>>6));
                else {
                    dst[at++]=(byte)(224 | (c>>>12));
                    dst[at++]=(byte)(128 | ((c>>>6)&63));
                }
                dst[at++]=(byte)(128 | (c&63));
            }
        }
        return at;
    }

    /** N022. Locate the next byte after a payload in a prevalidated Java NBT snapshot. No tag tree.
     * Structural bounds only. Does not replace quota accounting, string validation or the game parser. */
    static int skipTagPayload(byte[] src, int start, int limit, int type, int depthBudget) throws IOException {
        Objects.checkFromToIndex(start,limit,src.length);
        need(depthBudget>=0 && depthBudget<=128);
        return skip(src,start,limit,type,depthBudget);
    }
    private static int advance(int at, long len, int limit) throws IOException {
        if(len<0 || len>limit-at)throw new EOFException("invalid NBT extent");
        return at + (int)len;
    }
    private static int width(int type) {
        return switch(type) {case 1 -> 1; case 2 -> 2; case 3,5 -> 4; case 4,6 -> 8; default -> 0;};
    }
    private static int skip(byte[] a, int at, int limit, int type, int depth) throws IOException {
        int width=width(type);
        if (width!=0) return advance(at,width,limit);
        return switch(type) {
            case 7,11,12 -> {
                int p=advance(at,4,limit);
                int items=(int)INT_BE.get(a,at);
                yield advance(p,(long)items*(type==7?1:type==11?4:8),limit);
            }
            case 8 -> {
                int p=advance(at,2,limit);
                yield advance(p,((a[at]&255)<<8)|(a[at+1]&255),limit);
            }
            case 9 -> {
                need(depth>0);
                int p=advance(at,5,limit);
                int child=a[at]&255, items=(int)INT_BE.get(a,at+1);
                need(items>=0 && child<=12 && (child!=0 || items==0));
                int fixed=width(child);
                if(fixed!=0)yield advance(p,(long)items*fixed,limit);
                for(int i=0;i<items;i++) p=skip(a,p,limit,child,depth-1);
                yield p;
            }
            case 10 -> {
                need(depth>0);
                int p=at;
                while(true) {
                    int next=advance(p,1,limit);
                    int child=a[p]&255;
                    if(child==0)yield next;
                    p=skip(a,skip(a,next,limit,8,depth-1),limit,child,depth-1);
                }
            }
            default -> throw new IOException("unsupported tag type");
        };
    }

    /** N023. Decode a contiguous selection of an NBT int array without materializing other elements. */
    static void intArraySlice(byte[] src, int lengthOffset, int first, int count, int[] dst, int out) {
        Objects.checkFromIndexSize(lengthOffset,4,src.length);
        int items=(int)INT_BE.get(src,lengthOffset);
        int base=lengthOffset+4;
        need(items>=0 && items<=(src.length-base)/4);
        Objects.checkFromIndexSize(first,count,items);
        Objects.checkFromIndexSize(out,count,dst.length);
        ByteBuffer.wrap(src,base+first*4,count*4).asIntBuffer().get(dst,out,count);
    }

    /** N024. Unordered NBT scalar-list comparison. Duplicate requirements can share one witness.
     * Call with exact typed primitive values, not nested compounds or lists. */
    static <T> boolean matchScalars(List<T> pattern, List<T> actual) {
        if (pattern.isEmpty()) return actual.isEmpty();
        if(pattern.size()<=3) return actual.containsAll(pattern);
        Set<T> missing=new HashSet<>(pattern);
        for(T t:actual) if(missing.remove(t) && missing.isEmpty())return true;
        return false;
    }

    /** N025. Compile only key and index selectors. Branching predicates require the full NBT evaluator.
     * Map/list snapshots must contain non-null values. Null denotes a miss. */
    static Function<Object,Object> directTagPath(Object... steps) {
        Object[] path=steps.clone();
        for(Object step:path) need(step instanceof String || step instanceof Integer);
        return root -> {
            Object cur=root;
            for(Object step:path){
                if (step instanceof String s && cur instanceof Map<?,?> map) cur=map.get(s);
                else if (step instanceof Integer i && cur instanceof List<?> list) {
                    int index=i<0 ? list.size()+i : i;
                    if(index<0 || index>=list.size())return null;
                    cur=list.get(index);
                } else return null;
            }
            return cur;
        };
    }

    /** N026. Merge two immutable, acyclic compounds. Only touched, changed branches are copied.
     * Keys must be strings and leaves immutable with value equality. Lists replace rather than merge. */
    static Map<String,Object> mergeTags(Map<String,Object> base, Map<String,Object> overlay) {
        return merge(base,overlay,128);
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> merge(Map<String,Object> base, Map<String,Object> overlay, int depth) {
        if (base==overlay || overlay.isEmpty()) return base;
        need(depth>0);
        Map<String,Object> copy=null;
        for(var entry:overlay.entrySet()){
            String key=Objects.requireNonNull(entry.getKey());
            Object prior=base.get(key), next=Objects.requireNonNull(entry.getValue());
            if (prior instanceof Map<?,?> a && next instanceof Map<?,?> b) {
                next=merge((Map<String,Object>)a,(Map<String,Object>)b,depth-1);
                if (prior==next) continue;
            } else if (Objects.equals(prior,next)) continue;
            if (copy==null) copy=new LinkedHashMap<>(base);
            copy.put(key,next);
        }
        return copy==null?base:Collections.unmodifiableMap(copy);
    }

    /** N027. Specialize homogeneous typed scalar streams without repeated list promotions.
     * Mixed and empty inputs retain their order as immutable lists. */
    static Object collectTagList(Object[] values) {
        if (values.length==0) return List.of();
        Class<?> kind=values[0].getClass();
        if (kind!=Byte.class && kind!=Integer.class && kind!=Long.class) return List.of(values);
        for (Object v:values) if(v.getClass()!=kind)return List.of(values);
        if(kind==Byte.class){
            byte[] out=new byte[values.length];
            for(int i=0;i<out.length;i++)out[i]=(Byte)values[i];
            return out;
        }
        if(kind==Integer.class){
            int[] out=new int[values.length];
            for(int i=0;i<out.length;i++)out[i]=(Integer)values[i];
            return out;
        }
        long[] out=new long[values.length];
        for(int i=0;i<out.length;i++)out[i]=(Long)values[i];
        return out;
    }

    /** N028. Parse the unquoted key portion of an NBT path without allocating substrings.
     * Return the exclusive end. No quoting, escape or selector handling. */
    static int unquotedKeyEnd(String input, int from) {
        Objects.checkFromToIndex(from,from,input.length());
        int i=from;
        while(i<input.length()){
            char c=input.charAt(i);
            if(c==' ' || c=='"' || c=='\'' || c=='[' || c==']' || c=='.' || c=='{' || c=='}') break;
            i++;
        }
        return i;
    }

    /** N029. Build a sparse reverse index from dense immutable holder IDs to tag ordinals,
     * using compressed rows instead of a set object per holder. Input rows are sets. */
    public record TagRows(int[] starts, int[] tags) {}
    static TagRows invertTags(int holders, int[][] membership) {
        need(holders>=0 && holders<Integer.MAX_VALUE);
        int[] starts=new int[holders+1];
        for(int[] group:membership)for(int h:group){
            need(h>=0 && h<holders);
            starts[h+1]=Math.incrementExact(starts[h+1]);
        }
        for(int i=1;i<=holders;i++)starts[i]=Math.addExact(starts[i],starts[i-1]);
        int[] tags=new int[starts[holders]];
        for(int t=membership.length-1;t>=0;t--)for(int h:membership[t])tags[--starts[h+1]]=t;
        System.arraycopy(starts,1,starts,0,holders);
        starts[holders]=tags.length;
        return new TagRows(starts,tags);
    }

    /** N030. Compact sparse nonnegative registry IDs into 256-entry pages allocated on demand.
     * Rebuild for each registry epoch. Values and duplicate IDs cannot be null or ambiguous. */
    static <T> IntFunction<T> registryPages(int[] ids, T[] values) {
        need(ids.length==values.length);
        var pages=new HashMap<Integer,Object[]>();
        for(int i=0;i<ids.length;i++){
            int id=ids[i];
            need(id>=0);
            Object[] page=pages.computeIfAbsent(id>>>8,k->new Object[256]);
            need(page[id&255]==null);
            page[id&255]=Objects.requireNonNull(values[i]);
        }
        return id -> {
            if(id<0)return null;
            Object[] page=pages.get(id>>>8);
            if(page==null)return null;
            @SuppressWarnings("unchecked") T v=(T)page[id&255];
            return v;
        };
    }

    /** N031. Freeze a component patch over dense prototype slots for repeated direct lookup.
     * A null override removes the value. Patch IDs must be unique. Values must be immutable. */
    static <T> IntFunction<T> componentView(T[] prototype, int[] ids, T[] overrides) {
        need(ids.length==overrides.length);
        T[] values=prototype.clone();
        var replaced=new BitSet(values.length);
        for(int i=0;i<ids.length;i++){
            int key=Objects.checkIndex(ids[i],values.length);
            need(!replaced.get(key));
            replaced.set(key);
            values[key]=overrides[i];
        }
        return id -> values[id];
    }

    /** N032. Stable wire partition of a patch into present and removed source indices.
     * Returns the number present. Absences occupy the rest of the first count indices. */
    static int patchOrder(BitSet present, int count, int[] index) {
        need(count>=0 && count<=index.length && present.length()<=count);
        int n=present.cardinality(), a=0, b=n;
        for(int i=0;i<count;i++)index[present.get(i)?a++:b++]=i;
        return n;
    }

    /** N033. Build per-session registry columns. Keep every ID, omit payloads ONLY for exact packs
     * already confirmed by the peer. Null pack means the payload is always required. */
    static <P,T> List<Optional<T>> registryPayloads(List<P> origins, Set<P> confirmed, IntFunction<T> encode) {
        var out=new ArrayList<Optional<T>>(origins.size());
        int id=0;
        for(P pack:origins){
            out.add(pack!=null && confirmed.contains(pack)? Optional.empty():Optional.of(encode.apply(id)));
            id++;
        }
        return out;
    }

    /** N034. Validate identifier characters and locate the namespace boundary in one pass.
     * Returns -2 for invalid syntax, -1 for implicit namespace, otherwise the colon offset. */
    static int identifierBoundary(String text) {
        int sep=-1;
        boolean slash=false;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if((c>='a' && c<='z') || (c>='0' && c<='9') || c=='_' || c=='-' || c=='.')continue;
            if(c=='/')slash=true;
            else if(c==':' && sep==-1 && !slash)sep=i;
            else return -2;
        }
        return sep;
    }

    /** N035. Compress sorted nonnegative, unique holder IDs to closed runs and binary-search them.
     * Best for long consecutive spans. Retain only for the current registry epoch. */
    static IntPredicate holderRuns(int[] ids) {
        int count=0;
        for(int i=0;i<ids.length;i++){
            need(ids[i]>=0 && (i==0 || ids[i]>ids[i-1]));
            if(i==0 || ids[i]-ids[i-1]!=1)count++;
        }
        int[] start=new int[count],last=new int[count];
        int j=-1;
        for(int i=0;i<ids.length;i++){
            if(i==0 || ids[i]-ids[i-1]!=1)start[++j]=ids[i];
            last[j]=ids[i];
        }
        return key -> {
            int idx=Arrays.binarySearch(start,key);
            if(idx>=0)return true;
            int prior=-idx-2;
            return prior>=0 && key<=last[prior];
        };
    }

    /** N036. Number reachable nodes of a pre-authorized command graph in BFS wire order.
     * Children must precede redirects in each adjacency row. No permissions are inferred here. */
    static int commandOrder(int[][] links, int root, int[] byNode, int[] byWire) {
        need(byNode!=byWire && byNode.length>=links.length && byWire.length>=links.length);
        Objects.checkIndex(root,links.length);
        Arrays.fill(byNode,0,links.length,-1);
        byNode[root]=0;
        byWire[0]=root;
        int tail=1;
        for(int i=0;i<tail;i++) {
            for(int id:links[byWire[i]]){
                Objects.checkIndex(id,links.length);
                if(byNode[id]>=0)continue;
                byNode[id]=tail;
                byWire[tail++]=id;
            }
        }
        return tail;
    }

    /** N037. Linear cycle test for ONE relation at a time. Never mix child and redirect arcs.
     * Work arrays are distinct and may be reused once the method returns. */
    static boolean acyclicLinks(int[][] edges, int[] degree, int[] queue) {
        int n=edges.length;
        need(degree!=queue && degree.length>=n && queue.length>=n);
        Arrays.fill(degree,0,n,0);
        for(int[] row:edges)for(int id:row)degree[Objects.checkIndex(id,n)]=Math.incrementExact(degree[id]);
        int size=0;
        for(int i=0;i<n;i++)if(degree[i]==0)queue[size++]=i;
        for(int read=0;read<size;read++)for(int id:edges[queue[read]])if(--degree[id]==0)queue[size++]=id;
        return size==n;
    }

    /** N038. Find a contiguous half-open prefix range in already authorized, naturally sorted
     * command literals. Exact case only. The range packs start in high bits and end in low bits. */
    static long literalRange(String[] sorted, String prefix) {
        int lo=0, hi=sorted.length;
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(sorted[mid].compareTo(prefix)<0)lo=mid+1;else hi=mid;
        }
        int first=lo;
        hi=sorted.length;
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(sorted[mid].startsWith(prefix))lo=mid+1;else hi=mid;
        }
        return ((long)first<<32)|lo;
    }

    /** N039. Dynamic competition ranks on a declared score domain. Ties share the same rank.
     * Confine one index to its owning thread, and rebuild if the score domain changes. */
    static ScoreRanks scoreRanks(int[] possibleScores, int[] playerScores) {
        return new ScoreRanks(possibleScores,playerScores);
    }
    public static final class ScoreRanks {
        private final int[] domain, tree, player;
        private ScoreRanks(int[] possibleScores, int[] initial) {
            domain=Arrays.stream(possibleScores).sorted().distinct().toArray();
            tree=new int[domain.length+1];
            player=new int[initial.length];
            for(int i=0;i<initial.length;i++) {
                player[i]=index(initial[i]);
                add(player[i],1);
            }
        }
        private int index(int score){
            int i=Arrays.binarySearch(domain,score);
            need(i>=0);
            return i+1;
        }
        private void add(int i,int amount){
            for(;i>0 && i<tree.length;i+=i&-i)tree[i]+=amount;
        }
        public void update(int id,int score){
            int next=index(score),old=player[id];
            if(next!=old){add(old,-1);add(next,1);player[id]=next;}
        }
        public int rank(int id){
            int lessOrEqual=0;
            for(int i=player[id];i>0;i&=i-1)lessOrEqual+=tree[i];
            return player.length-lessOrEqual+1;
        }
    }

    /** N040. Build grouped add lists from the final dense team assignment of an initial snapshot.
     * Keep the first team's encounter order and the player order. A -1 team denotes no team. */
    static void teamRosters(int[] teamByPlayer, BiConsumer<Integer,List<Integer>> emit) {
        var rows=new LinkedHashMap<Integer,List<Integer>>();
        for(int player=0;player<teamByPlayer.length;player++){
            int team=teamByPlayer[player];
            need(team>=-1);
            if(team>=0)rows.computeIfAbsent(team,t->new ArrayList<>()).add(player);
        }
        rows.forEach(emit);
    }

    /** N041. Longest stable display subsequence for a plugin-owned recipe UI.
     * Returns indices into desired in ascending order. IDs must be unique within each list,
     * nonnegative, and denote the same immutable content across lists. No packet filtering. */
    static int[] stableRecipeRows(int[] previous, int[] desired) {
        Map<Integer,Integer> oldIndex=new HashMap<>();
        for(int i=0;i<previous.length;i++)
            need(previous[i]>=0 && oldIndex.put(previous[i],i)==null);
        Set<Integer> seen=new HashSet<>();
        int[] tails=new int[Math.min(previous.length,desired.length)];
        int[] source=new int[desired.length], parent=new int[desired.length];
        int size=0;
        for(int i=0;i<desired.length;i++){
            int id=desired[i];
            need(id>=0 && seen.add(id));
            Integer pos=oldIndex.get(id);
            if(pos==null)continue;
            source[i]=pos;
            int lo=0,hi=size;
            while(lo<hi){
                int m=(lo+hi)>>>1;
                if(source[tails[m]]<pos)lo=m+1;else hi=m;
            }
            parent[i]=lo==0?-1:tails[lo-1];
            tails[lo]=i;
            if(lo==size)size++;
        }
        int[] retain=new int[size];
        if(size>0){
            int node=tails[size-1];
            for(int i=size-1;i>=0;i--){
                retain[i]=node;
                node=parent[node];
            }
        }
        return retain;
    }

    /** N042. Project the full visible recipe book to ordered displays with inherited highlight flags.
     * Display rows are filtered for the current feature set. Recipe IDs must be dense, nonnegative. */
    @FunctionalInterface public interface DisplaySink {void accept(int display,boolean highlighted);}
    static void recipeDisplays(int[][] byRecipe, BitSet known, BitSet highlights, DisplaySink emit) {
        need(known.length()<=byRecipe.length);
        for(int i=known.nextSetBit(0);i>=0;i=known.nextSetBit(i+1)){
            boolean flag=highlights.get(i);
            for(int display:byRecipe[i])emit.accept(display,flag);
        }
    }

    /** N043. Compile AND-of-OR criterion requirements to a repeated, bit-parallel predicate.
     * Uses dense IDs for a single advancement with up to 64 criteria. */
    static LongPredicate advancementTest(int[][] anyOf) {
        long[] clauses=new long[anyOf.length];
        for(int r=0;r<anyOf.length;r++)for(int id:anyOf[r]){
            need(id>=0 && id<64);
            clauses[r]|=1L<<id;
        }
        if(clauses.length==0)return x->false;
        return bits->{
            for(long clause:clauses)if((bits & clause)==0)return false;
            return true;
        };
    }

    /** N044. Collect changed nodes and affected ancestors in parent-first ID order.
     * Each parent must have a smaller index, or -1 for a root. Does not decide visibility. */
    static BitSet dirtyAncestors(int[] parents, int[] changed) {
        var dirty=new BitSet(parents.length);
        for(int id:changed){
            int current=Objects.checkIndex(id,parents.length);
            while(current>=0 && !dirty.get(current)){
                dirty.set(current);
                int parent=parents[current];
                need(parent>=-1 && parent<current);
                current=parent;
            }
        }
        return dirty;
    }

    /** N045. Merge adjacent literal spans with identical fully resolved style IDs, without
     * concatenating intermediate strings. IDs must cover clicks, hover and all other attributes. */
    static void styleRuns(int[] resolvedStyles, Slice consume) {
        for(int start=0;start<resolvedStyles.length;){
            int end=start+1;
            while(end<resolvedStyles.length && resolvedStyles[end]==resolvedStyles[start])end++;
            consume.accept(start,end-start);
            start=end;
        }
    }

    /** N046. Inclusive start boundary of a suffix with a bounded number of Unicode code points.
     * Returns a UTF-16 index. No grapheme or legacy-format interpretation. */
    static int suffixStart(String text, int maxCodePoints) {
        need(maxCodePoints>=0);
        int at=text.length();
        if(maxCodePoints>=at)return 0;
        for(int n=0; n<maxCodePoints && at>0; n++){
            char c=text.charAt(--at);
            if(Character.isLowSurrogate(c) && at>0 && Character.isHighSurrogate(text.charAt(at-1)))at--;
        }
        return at;
    }

    /** N047. Compile the plain translation subset %s, %n$s and %%. Reject other formats.
     * The resulting plan is immutable. Rich components need the game's style-aware visitor. */
    static Function<String[],String> translation(String template) {
        var literals=new ArrayList<String>();
        var slots=new ArrayList<Integer>();
        var text=new StringBuilder();
        int auto=0;
        for(int i=0;i<template.length();){
            char c=template.charAt(i++);
            if(c!='%'){text.append(c);continue;}
            need(i<template.length());
            if(template.charAt(i)=='%'){text.append('%');i++;continue;}
            int arg;
            if(template.charAt(i)=='s')arg=auto++;
            else {
                int start=i;
                while(i<template.length() && template.charAt(i)>='0' && template.charAt(i)<='9')i++;
                need(i>start && i<template.length() && template.charAt(i)=='$');
                arg=Integer.parseInt(template,start,i,10)-1;
                need(arg>=0);
                i++;
            }
            need(i<template.length() && template.charAt(i++)=='s');
            slots.add(arg);
            literals.add(text.toString());
            text.setLength(0);
        }
        String tail=text.toString();
        int[] indices=slots.stream().mapToInt(i->i).toArray();
        return args->{
            if(indices.length==0)return tail;
            var out=new StringBuilder(template.length());
            for(int i=0;i<indices.length;i++)out.append(literals.get(i)).append(Objects.requireNonNull(args[indices[i]]));
            return out.append(tail).toString();
        };
    }

    /** N048. Compile repeated read-only field names to distinct lookups, preserving argument order.
     * Pure snapshot lookups only. This does not interpret or execute commands. */
    static Function<Function<String,String>,String[]> macroArguments(String[] placeholders) {
        var slots=new LinkedHashMap<String,Integer>();
        int[] order=new int[placeholders.length];
        for(int i=0;i<order.length;i++){
            String name=Objects.requireNonNull(placeholders[i]);
            order[i]=slots.computeIfAbsent(name,k->slots.size());
        }
        String[] keys=slots.keySet().toArray(String[]::new);
        return source->{
            String[] unique=new String[keys.length],args=new String[order.length];
            for(int i=0;i<unique.length;i++)unique[i]=Objects.requireNonNull(source.apply(keys[i]),keys[i]);
            for(int i=0;i<order.length;i++)args[i]=unique[order[i]];
            return args;
        };
    }

    /** N049. Check a bounded UTF-8 JSON string literal without first serializing the page.
     * Counts both quotes. Assumes short escapes, no HTML escaping and valid UTF-16 input.
     * This is a sizing helper, never a replacement for the server's complete book validation. */
    static boolean jsonLiteralFits(String text, int bytes) {
        if(bytes<2 || text.length()>bytes-2)return false;
        int remaining=bytes-2;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(c=='"' || c=='\\' || c=='\n' || c=='\t' || c=='\r' || c=='\b' || c=='\f')remaining-=2;
            else if(c<32 || c==0x2028 || c==0x2029)remaining-=6;
            else if(c<128)remaining--;
            else if(c<2048)remaining-=2;
            else if(Character.isSurrogate(c)){
                if(!Character.isHighSurrogate(c) || ++i==text.length() || !Character.isLowSurrogate(text.charAt(i)))return false;
                remaining-=4;
            }else remaining-=3;
            if(remaining<0)return false;
        }
        return true;
    }

    /** N050. Iterative preorder over a compact text tree with a strict character budget.
     * Replaces recursive flattening and whole-subtree string creation for resolved literal content.
     * Children must have larger IDs. The caller owns depth scratch. No rich-style evaluation. */
    static String boundedText(String[] text, int[][] children, int root, int maxChars,
            int[] path, int[] cursor) {
        need(maxChars>=0 && text.length==children.length && path!=cursor &&
                path.length>=text.length && cursor.length>=text.length);
        Objects.checkIndex(root,text.length);
        StringBuilder out=new StringBuilder(Math.min(maxChars,256));
        int depth=0, remainingNodes=text.length;
        path[depth]=root; cursor[depth]=-1;
        while(depth>=0 && out.length()<maxChars){
            int node=path[depth];
            int step=cursor[depth]++;
            if(step==-1){
                // A tree cannot visit more nodes than it owns. Reject repeated expansion of a
                // malformed DAG, even if its empty labels would never consume a character.
                need(remainingNodes-- > 0);
                String label=text[node];
                out.append(label,0,Math.min(label.length(),maxChars-out.length()));
            }else if(step<children[node].length){
                int next=children[node][step];
                need(next>node && next<text.length);
                path[++depth]=next;
                cursor[depth]=-1;
            }else depth--;
        }
        return out.toString();
    }
}

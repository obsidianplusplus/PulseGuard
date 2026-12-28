package io.pulseguard.lab;

import java.util.*;
import java.util.function.*;

/**
 * Read-only snapshots and planning for inventories, machines and geometry.
 * IDs are local to the caller's snapshot. Stack IDs must include all components,
 * and may only be grouped when their stack limits and stacking rules agree.
 * This class does not authorize slot writes, redstone updates or world changes.
 */
public final class MechanicsKernels {
    private MechanicsKernels() {}
    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid snapshot or range");
    }
    private static void grid(int width, int size) {
        require(width > 0 && size > 0 && size % width == 0);
    }
    private static long bits(int count) {
        require(count >= 0 && count <= 64);
        return count == 64 ? -1L : (1L << count) - 1;
    }

    /** For each source kind, allowed destinations are already filtered for capacity and side. */
    static int firstTransfer(int[] kinds, long sources, long open, long[] accept) {
        for (long remaining = sources & bits(kinds.length); remaining != 0; remaining &= remaining - 1) {
            int i = Long.numberOfTrailingZeros(remaining);
            if (kinds[i] < 0) continue;
            long slots = open & accept[kinds[i]];
            if (slots != 0) return (i << 6) | Long.numberOfTrailingZeros(slots);
        }
        return -1;
    }

    public record Insertion(int[] increments, int leftover) {}
    /** Space is the number that may be added per slot. Fill matching stacks before empty ones. */
    static Insertion planInsertion(int[] ids, int[] space, int kind, int amount) {
        require(ids.length == space.length && kind >= 0 && amount >= 0);
        int[] deltas = new int[ids.length];
        for (int pass = 0; amount > 0 && pass < 2; pass++) {
            int wanted = pass == 0 ? kind : -1;
            for (int i = 0; i < ids.length && amount > 0; i++) {
                if (ids[i] != wanted || space[i] <= 0) continue;
                deltas[i] = Math.min(amount, space[i]);
                amount -= deltas[i];
            }
        }
        return new Insertion(deltas, amount);
    }

    /** Aggregate positive requests by dense key. Negative slots are empty. Returns null if not fully satisfiable. */
    static int[] bulkWithdrawal(int[] ids, int[] amounts, int[] demand) {
        require(ids.length == amounts.length);
        int[] need = demand.clone(), take = new int[ids.length];
        int left = 0;
        for (int d : need) { require(d >= 0); if (d != 0) left++; }
        for (int i = 0; i < ids.length && left != 0; i++) {
            int k = ids[i];
            if (k < 0 || k >= need.length || need[k] == 0) continue;
            require(amounts[i] >= 0);
            take[i] = Math.min(need[k], amounts[i]);
            if ((need[k] -= take[i]) == 0) left--;
        }
        return left == 0 ? take : null;
    }

    /** Recompute the comparator's ordered float sum only from the first edit onwards. */
    static float[] repairFullness(float[] prefixes, int start, int[] counts, int[] capacities) {
        require(counts.length == capacities.length && prefixes.length == counts.length + 1
                && start >= 0 && start <= counts.length);
        float[] updated = prefixes.clone();
        for (int i = start; i < counts.length; i++) {
            require(capacities[i] > 0 && counts[i] >= 0 && counts[i] <= capacities[i]);
            updated[i + 1] = updated[i] + (float) counts[i] / capacities[i];
        }
        return updated;
    }

    /** Consecutive failure suppression for pure transfer feasibility. Each epoch must cover both
     * inventories, side, predicates and policy. Events and comparator updates are outside this API. */
    static boolean[] feasibilityRuns(long[] revisions, IntPredicate allowed) {
        boolean[] result = new boolean[revisions.length];
        for (int i = 0; i < revisions.length; i++)
            if (i == 0 || revisions[i] != revisions[i-1] || result[i-1]) result[i] = allowed.test(i);
        return result;
    }

    /** Quick-craft distributed drag: equal target increment, not redistributing capped shares.
     * Return nonzero increments as alternating slot and amount pairs. */
    static int[] dragShares(long selected, int[] room, int carried) {
        require(carried >= 0 && (selected & ~bits(room.length)) == 0);
        int n = Long.bitCount(selected);
        if (n == 0 || carried < n) return new int[0];
        int share = carried / n, used = 0;
        int[] result = new int[2*n];
        for (long m = selected; m != 0; m &= m-1) {
            int k = Long.numberOfTrailingZeros(m);
            if (room[k] <= 0) continue;
            result[used++] = k;
            result[used++] = Math.min(share,room[k]);
        }
        return used == result.length ? result : Arrays.copyOf(result,used);
    }

    /** Tier masks are ordered by stack size. Resolve repeated crafter requests on a fixed snapshot. */
    static int[] crafterSlots(long[] tiers, long[] acceptable) {
        int[] slots = new int[acceptable.length];
        Arrays.fill(slots, -1);
        for (int i = 0; i < slots.length; i++) {
            for (long tier : tiers) {
                long hit = tier & acceptable[i];
                if (hit != 0) { slots[i] = Long.numberOfTrailingZeros(hit); break; }
            }
        }
        return slots;
    }

    /** Inverted index over required ingredient tags. Each word represents 64 recipes. */
    static long[] recipeCandidates(long[] active, long[][] needs, BitSet present) {
        long[] result = active.clone();
        for (int i = present.nextClearBit(0); i < needs.length; i = present.nextClearBit(i + 1)) {
            require(needs[i].length == active.length);
            for (int w = 0; w < result.length; w++) result[w] &= ~needs[i][w];
        }
        return result;
    }

    /** Tight bounding rectangle. Empty slots are -1. At most 64 concrete ingredient IDs. */
    static boolean shapedMatch(int[] cells, int width, long[] pattern, int columns, boolean mirror) {
        grid(width, cells.length); grid(columns, pattern.length);
        int l = width, r = -1, t = cells.length, b = -1;
        for (int i = 0; i < cells.length; i++) if (cells[i] != -1) {
            require(cells[i] >= 0 && cells[i] < 64);
            l = Math.min(l, i % width); r = Math.max(r, i % width);
            t = Math.min(t, i / width); b = i / width;
        }
        if (r < l || r-l+1 != columns || b-t+1 != pattern.length / columns) return false;
        boolean direct = true;
        for (int y = t; y <= b; y++) for (int x = l; x <= r; x++) {
            int item = cells[y * width + x], row = (y-t) * columns;
            if (direct) direct = accepts(pattern[row+x-l], item);
            if (mirror) mirror = accepts(pattern[row+r-x], item);
            if (!direct && !mirror) return false;
        }
        return true;
    }
    private static boolean accepts(long mask, int id) { return id == -1 ? mask == 0 : (mask & 1L << id) != 0; }

    /** Shapeless crafting with interchangeable ingredients. Hall's condition over <= 12 recipe slots,
     * allowing different choices on different crafts. Input counts represent expendable items. */
    static int craftLimit(long[] choices, int[] counts, int cap) {
        require(choices.length > 0 && choices.length <= 12 && counts.length <= 64 && cap >= 0);
        for (int n : counts) require(n >= 0);
        long[] unions = new long[1 << choices.length];
        for (int subset = 1; subset < unions.length && cap > 0; subset++) {
            long union = unions[subset & (subset-1)] | choices[Integer.numberOfTrailingZeros(subset)];
            unions[subset] = union;
            long supply = 0;
            int ingredients = Integer.bitCount(subset);
            for (long m = union & bits(counts.length); m != 0 && supply < (long) cap * ingredients; m &= m-1)
                supply += counts[Long.numberOfTrailingZeros(m)];
            cap = (int) Math.min(cap, supply / ingredients);
        }
        return cap;
    }

    public record Smelt(int results, int progress, int burnLeft, int advanced) {}
    /** Offline prediction on constant recipes. Never crosses a fuel reload or blocked-output boundary. */
    static Smelt smeltWindow(int duration, int progress, int usableBurnSteps, int inputs, int room, int ticks) {
        int burn = usableBurnSteps; // Productive steps, not a raw litTimeRemaining field.
        require(duration > 0 && progress >= 0 && progress < duration && Math.min(burn, inputs) >= 0 && Math.min(room, ticks) >= 0);
        if (inputs == 0 || room == 0) return new Smelt(0, progress, burn, 0);
        int steps = (int) Math.min(Math.min(ticks, burn), (long) Math.min(inputs, room) * duration - progress);
        long done = (long) progress + steps;
        return new Smelt((int) (done / duration), (int) (done % duration), burn-steps, steps);
    }

    /** Minimal available fuel ticks to meet a requested burn. Bounded subset sum by binary bundles. */
    static int fuelCost(int[] values, int[] counts, int demand) {
        require(values.length == counts.length && demand >= 0 && demand <= 1_000_000);
        if (demand == 0) return 0;
        int upper = 0;
        for (int i = 0; i < values.length; i++) {
            require(values[i] > 0 && values[i] <= 1_000_000 && counts[i] >= 0);
            if (counts[i] > 0) upper = Math.max(upper, values[i]);
        }
        boolean[] reachable = new boolean[demand + upper];
        reachable[0] = true;
        int best = reachable.length;
        for (int i = 0; i < values.length && best != demand; i++) {
            int left = Math.min(counts[i], 1 + (demand-1)/values[i]);
            for (int block = 1; left != 0; block *= 2) {
                int k = Math.min(left, block), stride = k * values[i]; left -= k;
                for (int j = Math.min(demand-1, best-1-stride); j >= 0; j--) if (reachable[j]) {
                    reachable[j+stride] = true;
                    if (j+stride >= demand) best = j+stride;
                }
            }
        }
        return best == reachable.length ? -1 : best;
    }

    /** Compose a sequence of brewing steps once per distinct starting potion. A negative target means no conversion. */
    static int[] brewBatch(int[] bottles, int[][] transforms) {
        int[] result = bottles.clone();
        if (transforms.length == 0) return result;
        int[] memo = new int[transforms[0].length];
        Arrays.fill(memo, -1);
        for (int i = 0; i < bottles.length; i++) {
            int k = bottles[i];
            if (k < 0) continue;
            if (memo[k] < 0) {
                int current = k;
                for (int[] rule : transforms) if (rule[current] >= 0) current = rule[current];
                memo[k] = current;
            }
            result[i] = memo[k];
        }
        return result;
    }

    /** Stable counting distribution returns recipe IDs grouped by input. */
    static int[] stonecutOrder(int[] input, int kinds) {
        require(kinds >= 0 && kinds <= 1_000_000);
        int[] start = new int[kinds], out = new int[input.length];
        for (int id : input) start[id]++;
        int offset = 0;
        for (int i = 0; i < kinds; i++) { int n = start[i]; start[i] = offset; offset += n; }
        for (int i = 0; i < input.length; i++) out[start[input[i]]++] = i;
        return out;
    }

    /** Transpose item groups into a compact shopping list for a repeated crafting plan. */
    static long[] materialCost(int[] goals, int[][] components, int[][] quantities) {
        int n = goals.length;
        require(components.length == n && quantities.length == n);
        long[] totals = new long[n];
        for (int i = n-1; i >= 0; i--) {
            require(goals[i] >= 0 && components[i].length == quantities[i].length);
            long demand = Math.addExact(totals[i], goals[i]);
            if (components[i].length == 0) totals[i] = demand;
            else {
                totals[i] = 0;
                for (int j = 0; j < components[i].length; j++) {
                    int sub = components[i][j], q = quantities[i][j];
                    require(sub >= 0 && sub < i && q > 0);
                    totals[sub] = Math.addExact(totals[sub], Math.multiplyExact(demand,q));
                }
            }
        }
        return totals;
    }

    /** Maximum steady dust levels on a fixed directed graph with one loss per edge.
     * Does not schedule updates or simulate transient wire order. */
    static int[] dustLevels(int[][] out, int[] sources) {
        require(out.length == sources.length);
        int[] power = sources.clone();
        List<ArrayDeque<Integer>> buckets = new ArrayList<>();
        for (int i = 0; i < 16; i++) buckets.add(new ArrayDeque<>());
        for (int i = 0; i < power.length; i++) {
            require(power[i] >= 0 && power[i] <= 15);
            if (power[i] > 1) buckets.get(power[i]).add(i);
        }
        for (int level = 15; level > 1; level--) {
            var work = buckets.get(level);
            while (!work.isEmpty()) {
                int u = work.removeFirst();
                if (power[u] != level) continue;
                for (int v : out[u]) if (power[v] < level - 1) {
                    power[v] = level - 1;
                    buckets.get(level-1).add(v);
                }
            }
        }
        return power;
    }

    /** Strongly connected components of a directed circuit. Two iterative passes, no recursion.
     * Results use the lowest index of each feedback group. */
    static int[] feedbackGroups(int[][] forward) {
        int n = forward.length;
        int[] ptr = new int[n], pending = new int[n], finish = new int[n], component = new int[n];
        int[][] back = new int[n][];
        for (int[] row : forward) for (int v : row) ptr[v]++;
        for (int i=0; i<n; i++) back[i] = new int[ptr[i]];
        for (int i=0; i<n; i++) for (int v : forward[i]) back[v][--ptr[v]] = i;
        boolean[] visited = new boolean[n];
        int size = 0;
        for (int i=0; i<n; i++) if (!visited[i]) {
            visited[i] = true; pending[0] = i; int top = 0;
            while (top >= 0) {
                int u = pending[top];
                if (ptr[u] == forward[u].length) { finish[size++] = u; top--; continue; }
                int v = forward[u][ptr[u]++];
                if (!visited[v]) { visited[v] = true; pending[++top] = v; }
            }
        }
        while (size > 0) {
            int first = finish[--size];
            if (!visited[first]) continue;
            pending[0] = first; int nGroup = 1, min = first; visited[first] = false;
            for (int i=0; i<nGroup; i++) for (int v : back[pending[i]]) if (visited[v]) {
                pending[nGroup++] = v; min = Math.min(min,v); visited[v] = false;
            }
            for (int i=0; i<nGroup; i++) component[pending[i]] = min;
        }
        return component;
    }

    /** Overlapping positive pulses as sorted, disjoint [start,end) intervals, never expanded to ticks. */
    static long[] unionPulses(long[] starts, long[] ends) {
        require(starts.length == ends.length);
        long[] result = new long[Math.multiplyExact(starts.length, 2)];
        int n = 0;
        for (int i = 0; i < starts.length; i++) {
            long a = starts[i], b = ends[i];
            require(a < b && (i == 0 || starts[i-1] <= a));
            if (n > 0 && a <= result[n-1]) result[n-1] = Math.max(result[n-1], b);
            else { result[n++] = a; result[n++] = b; }
        }
        return Arrays.copyOf(result, n);
    }

    /** First toggle reaching the threshold in an inclusive time window, ordered nonnegative ticks. */
    static int burnoutIndex(long[] ticks, int[] torches, long window, int threshold) {
        require(window >= 0 && threshold > 0 && ticks.length == torches.length);
        Map<Integer,Integer> counts = new HashMap<>();
        for (int i = 0, first = 0; i < ticks.length; i++) {
            require(ticks[i] >= 0 && (i == 0 || ticks[i] >= ticks[i-1]));
            while (ticks[i] - ticks[first] > window) counts.merge(torches[first++], -1, Integer::sum);
            if (counts.merge(torches[i], 1, Integer::sum) == threshold) return i;
        }
        return -1;
    }

    /** Keep the prefix, move a tail before the intervening run. One array, no sublists. */
    static int[] reorderPush(int[] order, int pivot, int tail) {
        int split = order.length - tail;
        require(tail >= 0 && pivot >= 0 && pivot <= split);
        int[] target = new int[order.length];
        System.arraycopy(order, 0, target, 0, pivot);
        System.arraycopy(order, split, target, pivot, tail);
        System.arraycopy(order, pivot, target, pivot + tail, split - pivot);
        return target;
    }

    /** Reachable sticky blocks on a pre-filtered <=64 node graph. -1 denotes blocked/over limit.
     * Used only with a limit below 64, so no legal result aliases the failure value. */
    static long stickyClosure(long initial, long[] attached, long blocked, int limit) {
        long valid = bits(attached.length);
        require(limit >= 0 && limit < 64 && (initial & ~valid) == 0);
        long seen = initial, pending = initial;
        while (pending != 0) {
            if ((seen & blocked) != 0 || Long.bitCount(seen) > limit) return -1;
            int i = Long.numberOfTrailingZeros(pending);
            long next = attached[i] & ~seen;
            require((next & ~valid) == 0);
            seen |= next;
            pending = (pending & (pending - 1)) | next;
        }
        return seen;
    }

    /** Stable merge of sub-tick streams sorted within each source. Equal keys retain source order. */
    static int[] mergeTicks(long[][] streams) {
        int[] offsets = new int[streams.length];
        PriorityQueue<Integer> heads = new PriorityQueue<>((a,b) -> {
            int c = Long.compare(streams[a][offsets[a]], streams[b][offsets[b]]);
            return c == 0 ? Integer.compare(a,b) : c;
        });
        int count = 0;
        for (int i = 0; i < streams.length; i++) {
            count = Math.addExact(count, streams[i].length);
            if (streams[i].length > 0) heads.add(i);
        }
        int[] output = new int[count];
        for (int i = 0; i < count; i++) {
            int h = heads.remove();
            output[i] = h;
            if (++offsets[h] < streams[h].length) heads.add(h);
        }
        return output;
    }

    /** Compress a long static chain of compare/subtract nodes into a transfer table for all 16 levels.
     * A locked node retains its provided constant output. Propagation times are out of scope. */
    static int[] comparatorTable(int[] sides, boolean[] subtract, int[] locked) {
        require(sides.length == subtract.length && sides.length == locked.length);
        int[] result = new int[16];
        Arrays.setAll(result, i -> i);
        int start = 0;
        for (int i = sides.length-1; i >= 0; i--) if (locked[i] >= 0) {
            require(locked[i] <= 15);
            Arrays.fill(result,locked[i]);
            start = i+1; break;
        }
        for (int i = start; i < sides.length; i++) {
            int v = sides[i]; require(v >= 0 && v <= 15);
            if (v == 0) continue;
            for (int k = 15; k >= 0 && result[k] > 0; k--) {
                int n = result[k];
                result[k] = n < v ? 0 : subtract[i] ? n-v : n;
            }
        }
        return result;
    }

    /** Max strength of all other power sources at each position. Equal maxima are retained. */
    static int[] otherPower(int[] strengths) {
        int best = 0, next = 0, index = -1;
        for (int i = 0; i < strengths.length; i++) {
            int n = strengths[i]; require(n >= 0 && n <= 15);
            if (n > best) { next = best; best = n; index = i; }
            else if (n > next) next = n;
        }
        int[] result = new int[strengths.length];
        Arrays.fill(result, best);
        if (index >= 0) result[index] = next;
        return result;
    }

    /** Offline design: best total power readable by an ideal sensor with a fixed refractory period.
     * A two-pointer successor table and suffix DP avoid enumerating all pulse subsets. */
    static long sensorCapacity(long[] ticks, int[] power, int cooldown) {
        require(ticks.length == power.length && cooldown > 0);
        int n = ticks.length, next = n;
        long[] dp = new long[n+1];
        for (int i = n-1; i >= 0; i--) {
            require(ticks[i] >= 0 && (i == 0 || ticks[i] >= ticks[i-1]) && power[i] >= 0);
            while (next-1 > i && ticks[next-1]-ticks[i] >= cooldown) next--;
            dp[i] = Math.max(dp[i+1], dp[next]+power[i]);
        }
        return dp[0];
    }

    /** Bottom levels use successive 3x3,5x5,... base squares. Return candidate beacon columns by row. */
    static long[] beaconCenters(long[][] levels, int width) {
        require(width > 0 && width <= 64 && levels.length > 0 && levels.length <= 4);
        long[] candidates = new long[levels[0].length];
        Arrays.fill(candidates, bits(width));
        for (int d = 1; d <= levels.length; d++) {
            long[] rows = levels[d-1];
            require(rows.length == candidates.length);
            for (int z = 0; z < rows.length; z++) {
                if (z < d || z >= rows.length - d) { candidates[z] = 0; continue; }
                long line = bits(width);
                for (int j = z-d; j <= z+d; j++) line &= rows[j];
                for (int j = 1; j <= d; j++) candidates[z] &= (line << j) & (line >>> j);
                candidates[z] &= line;
            }
        }
        return candidates;
    }

    /** Find a contiguous tripwire link to the next hook in +X. Masks cover columns 0..63. */
    static long linkedHooks(long hooks, long string, int distance) {
        require(distance >= 2 && distance < 64 && (hooks & string) == 0);
        long result = 0;
        for (long m = hooks; m != 0; m &= m-1) {
            int from = Long.numberOfTrailingZeros(m);
            long rest = m & (m-1);
            if (rest == 0) break;
            int to = Long.numberOfTrailingZeros(rest);
            if (to-from < 2 || to-from > distance) continue;
            long bridge = bits(to) & ~bits(from+1);
            if ((bridge & ~string) == 0) result |= 1L << from;
        }
        return result;
    }

    /** Resolve priority requests per position. Earliest scheduled time then lower numeric priority then FIFO. */
    static int[] earliestUpdates(long[] position, long[] due, int[] priority) {
        require(position.length == due.length && position.length == priority.length);
        LinkedHashMap<Long,Integer> chosen = new LinkedHashMap<>();
        for (int i = 0; i < due.length; i++) {
            Integer old = chosen.get(position[i]);
            if (old == null || due[i] < due[old] || (due[i] == due[old] && priority[i] < priority[old]))
                chosen.put(position[i],i);
        }
        int[] result = new int[chosen.size()];
        int i = 0;
        for (int id : chosen.values()) result[i++] = id;
        return result;
    }

    /** Return cycle entry and period in an immutable rail successor table. -1 means end. */
    static int[] railCircuit(int[] successor, int start) {
        int a = start, b = start;
        do {
            if (b == -1 || successor[b] == -1) return new int[]{-1,0};
            a = successor[a]; b = successor[successor[b]];
        } while (a != b);
        for (a = start; a != b; a = successor[a], b = successor[b]) {}
        int period = 1;
        for (b = successor[a]; b != a; b = successor[b]) period++;
        return new int[]{a,period};
    }

    /** Compute analog targets of repeated weighted pressure-plate queries by inverse thresholds.
     * Uses the smallest count required to reach each level, no approximate floating-point inversion.
     * Returns one lower bound per signal level, for plugins using exact integer ceilings. */
    static int[] plateThresholds(int capacity) {
        require(capacity > 0);
        int[] lower = new int[16];
        for (int level = 1; level <= 15; level++)
            lower[level] = (int)(((long)(level-1) * capacity)/15) + 1;
        return lower;
    }

    /** Nonempty integer cuboid with exclusive upper bounds. */
    public record Box(int x0, int y0, int z0, int x1, int y1, int z1) {
        public Box { require(x0 < x1 && y0 < y1 && z0 < z1); }
    }

    /** Sweep-and-prune for strict intersections. The callback receives the lower original index first. */
    static void boxPairs(Box[] boxes, LongConsumer pair) {
        long[] order = new long[boxes.length];
        for (int i = 0; i < boxes.length; i++) order[i] = ((long) boxes[i].x0 << 32) | i;
        Arrays.sort(order);
        for (int i = 0; i < boxes.length; i++) {
            int ai = (int) order[i];
            Box a = boxes[ai];
            for (int j = i+1; j < boxes.length; j++) {
                int bi = (int) order[j];
                Box b = boxes[bi];
                if (b.x0 >= a.x1) break;
                if (a.y0 < b.y1 && a.y1 > b.y0 && a.z0 < b.z1 && a.z1 > b.z0)
                    pair.accept(((long) Math.min(ai,bi) << 32) | Math.max(ai,bi));
            }
        }
    }

    /** Greedy, non-overlapping full-cell collision plates for layer y=0. */
    static List<Box> meshLayer(long[] solid) {
        long[] rows = solid.clone();
        List<Box> boxes = new ArrayList<>();
        for (int z = 0; z < rows.length; z++) while (rows[z] != 0) {
            int left = Long.numberOfTrailingZeros(rows[z]);
            int right = left + Long.numberOfTrailingZeros(~(rows[z] >>> left));
            long mask = bits(right) & ~bits(left);
            int end = z;
            while (end < rows.length && (rows[end] & mask) == mask) rows[end++] ^= mask;
            boxes.add(new Box(left,0,z,right,1,end));
        }
        return boxes;
    }

    /** Holes in a covered face using two sparse sorted interval sets, no unit-resolution raster. */
    static long uncoveredSpan(int[] a, int[] b, int width) {
        require(width >= 0 && a.length % 2 == 0 && b.length % 2 == 0);
        int left = 0, right = 0, end = 0, open = 0, last = -1;
        while (left < a.length || right < b.length) {
            boolean first = right == b.length || (left < a.length && a[left] <= b[right]);
            int start = first ? a[left++] : b[right++];
            int finish = first ? a[left++] : b[right++];
            require(start >= 0 && start >= last && start <= finish && finish <= width);
            last = start;
            if (start > end) open += start-end;
            end = Math.max(end, finish);
        }
        return (long) open + width-end;
    }

    /** Integer centre-to-centre ray through full cells. An exact corner touch skips side cells. */
    static int voxelRay(boolean[] solid, int width, int from, int to) {
        grid(width, solid.length);
        Objects.checkIndex(from, solid.length); Objects.checkIndex(to, solid.length);
        int x = from % width, z = from / width;
        int dx = to % width - x, dz = to / width - z;
        int sx = Integer.signum(dx), sz = Integer.signum(dz);
        long a = Math.abs(dx), b = Math.abs(dz), nextX = b, nextZ = a;
        for (;;) {
            int pos = x+z*width;
            if (solid[pos]) return pos;
            if (pos == to) return -1;
            boolean stepX = nextX <= nextZ, stepZ = nextZ <= nextX;
            if (stepX) { x += sx; nextX += 2*b; }
            if (stepZ) { z += sz; nextZ += 2*a; }
        }
    }

    /** Nearest positive displacement before a blocking plane, on sorted prefiltered lanes. */
    static int[] clipLanes(int[] planes, int[] origins, int limit) {
        require(limit >= 0);
        int[] result = new int[origins.length];
        for (int i = 0; i < origins.length; i++) {
            int p = Arrays.binarySearch(planes, origins[i]);
            if (p < 0) p = ~p;
            result[i] = p >= planes.length ? limit : (int) Math.min(limit, (long) planes[p]-origins[i]);
        }
        return result;
    }

    /** First contact of a moving cuboid with a fixed one. Closed contact, axis time intervals, t in [0,1]. */
    static double contactTime(Box moving, Box obstacle, int dx, int dy, int dz) {
        long enter = 0, enterDen = 1, leave = 1, leaveDen = 1;
        for (int k = 0; k < 3; k++) {
            long diff0 = switch(k) {
                case 0 -> (long) obstacle.x0-moving.x1;
                case 1 -> (long) obstacle.y0-moving.y1;
                default -> (long) obstacle.z0-moving.z1;
            };
            long diff1 = switch(k) {
                case 0 -> (long) obstacle.x1-moving.x0;
                case 1 -> (long) obstacle.y1-moving.y0;
                default -> (long) obstacle.z1-moving.z0;
            };
            long speed = k == 0 ? dx : k == 1 ? dy : dz;
            if (speed == 0) {
                if (diff0 > 0 || diff1 < 0) return Double.POSITIVE_INFINITY;
                continue;
            }
            // Absolute coordinate differences are <= 2^32-1, speeds <= 2^31.
            // Compare integer fractions before rounding even on almost-tangent paths.
            long near = speed > 0 ? diff0 : -diff1, far = speed > 0 ? diff1 : -diff0;
            long denominator = Math.abs(speed);
            if (near * enterDen > enter * denominator) { enter = near; enterDen = denominator; }
            if (far * leaveDen < leave * denominator) { leave = far; leaveDen = denominator; }
            if (enter * leaveDen > leave * enterDen) return Double.POSITIVE_INFINITY;
        }
        return (double) enter / enterDen;
    }

    /** Jump directly to the first valid step height not covered by any sorted exclusion interval. */
    static int stepHeight(int[] ceilings, int[] floors, int height, int maxStep) {
        require(ceilings.length == floors.length && height > 0 && maxStep >= 0);
        int step = 0;
        for (int i = 0; i < floors.length; i++) {
            if (floors[i] >= (long) step + height) break;
            step = Math.max(step, ceilings[i]);
            if (step > maxStep) return -1;
        }
        return step;
    }

    /** Exact integer cuboid subtraction with at most six disjoint pieces. */
    static List<Box> subtractBox(Box a, Box cut) {
        int x = Math.max(a.x0,cut.x0), y = Math.max(a.y0,cut.y0), z = Math.max(a.z0,cut.z0);
        int X = Math.min(a.x1,cut.x1), Y = Math.min(a.y1,cut.y1), Z = Math.min(a.z1,cut.z1);
        if (x >= X || y >= Y || z >= Z) return List.of(a);
        List<Box> out = new ArrayList<>(6);
        if (a.x0 < x) out.add(new Box(a.x0,a.y0,a.z0,x,a.y1,a.z1));
        if (X < a.x1) out.add(new Box(X,a.y0,a.z0,a.x1,a.y1,a.z1));
        if (a.y0 < y) out.add(new Box(x,a.y0,a.z0,X,y,a.z1));
        if (Y < a.y1) out.add(new Box(x,Y,a.z0,X,a.y1,a.z1));
        if (a.z0 < z) out.add(new Box(x,y,a.z0,X,Y,z));
        if (Z < a.z1) out.add(new Box(x,y,Z,X,Y,a.z1));
        return List.copyOf(out);
    }

    /** Project boxes onto XZ and calculate their union on compressed Z coordinates.
     * No voxel grid is allocated. Identical X events are evaluated at one boundary. */
    static long shadowArea(Box[] boxes) {
        int n = Math.multiplyExact(boxes.length,2);
        if (n == 0) return 0;
        int[] z = new int[n], counts = new int[n];
        long[] events = new long[n];
        for (int i = 0; i < boxes.length; i++) {
            Box b = boxes[i];
            z[2*i] = b.z0; z[2*i+1] = b.z1;
            events[2*i] = ((long)b.x0 << 32) | (2*i);
            events[2*i+1] = ((long)b.x1 << 32) | (2*i+1);
        }
        Arrays.sort(z); Arrays.sort(events);
        long area = 0, covered = 0, previous = events[0] >> 32;
        for (long event : events) {
            long x = event >> 32;
            area = Math.addExact(area,Math.multiplyExact(x-previous,covered));
            previous = x;
            Box b = boxes[((int)event) >>> 1];
            int stop = Arrays.binarySearch(z,b.z1);
            for (int j = Arrays.binarySearch(z,b.z0); j < stop; j++) {
                long length = (long)z[j+1]-z[j];
                if ((event & 1) == 0) { if (counts[j]++ == 0) covered += length; }
                else if (--counts[j] == 0) covered -= length;
            }
        }
        return area;
    }

    /** Batch ground-contact heights on a fixed 64-layer slab. Returned y is the exclusive top. */
    static int[] landings(long[] columns, int[] limits) {
        require(columns.length == limits.length);
        int[] top = new int[columns.length];
        for (int i = 0; i < columns.length; i++)
            top[i] = 64 - Long.numberOfLeadingZeros(columns[i] & bits(limits[i]));
        return top;
    }

    /** Multi-source cost to a drop for a fixed passability graph. Edges point from drops upstream. */
    static int[] slopeDistance(int[][] upstream, int[] drains, int max) {
        require(max >= 0);
        int[] queue = new int[upstream.length], d = new int[upstream.length];
        Arrays.fill(d, -1);
        int n = 0;
        for (int start : drains) if (d[start] < 0) { d[start] = 0; queue[n++] = start; }
        for (int i = 0; i < n; i++) {
            int v = queue[i];
            if (d[v] == max) continue;
            for (int u : upstream[v]) if (d[u] < 0) { d[u] = d[v]+1; queue[n++] = u; }
        }
        return d;
    }

    /** All cells with at least two cardinal liquid source neighbors, filtered by caller's support rules. */
    static long[] sourcePairs(long[] sources, long[] eligible) {
        require(sources.length == eligible.length);
        long[] out = new long[sources.length];
        for (int i = 0; i < out.length; i++) {
            long a = sources[i] << 1, b = sources[i] >>> 1;
            long c = i == 0 ? 0 : sources[i-1], d = i+1 == out.length ? 0 : sources[i+1];
            out[i] = eligible[i] & ((a & b) | (c & d) | ((a | b) & (c | d)));
        }
        return out;
    }

    /** Minimax overflow elevations on a sealed height grid with an open perimeter. */
    static int[] spillLevels(int[] bed, int width) {
        grid(width, bed.length);
        int[] levels = bed.clone();
        boolean[] seen = new boolean[bed.length];
        PriorityQueue<Integer> queue = new PriorityQueue<>(Comparator.comparingInt(i -> levels[i]));
        for (int i = 0; i < bed.length; i++)
            if (i < width || i >= bed.length-width || i % width == 0 || i % width == width-1) {
                seen[i] = true;
                queue.add(i);
            }
        int[] dir = {-1,1,-width,width};
        while (!queue.isEmpty()) {
            int p = queue.remove();
            for (int step : dir) {
                int j = p+step;
                if (j < 0 || j >= bed.length || seen[j]) continue;
                seen[j] = true;
                levels[j] = Math.max(levels[p], levels[j]);
                queue.add(j);
            }
        }
        return levels;
    }

    /** Precomputed reachability in a <=64-cell planar sponge footprint. Reach one wave at a time. */
    static long spongeReach(long wet, int width, int height, int origin, int depth) {
        require(width > 0 && height > 0 && (long) width*height <= 64 && depth >= 0);
        Objects.checkIndex(origin, width*height);
        long left = 0;
        for (int i = 0; i < width*height; i += width) left |= 1L << i;
        long right = left << (width-1);
        wet &= bits(width*height);
        long front = 1L << origin, removed = 0;
        for (int d = 0; d < depth && front != 0; d++) {
            long z = width == 64 ? 0 : (front << width) | (front >>> width);
            front = (z | ((front & ~left) >>> 1) | ((front & ~right) << 1)) & wet & ~removed & ~(1L << origin);
            removed |= front;
        }
        return removed;
    }

    /** Resolve the direction of flow for a batch of cells using a shared height gradient per undirected edge. */
    static long[] flowGradients(int[] surface, int width) {
        grid(width, surface.length);
        long[] out = new long[Math.multiplyExact(2, surface.length)];
        for (int i = 0; i < surface.length; i++) {
            if (i % width != width-1) {
                long dx = (long) surface[i]-surface[i+1];
                out[2*i] += dx; out[2*i+2] += dx;
            }
            if (i < surface.length-width) {
                long dz = (long) surface[i]-surface[i+width];
                out[2*i+1] += dz; out[2*(i+width)+1] += dz;
            }
        }
        return out;
    }

    /** Flat farmland hydration for radius r. Input can combine multiple water layers. */
    static boolean[] irrigated(boolean[] water, int width, int r) {
        grid(width, water.length);
        require(r >= 0 && r <= 64);
        // Precompute a horizontal reach mask per wet row. OR adjacent rows in word-sized runs.
        int h = water.length / width;
        BitSet[] spans = new BitSet[h];
        for (int i = 0; i < water.length; i++) if (water[i]) {
            int z = i / width, x = i % width;
            if (spans[z] == null) spans[z] = new BitSet();
            spans[z].set(Math.max(0, x-r), (int)Math.min(width, (long)x+r+1));
        }
        boolean[] result = new boolean[water.length];
        BitSet row = new BitSet();
        for (int z = 0; z < h; z++) {
            row.clear();
            int end = (int) Math.min(h, (long)z+r+1);
            for (int j = Math.max(0, z-r); j < end; j++) if (spans[j] != null) row.or(spans[j]);
            for (int x = row.nextSetBit(0); x >= 0; x = row.nextSetBit(x+1)) result[z*width+x] = true;
        }
        return result;
    }

    /** Column spans of a pitched dripstone assembly. Skip solid runs using inverted occupancy. */
    static int[] dripLengths(long[] tips, long[] spikes) {
        require(tips.length == spikes.length);
        int[] lengths = new int[tips.length];
        for (int i = 0; i < tips.length; i++) {
            long m = tips[i] & spikes[i]; int best = 0;
            while (m != 0) {
                int p = Long.numberOfTrailingZeros(m), n = Long.numberOfTrailingZeros(~(spikes[i] >>> p));
                best = Math.max(best,n);
                m &= ~bits(p+n);
            }
            lengths[i] = best;
        }
        return lengths;
    }

    /** Remove unsupported decoration chains in child-before-parent order, without recursion.
     * One parent per node. Cycles cannot be safely dismantled. */
    static int[] detachOrder(int[] support) {
        int[] children = new int[support.length], order = new int[support.length];
        for (int p : support) if (p != -1) children[p]++;
        int n = 0;
        for (int i = 0; i < support.length; i++) if (children[i] == 0) order[n++] = i;
        for (int i = 0; i < n; i++) {
            int p = support[order[i]];
            if (p != -1 && --children[p] == 0) order[n++] = p;
        }
        require(n == support.length);
        return order;
    }

    /** Same-crop density penalty for all rows. No growth random draws, updates or world reads. */
    static long[] crowdedCrops(long[] crop) {
        long[] result = new long[crop.length];
        for (int i = 0; i < crop.length; i++) {
            long row = crop[i], sides = (row << 1) | (row >>> 1);
            long adjacent = (i == 0 ? 0 : crop[i-1]) | (i+1 == crop.length ? 0 : crop[i+1]);
            result[i] = row & ((sides & adjacent) | (adjacent >>> 1) | (adjacent << 1));
        }
        return result;
    }

    /** Virtual sorter availability for an ideal, one-directional pipeline of identical input items.
     * Stage j accepts at most one per period. Never applies a cooldown to a real hopper. */
    static long[] pipelineReady(long[] arrivals, int[] periods, long[] firstOpen) {
        require(periods.length == firstOpen.length);
        long[] ready = firstOpen.clone(), result = new long[arrivals.length];
        for (int p : periods) require(p >= 1);
        for (int i = 0; i < arrivals.length; i++) {
            long now = arrivals[i]; require(now >= 0 && (i == 0 || now >= arrivals[i-1]));
            for (int j = 0; j < periods.length; j++) {
                long sent = Math.max(now, ready[j]);
                ready[j] = Math.addExact(sent, periods[j]);
                now = Math.addExact(sent,1);
            }
            result[i] = now;
        }
        return result;
    }
}

package io.pulseguard.lab;

import java.util.*;
import java.util.function.*;

/**
 * Optional synchronous operations for plugin-owned simulations and read-only snapshots.
 * No server hooks, chunk access or world writes. Callers supply dense, zero-based IDs,
 * stable input and pure callbacks. The caller chooses tie rules and verifies live state
 * before acting. These contracts describe this API, not the whole vanilla AI or combat loop.
 */
public final class EntityKernels {
    private EntityKernels() {}
    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid snapshot or range");
    }
    private static void same(int n, int actual) {
        if (n != actual) throw new IllegalArgumentException("Parallel arrays differ in length");
    }
    private static int id(int i, int n) { return Objects.checkIndex(i, n); }
    private static int root(int[] tree, int i) {
        while (tree[i] != i) {
            tree[i] = tree[tree[i]];
            i = tree[i];
        }
        return i;
    }

    /** E001. Equal labels mean connectivity when edges can be traversed both ways. */
    static int[] routeIslands(int[][] links) {
        int[] parent = new int[links.length];
        byte[] rank = new byte[links.length];
        Arrays.setAll(parent, i -> i);
        for (int i = 0; i < links.length; i++) for (int j : links[i]) {
            int a = root(parent, i), b = root(parent, id(j, parent.length));
            if (a == b) continue;
            if (rank[a] < rank[b]) parent[a] = b;
            else {
                parent[b] = a;
                if (rank[a] == rank[b]) rank[a]++;
            }
        }
        for (int i = 0; i < links.length; i++) parent[i] = root(parent, i);
        return parent;
    }

    /** E002. Minimum number of paid actions on directed edges of cost 0 or 1. -1 if unreachable. */
    static int[] actionCosts(int[][] links, int[][] cost, int source) {
        int n = links.length;
        same(n, cost.length);
        int[] dist = new int[n];
        Arrays.fill(dist, -1);
        boolean[] closed = new boolean[n];
        var q = new ArrayDeque<Integer>();
        dist[id(source, n)] = 0;
        q.add(source);
        while (!q.isEmpty()) {
            int u = q.removeFirst();
            if (closed[u]) continue;
            closed[u] = true;
            same(links[u].length, cost[u].length);
            for (int i = 0; i < links[u].length; i++) {
                int v = id(links[u][i], n), c = cost[u][i];
                require(c == 0 || c == 1);
                if (dist[v] >= 0 && dist[v] <= dist[u] + c) continue;
                dist[v] = dist[u] + c;
                if (c == 0) q.addFirst(v);
                else q.addLast(v);
            }
        }
        return dist;
    }

    /** E003. Reverse, unit-cost adjacency. Goals point to themselves. Ties use discovery order. */
    static int[] sharedNextHop(int[][] incoming, int[] goals) {
        int n = incoming.length;
        int[] queue = new int[n], hop = new int[n];
        Arrays.fill(hop, -1);
        int tail = 0;
        for (int g : goals) if (hop[id(g, n)] < 0) {
            hop[g] = g;
            queue[tail++] = g;
        }
        for (int head = 0; head < tail; head++) {
            int u = queue[head];
            for (int v : incoming[u]) if (hop[id(v, n)] < 0) {
                hop[v] = u;
                queue[tail++] = v;
            }
        }
        return hop;
    }

    /** E004. Lower bounds for a fixed goal. Rows are distances from landmarks on the
     * same undirected graph. -1 denotes missing data. Invalidate after a graph change. */
    static int[] landmarkBounds(int nodes, int[][] distances, int goal) {
        id(goal, nodes);
        int[] result = new int[nodes];
        for (int[] row : distances) {
            same(nodes, row.length);
            if (row[goal] < 0) continue;
            for (int i = 0; i < nodes; i++) if (row[i] >= 0) {
                result[i] = Math.max(result[i], Math.abs(row[i] - row[goal]));
            }
        }
        return result;
    }

    /** E005. Lossless run endpoints (indices) for identical integer displacements.
     * Only for reconstructible route data, never removes game waypoint callbacks. */
    static int[] displacementRuns(int[] x, int[] y, int[] z) {
        int n = x.length;
        same(n, y.length);
        same(n, z.length);
        if (n < 2) return new int[n];
        int[] out = new int[n];
        int count = 1;
        for (int i = 1; i < n - 1; i++) {
            if (2L*x[i] != (long)x[i-1] + x[i+1] || 2L*y[i] != (long)y[i-1] + y[i+1]
                    || 2L*z[i] != (long)z[i-1] + z[i+1]) out[count++] = i;
        }
        out[count++] = n - 1;
        return Arrays.copyOf(out, count);
    }

    private record Width(int node, int value) {}

    /** E006. Widest route from source for arbitrary nonnegative edge clearances.
     * Source has unbounded width. -1 indicates no connection. */
    static int[] routeWidths(int[][] links, int[][] widths, int source) {
        int n = links.length;
        same(n, widths.length);
        int[] best = new int[n];
        Arrays.fill(best, -1);
        var q = new PriorityQueue<>(Comparator.comparingInt(Width::value).reversed());
        best[id(source, n)] = Integer.MAX_VALUE;
        q.add(new Width(source, Integer.MAX_VALUE));
        while (!q.isEmpty()) {
            Width current = q.remove();
            int u = current.node;
            if (best[u] != current.value) continue;
            same(links[u].length, widths[u].length);
            for (int i = 0; i < links[u].length; i++) {
                int v = id(links[u][i], n), w = widths[u][i];
                require(w >= 0);
                int width = Math.min(w, best[u]);
                if (width > best[v]) q.add(new Width(v, best[v] = width));
            }
        }
        return best;
    }

    /** E007. Shortest subsequence over caller-certified safe forward shortcuts.
     * Input describes links between waypoint indices, including mandatory transitions.
     * Empty if no valid route. Never infers a shortcut from distance alone. */
    static int[] shortcutPlan(int[][] forward) {
        int n = forward.length;
        if (n == 0) return new int[0];
        int[] len = new int[n], next = new int[n];
        len[n - 1] = 1;
        for (int i = n - 2; i >= 0; i--) for (int j : forward[i]) {
            require(i < j && j < n);
            if (len[j] > 0 && (len[i] == 0 || len[j] + 1 < len[i])) {
                len[i] = len[j] + 1;
                next[i] = j;
            }
        }
        int[] route = new int[len[0]];
        for (int i = 0, j = 0; i < route.length; i++, j = next[j]) route[i] = j;
        return route;
    }

    /** E008. Length of longest old route suffix equal to a new route prefix.
     * IDs must include movement mode and all state that affects node interchangeability. */
    static int routeOverlap(int[] previous, int[] next) {
        int n = Math.min(previous.length, next.length);
        if (n == 0) return 0;
        int[] border = new int[n];
        for (int i = 1, j = 0; i < n; i++) {
            while (j > 0 && next[i] != next[j]) j = border[j-1];
            if (next[i] == next[j]) j++;
            border[i] = j;
        }
        int j = 0;
        for (int i = previous.length - n; i < previous.length; i++) {
            while (j > 0 && previous[i] != next[j]) j = border[j-1];
            if (previous[i] == next[j]) j++;
        }
        return j;
    }

    /** E009. Batch queries over a deterministic patrol automaton, using binary lifting.
     * Nodes must have exactly one successor. No per-step effects or server movement. */
    static int[] patrolStates(int[] successor, int[] starts, long[] steps) {
        same(starts.length, steps.length);
        int n = successor.length;
        long mask = 0;
        for (int s : successor) id(s, n);
        for (int s : starts) id(s, n);
        for (long k : steps) { require(k >= 0); mask |= k; }
        int[] out = starts.clone(), table = successor, buffer = new int[n];
        for (long bit = 1; bit > 0 && bit <= mask; bit <<= 1) {
            for (int i = 0; i < out.length; i++) if ((steps[i] & bit) != 0) out[i] = table[out[i]];
            if (bit > (mask >>> 1)) break;
            for (int i = 0; i < n; i++) buffer[i] = table[table[i]];
            int[] old = table;
            table = buffer;
            buffer = old == successor ? new int[n] : old;
        }
        return out;
    }

    /** E010. Chronological loop erasure for undirected or directed walks over pure state IDs.
     * A revisited ID must imply identical future transitions and no mandatory intermediate action. */
    static int[] eraseDetours(int nodes, int[] walk) {
        require(nodes >= 0);
        int[] position = new int[nodes], stack = new int[Math.min(nodes, walk.length)];
        int count = 0;
        for (int v : walk) {
            int at = position[id(v, nodes)];
            if (at > 0) {
                while (count > at) position[stack[--count]] = 0;
            } else {
                stack[count++] = v;
                position[v] = count;
            }
        }
        return Arrays.copyOf(stack, count);
    }


    /** E011. Ordered, non-preemptive goals. Bit 63 is available as a flag.
     * Inputs describe already eligible goals. Callback-based preemption is outside this model. */
    static BitSet reserveGoals(long[] flags, long occupied) {
        BitSet selected = new BitSet(flags.length);
        for (int i = 0; i < flags.length; i++) {
            if ((flags[i] & occupied) != 0) continue;
            selected.set(i);
            occupied |= flags[i];
        }
        return selected;
    }

    /** E012. One bit per agent (up to 64), one word per registered memory slot. */
    static long matchingMemories(long cohort, long[] present, int[] required, int[] forbidden) {
        for (int i : required) cohort &= present[i];
        for (int i : forbidden) cohort &= ~present[i];
        return cohort;
    }

    /** E013. Merge two timestamp-sorted streams in linear time.
     * A memory occupies [start, expiry). Starts and expiries may be independently sorted.
     * Infinite memories must be omitted from the expiry stream. */
    static int[] liveMemories(long[] starts, long[] expiries, long[] samples) {
        ordered(starts);
        ordered(expiries);
        ordered(samples);
        require(expiries.length <= starts.length);
        for (int j = 0; j < expiries.length; j++) require(starts[j] <= expiries[j]);
        int[] counts = new int[samples.length];
        for (int i = 0, begin = 0, end = 0; i < samples.length; i++) {
            while (begin < starts.length && starts[begin] <= samples[i]) begin++;
            while (end < expiries.length && expiries[end] <= samples[i]) end++;
            counts[i] = begin - end;
        }
        return counts;
    }
    private static void ordered(long[] a) {
        for (int i = 1; i < a.length; i++) require(a[i-1] <= a[i]);
    }

    /** E014. Compile small cyclic step schedules to an O(1) lookup by local tick.
     * Keys must be strictly increasing. Before the first key the last activity applies. */
    static int[] dailySchedule(int period, int[] keys, int[] activities) {
        require(period > 0 && keys.length != 0);
        same(keys.length, activities.length);
        int[] table = new int[period];
        int from = 0, current = activities[activities.length-1];
        for (int i = 0; i < keys.length; i++) {
            int t = id(keys[i], period);
            require(i == 0 || t > from);
            Arrays.fill(table, from, t, current);
            current = activities[i];
            from = t;
        }
        Arrays.fill(table, from, period, current);
        return table;
    }

    /** E015. Weighted choices without replacement, using a Fenwick tree.
     * Caller supplies one zero-based ticket below the remaining total per pick.
     * This is an explicit ticket model, not a substitute for a random-key shuffle. */
    static int[] behaviorDraws(int[] weights, long[] tickets) {
        int n = weights.length;
        long[] tree = new long[Math.addExact(n, 1)];
        long sum = 0;
        for (int i = 1; i <= n; i++) {
            require(weights[i-1] >= 0);
            sum += weights[i-1];
            tree[i] += weights[i-1];
            int p = i + (i & -i);
            if (p > 0 && p <= n) tree[p] += tree[i];
        }
        int[] picked = new int[tickets.length];
        for (int j = 0; j < tickets.length; j++) {
            long ticket = tickets[j];
            require(ticket >= 0 && ticket < sum);
            int at = 0;
            for (int bit = Integer.highestOneBit(n); bit != 0; bit >>>= 1) {
                int k = at + bit;
                if (k <= n && tree[k] <= ticket) {
                    at = k;
                    ticket -= tree[k];
                }
            }
            picked[j] = at;
            sum -= weights[at];
            for (int k = at + 1; k > 0 && k <= n; k += k & -k) tree[k] -= weights[at];
        }
        return picked;
    }

    /** E016. First visible candidate per ordered request for one immutable observer.
     * Evaluates a candidate once across all requests. Identities are dense for one pass. */
    static int[] firstVisible(int identities, int[][] priority, IntPredicate visible) {
        require(identities >= 0);
        byte[] state = new byte[identities];
        int[] out = new int[priority.length];
        Arrays.fill(out, -1);
        for (int i = 0; i < priority.length; i++) {
            for (int candidate : priority[i]) {
                id(candidate, identities);
                if (state[candidate] == 0) state[candidate] = (byte)(visible.test(candidate) ? 1 : -1);
                if (state[candidate] > 0) { out[i] = candidate; break; }
            }
        }
        return out;
    }

    /** E017. One candidate can satisfy several independent needs. First tie wins. */
    static int[] nearestByNeed(long[] qualified, long[] distanceSquared, int needs) {
        same(qualified.length, distanceSquared.length);
        require(needs >= 0 && needs <= 64);
        int[] best = new int[needs];
        Arrays.fill(best, -1);
        long mask = needs == 64 ? -1L : (1L << needs)-1;
        for (int i = 0; i < qualified.length; i++) {
            require(distanceSquared[i] >= 0);
            for (long bits = qualified[i] & mask; bits != 0; bits &= bits - 1) {
                int k = Long.numberOfTrailingZeros(bits);
                if (best[k] < 0 || distanceSquared[i] < distanceSquared[best[k]]) best[k] = i;
            }
        }
        return best;
    }

    /** E018. Stable descending score, bounded memory proportional to the result. */
    static int[] topThreats(int[] scores, int limit) {
        require(limit >= 0);
        if (limit == 0 || scores.length == 0) return new int[0];
        var heap = new PriorityQueue<Integer>((a,b) -> {
            int c = Integer.compare(scores[a], scores[b]);
            return c != 0 ? c : Integer.compare(b,a);
        });
        for (int i = 0; i < scores.length; i++) {
            if (heap.size() < limit) heap.add(i);
            else if (scores[i] > scores[heap.element()]) {
                heap.remove();
                heap.add(i);
            }
        }
        int[] best = new int[heap.size()];
        for (int i = best.length - 1; i >= 0; i--) best[i] = heap.remove();
        return best;
    }

    /** E019. Integer 90-degree horizontal field of view, inclusive edges. A co-located
     * target is outside. Integer components are limited to +/-1 billion to avoid overflow. */
    static BitSet inSightCone(int faceX, int faceZ, int[] dx, int[] dz) {
        same(dx.length, dz.length);
        require(faceX != 0 || faceZ != 0);
        bounded(faceX);
        bounded(faceZ);
        BitSet mask = new BitSet(dx.length);
        for (int i = 0; i < dx.length; i++) {
            long x = bounded(dx[i]), z = bounded(dz[i]);
            long dot = x*faceX + z*faceZ;
            if (dot > 0 && Math.abs(x*faceZ - z*faceX) <= dot) mask.set(i);
        }
        return mask;
    }
    private static int bounded(int v) {
        require(v >= -1_000_000_000 && v <= 1_000_000_000);
        return v;
    }

    /** E020. A successful sensor observation is remembered for its tick and the next
     * hold ticks. Skip whole unsuccessful runs when the observation stream is sparse. */
    static BitSet rememberSightings(BitSet positives, int ticks, int hold) {
        require(ticks >= 0 && hold >= 0 && positives.length() <= ticks);
        BitSet out = new BitSet();
        int start = positives.nextSetBit(0);
        while (start >= 0) {
            int end = positives.nextClearBit(start);
            int until = (int)Math.min((long)ticks, (long)end + hold);
            int candidate = positives.nextSetBit(end);
            while (candidate >= 0 && candidate <= until) {
                end = positives.nextClearBit(candidate);
                until = (int)Math.min((long)ticks, (long)end + hold);
                candidate = positives.nextSetBit(end);
            }
            out.set(start, until);
            start = candidate;
        }
        return out;
    }


    /** E021. Hypothetical fixed immunity windows for one defender. Inside an open
     * window only increases over its peak count. Zero hits do not start a window. */
    static int[] immunityDeltas(long[] ticks, int[] hits, long period) {
        ordered(ticks);
        same(ticks.length, hits.length);
        require(period > 0);
        int[] result = new int[ticks.length];
        long begin = 0;
        int peak = 0;
        for (int i = 0; i < ticks.length; i++) {
            require(ticks[i] >= 0 && hits[i] >= 0);
            if (hits[i] == 0) continue;
            if (peak == 0 || ticks[i] - begin >= period) {
                peak = 0;
                begin = ticks[i];
            }
            if (hits[i] > peak) {
                result[i] = hits[i] - peak;
                peak = hits[i];
            }
        }
        return result;
    }

    /** E022. Index of the earliest largest hit within the inclusive trailing duration at
     * each record, including that record. Equal timestamps retain encounter order. */
    static int[] strongestRecentHit(long[] ticks, int[] hits, long duration) {
        ordered(ticks);
        same(ticks.length, hits.length);
        require(duration >= 0);
        int[] winner = new int[hits.length], deque = new int[hits.length];
        int head = 0, tail = 0;
        for (int i = 0; i < hits.length; i++) {
            require(ticks[i] >= 0 && hits[i] >= 0);
            while (head < tail && ticks[i] - ticks[deque[head]] > duration) head++;
            while (head < tail && hits[deque[tail-1]] < hits[i]) tail--;
            deque[tail++] = i;
            winner[i] = deque[head];
        }
        return winner;
    }

    public record Motion(double position, double velocity) {}

    /** E023. Approximate, unobstructed one-axis forecast for p += v; v = drag*v + impulse.
     * Floating-point regrouping is intentional. Never use to decide actual impacts. */
    static Motion flightPreview(double position, double velocity, double drag, double impulse, long ticks) {
        require(Double.isFinite(position) && Double.isFinite(velocity) && Double.isFinite(impulse)
                && drag >= 0 && drag <= 1 && ticks >= 0);
        double scale = 1, offset = 0;
        while (ticks != 0) {
            if ((ticks & 1) != 0) {
                position += scale * velocity + offset;
                velocity = drag * velocity + impulse;
            }
            ticks >>>= 1;
            if (ticks == 0) break;
            offset = 2 * offset + scale * impulse;
            scale *= 1 + drag;
            impulse *= 1 + drag;
            drag *= drag;
        }
        require(Double.isFinite(position) && Double.isFinite(velocity));
        return new Motion(position, velocity);
    }

    /** E024. Pick unique eligible contacts in supplied hit order. Stops at the first
     * blocking contact, even if previously pierced. Returns indices in the input list. */
    static int[] piercingOrder(int[] contacts, BitSet previous, BitSet blockedAt, int limit) {
        require(limit >= 0);
        int[] selected = new int[Math.min(limit, contacts.length)];
        int used = 0;
        var seen = new HashSet<Integer>();
        for (int i = 0; i < contacts.length && used < limit; i++) {
            if (blockedAt.get(i)) break;
            int target = contacts[i];
            if (!previous.get(target) && seen.add(target)) selected[used++] = i;
        }
        return Arrays.copyOf(selected, used);
    }

    /** E025. Static effects of one kind, all active now. Find exactly the candidates
     * that become strongest before they expire. Earlier input wins equal potency. */
    static int[] effectFrontier(int[] power, long[] ttl) {
        same(power.length, ttl.length);
        var longest = new TreeMap<Long, Integer>();
        for (int i = 0; i < power.length; i++) {
            require(ttl[i] >= 0);
            if (ttl[i] == 0) continue;
            Integer old = longest.get(ttl[i]);
            if (old == null || power[i] > power[old]) longest.put(ttl[i], i);
        }
        int[] order = new int[longest.size()];
        int count = 0, best = -1;
        for (int i : longest.descendingMap().values()) {
            if (best == -1 || power[i] > power[best] || (power[i] == power[best] && i < best)) {
                best = i;
                order[order.length - 1 - count++] = i;
            }
        }
        return Arrays.copyOfRange(order, order.length - count, order.length);
    }

    /** E026. First zero-based break event for several items under the same resolved wear.
     * No repairs. -1 if still intact. Break chances have already been resolved. */
    static int[] breakEvents(int[] wear, int[] durability) {
        long[] sum = new long[wear.length];
        long total = 0;
        for (int i = 0; i < wear.length; i++) {
            require(wear[i] >= 0);
            sum[i] = total += wear[i];
        }
        int[] result = new int[durability.length];
        for (int i = 0; i < durability.length; i++) {
            require(durability[i] > 0);
            int lo = 0, hi = wear.length;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (sum[mid] >= durability[i]) hi = mid;
                else lo = mid + 1;
            }
            result[i] = lo == wear.length ? -1 : lo;
        }
        return result;
    }

    /** E027. Minimum positive integer starting health to stay strictly above zero after
     * every delta, with healing capped at maxHealth. -1 means no feasible start. */
    static int requiredHealth(int[] deltas, int maxHealth) {
        require(maxHealth > 0);
        long needed = 1;
        for (int i = deltas.length - 1; i >= 0; i--) {
            needed = Math.max(1L, needed - deltas[i]);
            if (needed > maxHealth) return -1;
        }
        return (int)needed;
    }

    /** E028. Earliest continuous, nonnegative intercept in a planar, constant-speed
     * model with no gravity or obstruction. +Infinity if none. For visual aiming only.
     * Input magnitudes are limited to keep the discriminant in finite range. */
    static double aimPreview(double x, double z, double vx, double vz, double speed) {
        require(Math.abs(x) <= 1e12 && Math.abs(z) <= 1e12 && Math.abs(vx) <= 1e12
                && Math.abs(vz) <= 1e12 && speed > 0 && speed <= 1e12);
        double a = vx*vx + vz*vz - speed*speed;
        double b = 2*(x*vx + z*vz), c = x*x + z*z;
        if (c == 0) return 0;
        if (a == 0) return b < 0 ? -c/b : Double.POSITIVE_INFINITY;
        double d = b*b - 4*a*c;
        if (d < 0) return Double.POSITIVE_INFINITY;
        double q = -0.5 * (b + Math.copySign(Math.sqrt(d), b));
        if (q == 0) return Double.POSITIVE_INFINITY;
        double t1 = q/a, t2 = c/q;
        return Math.min(t1 < 0 ? Double.POSITIVE_INFINITY : t1, t2 < 0 ? Double.POSITIVE_INFINITY : t2);
    }

    /** E029. Minimum summed cooldowns to meet or exceed each health threshold.
     * Planner for independent repeatable attacks with fixed integer outcomes. Includes
     * the final attack's delay and returns -1 for impossible positive thresholds. */
    static long[] attackBudget(int[] damage, int[] delay, int maxHealth) {
        same(damage.length, delay.length);
        require(maxHealth >= 0 && maxHealth <= 1_000_000 && (long) maxHealth * damage.length <= 16_000_000L);
        for (int i = 0; i < damage.length; i++) require(damage[i] > 0 && delay[i] >= 0);
        long[] time = new long[Math.addExact(maxHealth, 1)];
        for (int hp = 1; hp <= maxHealth; hp++) {
            long best = Long.MAX_VALUE;
            for (int j = 0; j < damage.length; j++)
                best = Math.min(best, time[Math.max(0, hp - damage[j])] + delay[j]);
            time[hp] = best == Long.MAX_VALUE ? -1 : best;
        }
        return time;
    }

    /** E030. Resolve ownership through projectile chains, memoizing shared tails.
     * -1 input denotes an ultimate owner. -1 output means a cycle or a chain into one. */
    static int[] ultimateOwners(int[] parent) {
        int n = parent.length;
        int[] owner = new int[n], stack = new int[n];
        Arrays.fill(owner, -2);
        for (int source = 0; source < n; source++) {
            int k = 0, i = source;
            while (owner[i] == -2) {
                stack[k++] = i;
                owner[i] = -1;
                if (parent[i] == -1) { owner[i] = i; break; }
                i = id(parent[i], n);
            }
            while (k > 0) owner[stack[--k]] = owner[i];
        }
        return owner;
    }


    /** Each subtree occupies order[first[id]..end[id]), with the mount itself first. */
    public record MountOrder(int[] order, int[] first, int[] end) {}

    /** E031. Flatten a snapshot of passenger trees. Parent -1 denotes a root.
     * Siblings follow input order. Reject ownership cycles rather than guessing a root. */
    static MountOrder passengerRanges(int[] vehicle) {
        int n = vehicle.length;
        int[] child = new int[n], sibling = new int[n];
        Arrays.fill(child, -1);
        for (int i = n - 1; i >= 0; i--) if (vehicle[i] != -1) {
            int v = id(vehicle[i], n);
            sibling[i] = child[v];
            child[v] = i;
        }
        int[] order = new int[n], first = new int[n], end = new int[n];
        int cursor = 0;
        for (int root = 0; root < n; root++) if (vehicle[root] == -1) {
            int u = root;
            while (true) {
                first[u] = cursor;
                order[cursor++] = u;
                if (child[u] != -1) { u = child[u]; continue; }
                while (u != root && sibling[u] == -1) {
                    end[u] = cursor;
                    u = vehicle[u];
                }
                end[u] = cursor;
                if (u == root) break;
                u = sibling[u];
            }
        }
        require(cursor == n);
        return new MountOrder(order, first, end);
    }

    /** E032. Counts for repeated greedy XP splits. Denominations are positive, strictly
     * decreasing and end in one. Does not merge award events or create any orbs. */
    static long[] orbCounts(long xp, int[] values) {
        require(xp >= 0 && values.length > 0 && values[values.length-1] == 1);
        long[] counts = new long[values.length];
        for (int i = 0; i < values.length; i++) {
            require(values[i] > 0 && (i == 0 || values[i] < values[i-1]));
            counts[i] = xp / values[i];
            xp %= values[i];
        }
        return counts;
    }

    /** E033. In a supplied neighborhood, form ordered candidate chains by XP value and
     * ID residue. next[i] is the next matching index, or -1. Caller must recheck all
     * other rules, including liveness, distance and any plugin vetoes. */
    static int[] orbCandidateLinks(int[] values, int[] ids, int modulus) {
        same(values.length, ids.length);
        require(modulus > 0);
        var head = new HashMap<Long, Integer>();
        int[] next = new int[values.length];
        for (int i = values.length - 1; i >= 0; i--) {
            long key = ((long)values[i] << 32) | Math.floorMod(ids[i], modulus);
            Integer j = head.put(key, i);
            next[i] = j == null ? -1 : j;
        }
        return next;
    }

    /** E034. Test nonnegative inverse-distance spawning potential against an inclusive
     * cap. Inputs are prevalidated nonnegative charges and finite positive squared
     * distances. Only the visited prefix is read. Never reorder floating additions. */
    static boolean passesSpawnPotential(double[] charges, double[] squared, double cap) {
        same(charges.length, squared.length);
        require(Double.isFinite(cap) && cap >= 0);
        double sum = 0;
        for (int i = 0; i < charges.length; i++) {
            require(Double.isFinite(charges[i]) && charges[i] >= 0
                    && Double.isFinite(squared[i]) && squared[i] > 0);
            if (charges[i] == 0) continue;
            sum += charges[i] / Math.sqrt(squared[i]);
            if (sum > cap) return false;
        }
        return true;
    }

    /** E035. Offline local spawn projections for ONE category, processing candidates
     * in order. A candidate needs at least one observer below cap and then counts
     * against every distinct observing player. Does not approve actual spawns. */
    static BitSet localSpawnPlan(int[] room, int[][] players) {
        int[] left = room.clone(), visit = new int[room.length];
        BitSet accepted = new BitSet(players.length);
        for (int i = 0; i < players.length; i++) {
            boolean open = false;
            for (int p : players[i]) if (left[id(p,room.length)] > 0) { open = true; break; }
            if (!open) continue;
            accepted.set(i);
            for (int p : players[i]) if (visit[p] != i+1) {
                visit[p] = i+1;
                if (left[p] > 0) left[p]--;
            }
        }
        return accepted;
    }

    /** E036. On x = 0..size-1, return the columns whose nearest observer lies within
     * (minRadius,maxRadius]. dy and dz are offsets from the query line. Distances use
     * exact integer cells, radii <= 1e9 and no loaded-chunk or biome assumptions. */
    static BitSet spawnBand(int size, int[] x, int[] dy, int[] dz, int minRadius, int maxRadius) {
        same(x.length, dy.length);
        same(x.length, dz.length);
        require(size >= 0 && minRadius >= 0 && minRadius <= maxRadius && maxRadius <= 1_000_000_000);
        BitSet near = new BitSet(), far = new BitSet();
        for (int i = 0; i < x.length; i++) {
            long y = bounded(dy[i]), z = bounded(dz[i]);
            long d2 = y*y + z*z;
            markRange(near, size, x[i], (long)minRadius*minRadius - d2);
            markRange(far, size, x[i], (long)maxRadius*maxRadius - d2);
        }
        far.andNot(near);
        return far;
    }
    private static void markRange(BitSet mask, int size, long center, long radius2) {
        if (radius2 < 0) return;
        long r = (long)Math.sqrt(radius2);
        if (r*r > radius2) r--;
        if ((r+1)*(r+1) <= radius2) r++;
        long from = Math.max(0, center-r), to = Math.min(size, center+r+1);
        if (from < to) mask.set((int)from,(int)to);
    }

    /** E037. Tick of the first negative air level in a piecewise constant model.
     * Positive rates refill to maxAir. -1 means no exhaustion. The first tick is 1. */
    static long airHorizon(int air, int maxAir, int[] rates, int[] lengths) {
        require(air >= 0 && maxAir >= air);
        same(rates.length, lengths.length);
        long elapsed = 0;
        for (int i = 0; i < rates.length; i++) {
            require(lengths[i] >= 0);
            long net = air + (long)rates[i] * lengths[i];
            if (net < 0) return elapsed + air / -(long)rates[i] + 1;
            air = (int)Math.min(maxAir, net);
            elapsed += lengths[i];
        }
        return -1;
    }

    /** E038. Pick one available item per sorted opportunity, earliest expiry first.
     * Inputs sorted by unlock time, with exclusive expiry. Pure pickup planning only. */
    static int[] pickupWindows(long[] unlock, long[] expires, long[] opportunities) {
        same(unlock.length, expires.length);
        ordered(unlock);
        ordered(opportunities);
        var heap = new PriorityQueue<Integer>(Comparator.comparingLong((Integer i) -> expires[i]).thenComparingInt(i -> i));
        int[] selected = new int[opportunities.length];
        int cursor = 0;
        for (int i = 0; i < opportunities.length; i++) {
            long now = opportunities[i];
            while (cursor < unlock.length && unlock[cursor] <= now) heap.add(cursor++);
            while (!heap.isEmpty() && expires[heap.element()] <= now) heap.remove();
            selected[i] = heap.isEmpty() ? -1 : heap.remove();
        }
        return selected;
    }

    /** E039. Maximum distinct-family pairing count with a witness. Entries are flattened
     * pairs of input indices. Caller prefilters all other breeding conditions. */
    static int[] crossFamilyPairs(int[] family) {
        int n = family.length;
        var count = new LinkedHashMap<Integer, Integer>();
        int largest = 0;
        for (int f : family) largest = Math.max(largest, count.merge(f, 1, Integer::sum));
        int pairs = Math.min(n / 2, n - largest);
        int[] grouped = new int[n], output = new int[pairs * 2];
        int pos = 0;
        for (var e : count.entrySet()) {
            pos += e.getValue();
            e.setValue(pos);
        }
        for (int i = n-1; i >= 0; i--) grouped[count.merge(family[i], -1, Integer::sum)] = i;
        int stride = Math.max(largest, pairs);
        for (int i = 0; i < pairs; i++) {
            output[2*i] = grouped[i];
            output[2*i+1] = grouped[i+stride];
        }
        return output;
    }

    public record Point(int x, int y, int z) {
        public Point {
            require(Math.abs((long)x) <= 100_000_000 && Math.abs((long)y) <= 100_000_000
                    && Math.abs((long)z) <= 100_000_000);
        }
    }

    /** E040. For each mob, index of nearest observer (-1 if none). Observers must be
     * sorted by x and tie on earliest index. Integer sample coordinates, one world. */
    static int[] closestObserver(Point[] sorted, Point[] mobs) {
        for (int i = 1; i < sorted.length; i++) require(sorted[i-1].x <= sorted[i].x);
        int[] index = new int[mobs.length];
        for (int i = 0; i < mobs.length; i++) {
            Point mob = mobs[i];
            int lo = 0, hi = sorted.length;
            while (lo < hi) {
                int mid = (lo+hi) >>> 1;
                if (sorted[mid].x < mob.x) lo = mid+1;
                else hi = mid;
            }
            int left = lo-1, right = lo, best = -1;
            long d2 = Long.MAX_VALUE;
            while (left >= 0 || right < sorted.length) {
                int a = left < 0 ? Integer.MAX_VALUE : mob.x - sorted[left].x;
                int b = right == sorted.length ? Integer.MAX_VALUE : sorted[right].x - mob.x;
                long dx = Math.min(a,b);
                if (dx*dx > d2) break;
                int j = a <= b ? left-- : right++;
                long y = mob.y - sorted[j].y, z = mob.z - sorted[j].z;
                long distance = dx*dx + y*y + z*z;
                if (distance < d2 || (distance == d2 && j < best)) {
                    best = j;
                    d2 = distance;
                }
            }
            index[i] = best;
        }
        return index;
    }


    /** E041. Earliest affordable offer by two cost counts, -1 if none. Both item keys,
     * components and other requirements have already been matched by the caller. */
    static int[] firstAffordable(int[] a, int[] b, int[] hasA, int[] hasB) {
        same(a.length, b.length);
        same(hasA.length, hasB.length);
        int n = a.length;
        int[] sorted = b.clone();
        Arrays.sort(sorted);
        Integer[] items = new Integer[n], customers = new Integer[hasA.length];
        Arrays.setAll(items, i -> i);
        Arrays.setAll(customers, i -> i);
        Arrays.sort(items,Comparator.comparingInt(i -> a[i]));
        Arrays.sort(customers,Comparator.comparingInt(i -> hasA[i]));
        int[] min = new int[Math.addExact(n, 1)], out = new int[customers.length];
        Arrays.fill(min, n);
        int cursor = 0;
        for (int query : customers) {
            while (cursor < n && a[items[cursor]] <= hasA[query]) {
                int offer = items[cursor++];
                int pos = Arrays.binarySearch(sorted, b[offer]) + 1;
                for (int j = pos; j > 0 && j <= n; j += j & -j) min[j] = Math.min(min[j],offer);
            }
            int l = 0, h = n;
            while (l < h) {
                int m = (l+h) >>> 1;
                if (sorted[m] <= hasB[query]) l = m+1;
                else h = m;
            }
            int best = n;
            for (int j = l; j != 0; j &= j-1) best = Math.min(best,min[j]);
            out[query] = best == n ? -1 : best;
        }
        return out;
    }

    /** E042. Maximize interchangeable units under a fixed currency budget. Each price
     * is constant over the supplied stock. Returns the plan in original offer order. */
    static int[] stockPlan(int[] prices, int[] available, long budget) {
        same(prices.length, available.length);
        require(budget >= 0);
        Integer[] indices = new Integer[prices.length];
        Arrays.setAll(indices, i -> i);
        Arrays.sort(indices,Comparator.comparingInt(i -> prices[i]));
        int[] plan = new int[prices.length];
        for (int i : indices) {
            require(prices[i] > 0 && available[i] >= 0);
            int take = (int)Math.min(available[i], budget/prices[i]);
            plan[i] = take;
            budget -= (long)take * prices[i];
        }
        return plan;
    }

    /** E043. Constant daily decay, no transfers during the forecast.
     * Entries below the retention floor disappear on the first applicable day. */
    static int[] gossipAfterDays(int[] levels, int[] loss, int floor, long days) {
        same(levels.length, loss.length);
        require(days >= 0 && floor >= 0);
        int[] out = levels.clone();
        for (int i = 0; i < levels.length; i++) {
            require(levels[i] >= 0 && loss[i] >= 0);
            if (days == 0) continue;
            if (levels[i] < floor || (loss[i] > 0 && days > (levels[i]-floor)/loss[i])) out[i] = 0;
            else out[i] -= (int)(days*loss[i]);
        }
        return out;
    }

    public record Rumor(long key, int level) {}
    private static void gossipOrder(Rumor[] rows) {
        for (int i = 0; i < rows.length; i++)
            require(rows[i].level > 0 && (i == 0 || rows[i].key > rows[i-1].key));
    }

    /** E044. Merge sorted unique (subject,topic) keys by maximum after a fixed transfer
     * cost. The incoming sample is already selected. Prior rumors may be below floor. */
    static Rumor[] mergeRumors(Rumor[] existing, Rumor[] incoming, int cost, int floor) {
        gossipOrder(existing);
        gossipOrder(incoming);
        require(cost >= 0 && floor >= 1);
        Rumor[] out = new Rumor[Math.addExact(existing.length, incoming.length)];
        int i = 0, count = 0;
        for (Rumor r : incoming) {
            while (i < existing.length && existing[i].key < r.key) out[count++] = existing[i++];
            int level = r.level - cost;
            if (level < floor) continue;
            if (i < existing.length && existing[i].key == r.key) level = Math.max(level,existing[i++].level);
            out[count++] = new Rumor(r.key,level);
        }
        while (i < existing.length) out[count++] = existing[i++];
        return Arrays.copyOf(out,count);
    }

    /** E045. Maximum assignment of villagers to distinct free beds, via augmenting paths.
     * Adjacency contains only already reachable, claimable beds. Never writes POI tickets. */
    static int[] assignBeds(int beds, int[][] choices) {
        require(beds >= 0);
        int[] owners = new int[beds], visited = new int[beds], from = new int[beds];
        int[] queue = new int[choices.length], plan = new int[choices.length];
        Arrays.fill(owners,-1);
        Arrays.fill(plan,-1);
        for (int i = 0; i < choices.length; i++) {
            queue[0] = i;
            int tail = 1;
            search: for (int head = 0; head < tail; head++) {
                int v = queue[head];
                for (int b : choices[v]) {
                    if (visited[id(b,beds)] == i+1) continue;
                    visited[b] = i+1;
                    from[b] = v;
                    if (owners[b] >= 0) { queue[tail++] = owners[b]; continue; }
                    while (b != -1) {
                        int nextOwner = from[b], oldBed = plan[nextOwner];
                        plan[nextOwner] = b;
                        owners[b] = nextOwner;
                        b = oldBed;
                    }
                    break search;
                }
            }
        }
        return plan;
    }

    /** E046. Choose the first candidate minimizing the worst Manhattan distance to
     * residents in three dimensions. Does not model terrain, occupancy or travel cost. */
    static int meetingSite(Point[] residents, Point[] choices) {
        int[] extreme = new int[8];
        Arrays.fill(extreme, Integer.MIN_VALUE);
        for (Point p : residents) for (int i = 0; i < 8; i++)
            extreme[i] = Math.max(extreme[i],projection(p,i));
        int best = -1, radius = Integer.MAX_VALUE;
        for (int j = 0; j < choices.length; j++) {
            int d = 0;
            if (residents.length != 0) for (int i = 0; i < 8; i++) d = Math.max(d,extreme[i]-projection(choices[j],i));
            if (d < radius) { radius = d; best = j; }
        }
        return best;
    }
    private static int projection(Point p, int mask) {
        return ((mask&1)==0 ? p.x : -p.x) + ((mask&2)==0 ? p.y : -p.y) + ((mask&4)==0 ? p.z : -p.z);
    }

    /** E047. Running totals after ordered absolute health updates on a fixed raid roster.
     * Caller supplies exact integer health units and zero for inactive members. */
    static long[] raidHealth(int[] initial, int[] member, int[] health) {
        same(member.length, health.length);
        int[] current = initial.clone();
        long total = 0;
        for (int h : initial) { require(h >= 0); total += h; }
        long[] totals = new long[member.length];
        for (int i = 0; i < member.length; i++) {
            require(health[i] >= 0);
            int j = id(member[i],current.length);
            total += health[i] - current[j];
            current[j] = health[i];
            totals[i] = total;
        }
        return totals;
    }

    /** E048. Minimum possible peak strength when dividing an ordered encounter
     * plan into at most 'waves' contiguous, nonempty groups. No game spawns. */
    static long wavePeak(int[] strength, int waves) {
        require(waves > 0);
        long lo = 0, hi = 0;
        for (int s : strength) {
            require(s >= 0);
            lo = Math.max(lo,s);
            hi += s;
        }
        while (lo < hi) {
            long mid = (lo+hi) >>> 1, used = 0;
            int count = 1;
            for (int value : strength) {
                if (used + value > mid) { count++; used = 0; }
                used += value;
            }
            if (count > waves) lo = mid+1;
            else hi = mid;
        }
        return lo;
    }

    /** E049. Uniform reservoir sample over qualifying records, not unique site IDs.
     * Use a dedicated caller RNG, one nextInt(bound) per match. -1 when empty. */
    static int sampleSite(int[] candidates, IntPredicate usable, IntUnaryOperator nextInt) {
        int count = 0, choice = -1;
        for (int site : candidates) {
            require(site >= 0);
            if (usable.test(site) && id(nextInt.applyAsInt(++count), count) == 0) choice = site;
        }
        return choice;
    }

    /** E050. Bit t marks whether food value t is exactly obtainable with given stock.
     * Supports totals 0..63. These are planning options, never consumes actual food. */
    static long foodTotals(int[] value, int[] stock) {
        same(value.length, stock.length);
        long possible = 1;
        for (int i = 0; i < value.length; i++) {
            require(value[i] > 0 && stock[i] >= 0);
            int remaining = Math.min(stock[i],63/value[i]);
            for (int batch = 1; remaining > 0; batch <<= 1) {
                int n = Math.min(batch, remaining);
                possible |= possible << (n*value[i]);
                remaining -= n;
            }
        }
        return possible;
    }

}

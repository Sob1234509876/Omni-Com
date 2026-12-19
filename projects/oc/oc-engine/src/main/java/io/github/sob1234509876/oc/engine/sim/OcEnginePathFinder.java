package io.github.sob1234509876.oc.engine.sim;

import lombok.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// A* search over a passability view, with diagonal movement, string pulling and a fixed expansion
// budget. Everything a node needs lives in flat records and one hash map, the open set is a hand
// written binary heap over node indices, and the heap is allowed to contain stale entries for a
// tile that was improved later. A stale entry is detected on pop by comparing its recorded cost
// with the current best, so no entry ever has to be located and moved inside the heap; the heap
// table itself grows on demand (bounded like the node table) because a silently dropped push can
// lose the only route to the goal and turn a reachable goal into a false "unreachable".
//
// Diagonal steps follow the same rule the sub-stepped steering applies: a diagonal step is legal
// when its target tile is passable. The walk never stands on the two orthogonal neighbours, so
// the diagonal gap between two obstacles stays walkable — the search must not be stricter than
// the walker it plans for, or walkable ground surfaces as a false "unreachable".
//
// Determinism does not come from the container. Nodes are compared by cost, then by the remaining
// heuristic, then by row and column, so two tiles with the same cost are always expanded in the
// same order regardless of the hash layout of the map or of previous searches. Equal start, goal
// and passability therefore always produce the same path, which is what makes replays
// reproducible.
public final class OcEnginePathFinder {

    // Sideways steps of a diagonal move, i.e. the cost multiplier of that step.
    private static final double SQRT_TWO = Math.sqrt(2.0);

    // Marker for a node without a predecessor.
    private static final int NO_PARENT = -1;

    // Hard ceiling on the node table of one search. Even an exhaustive search must not be able to
    // allocate without bound, so a search that keeps growing the frontier gives up like a
    // budgeted one.
    private static final int MAX_NODES = 1 << 20;

    // The production expansion budget. The former 4096 gave up on long detours over open ground
    // (a walk around a lake sweeps a few thousand equal-cost tiles before it reaches the goal —
    // admissible A* must expand every node closer than the optimal cost, and that set alone grew
    // past the budget), which surfaced as the reported "visually reachable, Unreachable" defect.
    // 65536 keeps a worst case plan bounded (at most eight new nodes per expansion, so about half
    // a million table entries) while covering detours an order of magnitude longer.
    public static final int DEFAULT_EXPANSION_BUDGET = 1 << 16;

    // The passability view this finder searches.
    @NonNull
    private final OcEnginePassability map;

    // Fixed heuristic weight; 1 keeps the octile heuristic admissible.
    private final double heuristicWeight;

    // Expansion budget of one search; the search gives up like a budgeted one beyond it.
    private final int maxExpansions;

    // The passability question the search and the movement system both ask: is the tile walkable
    // and how expensive is stepping onto it.
    public interface OcEnginePassability {

        // Whether the tile can be entered at all (water and rock answer false).
        boolean passable(int x, int y);

        // Cost of one step onto the tile; flat ground answers 1.
        double cost(int x, int y);
    }

    public OcEnginePathFinder(@NonNull OcEnginePassability map) {
        this(map, 1.0d, DEFAULT_EXPANSION_BUDGET);
    }

    // Hand-written: validates the budgets before storing them (@RequiredArgsConstructor cannot).
    public OcEnginePathFinder(@NonNull OcEnginePassability map, double heuristicWeight, int maxExpansions) {
        if (heuristicWeight <= 0d) {
            throw new IllegalArgumentException("heuristic weight must be positive, was " + heuristicWeight);
        }
        if (maxExpansions <= 0) {
            throw new IllegalArgumentException("expansion budget must be positive, was " + maxExpansions);
        }
        this.map = map;
        this.heuristicWeight = heuristicWeight;
        this.maxExpansions = maxExpansions;
    }

    // Finds the cheapest route from the start tile to the goal tile and returns the smoothed
    // corner waypoints as long[] {x, y} pairs in walk order (start excluded, goal included).
    // Empty when the start is impassable, the goal is walled in, or the budget ran out.
    @NonNull
    public Optional<List<long[]>> findPath(int startX, int startY, int goalX, int goalY) {
        if (!map.passable(startX, startY)) {
            return Optional.empty();
        }
        if (startX == goalX && startY == goalY) {
            return Optional.of(new ArrayList<>());
        }
        Search search = new Search(goalX, goalY);
        search.addStart(startX, startY);
        if (search.expandToGoal(goalX, goalY, maxExpansions) != OcEngineReachability.REACHABLE) {
            return Optional.empty();
        }
        List<long[]> tiles = search.reconstruct();
        return Optional.of(smooth(tiles));
    }

    // Command-time reachability verdict for a move order's goal tile. REACHABLE when a route
    // exists within the budget. SEALED_WITHIN_BUDGET when the search emptied its frontier
    // before the budget ran out — the whole connected region reachable from the start was
    // explored and the goal is not part of it, which is provable unreachability at any
    // distance, not a window judgement. INCONCLUSIVE when the budget ran out with the frontier
    // still open: the region continues beyond the window and no claim about the goal is made
    // (the caller must accept and let the movement system's progress windows decide — a false
    // "unreachable" on a long legitimate detour is the worse failure). An impassable start tile
    // is INCONCLUSIVE too: the walker's escape hatch lets any step off such a tile, so the A*
    // simply cannot plan from there.
    @NonNull
    public OcEngineReachability probeReachability(int startX, int startY, int goalX, int goalY,
            int maxExpansions) {
        if (maxExpansions <= 0) {
            throw new IllegalArgumentException("expansion budget must be positive, was " + maxExpansions);
        }
        if (startX == goalX && startY == goalY) {
            return OcEngineReachability.REACHABLE;
        }
        if (!map.passable(startX, startY)) {
            return OcEngineReachability.INCONCLUSIVE;
        }
        Search search = new Search(goalX, goalY);
        search.addStart(startX, startY);
        return search.expandToGoal(goalX, goalY, maxExpansions);
    }

    // The outcome of a budgeted reachability probe.
    public enum OcEngineReachability {
        REACHABLE, SEALED_WITHIN_BUDGET, INCONCLUSIVE
    }

    // Whether a unit could walk in a straight line between the two tiles: a supercover digital
    // differential analyser that tests every tile the segment passes through, not only those
    // whose centre it hits, so a smoothed path cannot clip the corner of a lake.
    public boolean hasLineOfSight(int fromX, int fromY, int toX, int toY) {
        if (fromX == toX && fromY == toY) {
            return map.passable(fromX, fromY);
        }
        double startX = fromX + 0.5d;
        double startY = fromY + 0.5d;
        double deltaX = (toX + 0.5d) - startX;
        double deltaY = (toY + 0.5d) - startY;

        int stepX = Integer.signum(Integer.compare(toX, fromX));
        int stepY = Integer.signum(Integer.compare(toY, fromY));

        double nextX = fromX + (stepX > 0 ? 1d : 0d);
        double nextY = fromY + (stepY > 0 ? 1d : 0d);
        double maxX = stepX == 0 ? Double.POSITIVE_INFINITY : (nextX - startX) / deltaX;
        double maxY = stepY == 0 ? Double.POSITIVE_INFINITY : (nextY - startY) / deltaY;
        double incrementX = stepX == 0 ? Double.POSITIVE_INFINITY : stepX / deltaX;
        double incrementY = stepY == 0 ? Double.POSITIVE_INFINITY : stepY / deltaY;

        int x = fromX;
        int y = fromY;
        if (!map.passable(x, y)) {
            return false;
        }
        for (int guard = 0; guard < 1_000_000; guard++) {
            if (maxX < maxY) {
                if (maxX > 1d) {
                    return true;
                }
                x += stepX;
                maxX += incrementX;
                if (!map.passable(x, y)) {
                    return false;
                }
            } else {
                if (maxY > 1d) {
                    return true;
                }
                y += stepY;
                maxY += incrementY;
                if (!map.passable(x, y)) {
                    return false;
                }
            }
            if (x == toX && y == toY) {
                return true;
            }
        }
        return false;
    }

    // Removes every waypoint that is not needed to keep the path walkable: a tile is dropped when
    // the previous kept tile can already see it. The result contains only the corners of the
    // route.
    @NonNull
    private List<long[]> smooth(@NonNull List<long[]> tiles) {
        List<long[]> kept = new ArrayList<>(tiles.size());
        if (tiles.size() <= 2) {
            return tiles;
        }
        int anchor = 0;
        kept.add(tiles.get(0));
        for (int index = 2; index < tiles.size(); index++) {
            if (!hasLineOfSight((int) tiles.get(anchor)[0], (int) tiles.get(anchor)[1],
                    (int) tiles.get(index)[0], (int) tiles.get(index)[1])) {
                anchor = index - 1;
                kept.add(tiles.get(anchor));
            }
        }
        long[] last = tiles.get(tiles.size() - 1);
        long[] lastKept = kept.get(kept.size() - 1);
        if (lastKept[0] != last[0] || lastKept[1] != last[1]) {
            kept.add(last);
        }
        return kept;
    }

    // Everything one search needs; one instance lives for exactly one findPath call.
    private final class Search {

        private final int goalX;
        private final int goalY;

        private final List<Node> nodes = new ArrayList<>();
        private final Map<Long, Integer> nodeIds = new HashMap<>();

        // The open set table grows on demand (bounded like the node table). A fixed table sized
        // from the expansion budget either over-allocated for small searches or had to drop
        // pushes — a dropped push can hide the only route to the goal behind a full heap and
        // answer "unreachable" for a walkable goal.
        private int[] heap = new int[64];
        private int heapSize;

        Search(int goalX, int goalY) {
            this.goalX = goalX;
            this.goalY = goalY;
        }

        void addStart(int x, int y) {
            create(x, y, 0d, NO_PARENT);
        }

        // Runs the search and reports its outcome within the budget: REACHABLE when the goal
        // tile was reached, SEALED_WITHIN_BUDGET when the frontier emptied (the start's whole
        // connected region was explored and the goal is provably not part of it),
        // INCONCLUSIVE when the budget ran out with the frontier still open.
        @NonNull
        OcEngineReachability expandToGoal(int endX, int endY, int maxExpansions) {
            int expansions = 0;
            while (heapSize > 0) {
                Node current = nodes.get(pop());
                // A node is skipped when it was already settled or when a cheaper route to it
                // was found after this heap entry was written, which is what makes the stale
                // entry harmless.
                if (current.closed || current.g != current.queuedG) {
                    continue;
                }
                current.closed = true;
                if (current.x == endX && current.y == endY) {
                    return OcEngineReachability.REACHABLE;
                }
                if (++expansions > maxExpansions) {
                    return OcEngineReachability.INCONCLUSIVE;
                }
                expand(current);
            }
            return OcEngineReachability.SEALED_WITHIN_BUDGET;
        }

        private void expand(@NonNull Node current) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dy == 0) {
                        continue;
                    }
                    // Diagonal steps have no extra corner guard on purpose: the walker's centre
                    // rule only ever tests the tile it stands on, so the diagonal gap between
                    // two obstacles is walkable terrain and the search plans it like one.
                    consider(current, current.x + dx, current.y + dy);
                }
            }
        }

        private void consider(@NonNull Node current, int x, int y) {
            if (!map.passable(x, y)) {
                return;
            }
            double step = map.cost(x, y);
            if (step <= 0d) {
                step = 0.0001d;
            }
            boolean diagonal = x != current.x && y != current.y;
            double tentative = current.g + (diagonal ? step * SQRT_TWO : step);

            Integer existing = nodeIds.get(key(x, y));
            if (existing == null) {
                if (nodes.size() >= MAX_NODES) {
                    return;
                }
                create(x, y, tentative, current.id);
                return;
            }
            Node node = nodes.get(existing);
            if (node.closed || tentative >= node.g) {
                return;
            }
            node.g = tentative;
            node.f = tentative + heuristic(x, y);
            node.parent = current.id;
            // The entry pushed here carries the new cost, so the staleness check in
            // expandToGoal must compare against it.
            node.queuedG = tentative;
            push(node.id);
        }

        private Node create(int x, int y, double g, int parent) {
            double h = heuristic(x, y);
            Node node = new Node(nodes.size(), x, y, g, g + h, parent);
            nodes.add(node);
            nodeIds.put(key(x, y), node.id);
            push(node.id);
            return node;
        }

        // Rebuilds the tile route by following the parent links of the reached goal.
        @NonNull
        List<long[]> reconstruct() {
            List<long[]> tiles = new ArrayList<>();
            Integer goalId = nodeIds.get(key(goalX, goalY));
            if (goalId == null) {
                return tiles;
            }
            int id = goalId;
            while (id != NO_PARENT) {
                Node node = nodes.get(id);
                tiles.add(new long[]{node.x, node.y});
                id = node.parent;
            }
            Collections.reverse(tiles);
            return tiles;
        }

        // Octile distance, the length of an eight directional walk over flat ground, scaled by
        // the weight. It never overestimates the real cost of flat ground, which keeps the
        // search on the shortest route.
        private double heuristic(int x, int y) {
            int dx = Math.abs(x - goalX);
            int dy = Math.abs(y - goalY);
            int diagonal = Math.min(dx, dy);
            int straight = Math.max(dx, dy) - diagonal;
            return (diagonal * SQRT_TWO + straight) * heuristicWeight;
        }

        // Standard binary min heap keyed by f; f ties prefer the deeper node (smaller remaining
        // heuristic), which keeps an open ground search near linear instead of sweeping the whole
        // equal cost band; row and column break whatever is left for determinism.
        private void push(int id) {
            if (heapSize == heap.length) {
                grow();
            }
            if (heapSize == heap.length) {
                // Only the node table ceiling can leave the table full after growth; the drop is
                // the same allocation guard as consider()'s node ceiling, and production budgets
                // stay orders of magnitude below it.
                return;
            }
            heap[heapSize++] = id;
            siftUp(heapSize - 1);
        }

        // Doubles the open set table, up to the node table ceiling.
        private void grow() {
            if (heap.length < MAX_NODES) {
                heap = Arrays.copyOf(heap, Math.min(heap.length * 2, MAX_NODES));
            }
        }

        private int pop() {
            int top = heap[0];
            heapSize--;
            if (heapSize > 0) {
                heap[0] = heap[heapSize];
                siftDown(0);
            }
            return top;
        }

        private boolean before(int leftId, int rightId) {
            Node left = nodes.get(leftId);
            Node right = nodes.get(rightId);
            if (left.f != right.f) {
                return left.f < right.f;
            }
            double leftH = left.f - left.g;
            double rightH = right.f - right.g;
            if (leftH != rightH) {
                return leftH < rightH;
            }
            if (left.y != right.y) {
                return left.y < right.y;
            }
            return left.x < right.x;
        }

        private void siftUp(int index) {
            int i = index;
            while (i > 0) {
                int parent = (i - 1) / 2;
                if (!before(heap[i], heap[parent])) {
                    break;
                }
                swap(i, parent);
                i = parent;
            }
        }

        private void siftDown(int index) {
            int i = index;
            while (true) {
                int left = 2 * i + 1;
                int right = 2 * i + 2;
                int smallest = i;
                if (left < heapSize && before(heap[left], heap[smallest])) {
                    smallest = left;
                }
                if (right < heapSize && before(heap[right], heap[smallest])) {
                    smallest = right;
                }
                if (smallest == i) {
                    break;
                }
                swap(i, smallest);
                i = smallest;
            }
        }

        private void swap(int left, int right) {
            int tmp = heap[left];
            heap[left] = heap[right];
            heap[right] = tmp;
        }
    }

    // One open set record; mutable because the search improves routes while it runs.
    private static final class Node {

        private final int id;
        private final int x;
        private final int y;
        private double g;
        private double f;
        private double queuedG;
        private int parent;
        private boolean closed;

        private Node(int id, int x, int y, double g, double f, int parent) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.g = g;
            this.f = f;
            this.queuedG = g;
            this.parent = parent;
        }
    }

    private static long key(int x, int y) {
        return ((long) x << 32) | (y & 0xFFFFFFFFL);
    }
}

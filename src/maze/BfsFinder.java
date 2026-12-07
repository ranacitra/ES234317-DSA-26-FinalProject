package maze;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

public final class BfsFinder implements PathFinder {
    @Override
    public List<Cell> path(Maze maze, Cell from, Cell to) {
        if (!maze.open(from) || !maze.open(to)) return List.of();
        if (from.equals(to)) return List.of(from);       // zero-move route

        // All search state is local to this call.
        Queue<Cell> frontier = new ArrayDeque<>();        // FIFO queue
        Map<Cell, Cell> parent = new HashMap<>();         // also the "discovered" set
        frontier.add(from);
        parent.put(from, from);                           // start marks itself: never rediscovered

        while (!frontier.isEmpty()) {
            Cell current = frontier.remove();
            if (current.equals(to)) return reconstruct(parent, from, to);
            for (Cell next : maze.neighbours(current)) {
                // Mark on discovery (not on removal) and never overwrite a parent,
                // so every cell is queued once and keeps its shortest-layer parent.
                if (!parent.containsKey(next)) {
                    parent.put(next, current);
                    frontier.add(next);
                }
            }
        }
        return List.of();                                 // queue exhausted: unreachable
    }

    /** Follow parent links from the target back to the start, then reverse. */
    private static List<Cell> reconstruct(Map<Cell, Cell> parent, Cell from, Cell to) {
        List<Cell> route = new ArrayList<>();
        for (Cell p = to; !p.equals(from); p = parent.get(p)) route.add(p);
        route.add(from);
        Collections.reverse(route);
        return route;
    }
}

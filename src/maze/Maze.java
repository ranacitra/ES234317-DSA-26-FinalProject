package maze;

import java.util.ArrayList;
import java.util.List;

public final class Maze {
    /**
     * TODO A decision: the fixed direction order is clockwise from north: Up, Right, Down, Left.
     * Each entry is an offset (dr, dc) stored as a Cell. BFS discovers neighbours in this order,
     * so when two routes are equally short the hint prefers the earlier direction in this list.
     */
    public static final List<Cell> CLOCKWISE = List.of(
            new Cell(-1, 0),   // up
            new Cell(0, 1),    // right
            new Cell(1, 0),    // down
            new Cell(0, -1));  // left

    /** Alternative order used only to demonstrate the tie-break (spec step 10). */
    public static final List<Cell> DOWN_FIRST = List.of(
            new Cell(1, 0),    // down
            new Cell(0, 1),    // right
            new Cell(-1, 0),   // up
            new Cell(0, -1));  // left

    private final List<String> rows;
    private final Cell start;
    private final Cell exit;

    public Maze(String... lines) {
        rows = List.of(lines);
        if (rows.isEmpty() || rows.get(0).isEmpty()) {
            throw new IllegalArgumentException("Supply a non-empty map.");
        }
        Cell s = null;
        Cell e = null;
        for (int r = 0; r < height(); r++) {
            String line = rows.get(r);
            if (line.length() != width() || !line.matches("[.#SE]+")) {
                throw new IllegalArgumentException("Check row widths and map symbols.");
            }
            for (int c = 0; c < width(); c++) {
                char symbol = line.charAt(c);
                if (symbol == 'S') {
                    if (s != null) throw new IllegalArgumentException("Multiple starts.");
                    s = new Cell(r, c);
                }
                if (symbol == 'E') {
                    if (e != null) throw new IllegalArgumentException("Multiple exits.");
                    e = new Cell(r, c);
                }
            }
        }
        if (s == null || e == null) throw new IllegalArgumentException("Require S and E.");
        start = s;
        exit = e;
    }

    public int height() { return rows.size(); }
    public int width() { return rows.get(0).length(); }
    public Cell start() { return start; }
    public Cell exit() { return exit; }

    public boolean open(Cell p) {
        return p.row() >= 0 && p.row() < height() && p.col() >= 0 && p.col() < width()
                && rows.get(p.row()).charAt(p.col()) != '#';
    }

    /** Legal destinations one move from an open cell, in the fixed order Up, Right, Down, Left. */
    public List<Cell> neighbours(Cell p) {
        return neighbours(p, CLOCKWISE);
    }

    /**
     * Legal destinations one orthogonal move from p, in the given direction order.
     * A blocked or out-of-bounds origin has no neighbours. Each candidate is kept only if open().
     */
    public List<Cell> neighbours(Cell p, List<Cell> order) {
        if (!open(p)) return List.of();
        List<Cell> result = new ArrayList<>(4);
        for (Cell d : order) {
            Cell next = p.offset(d.row(), d.col());
            if (open(next)) result.add(next);
        }
        return result;
    }
}

package maze;

import java.util.List;

public final class GameState {
    private final Maze maze;
    private final PathFinder finder;
    private Cell player;
    private int moves;

    public GameState(Maze maze, PathFinder finder) {
        this.maze = maze;
        this.finder = finder;
        reset();
    }

    public Maze maze() { return maze; }
    public Cell player() { return player; }
    public int moves() { return moves; }
    public boolean won() { return player.equals(maze.exit()); }

    public void reset() {
        player = maze.start();
        moves = 0;
    }

    /**
     * TODO B: apply one legal orthogonal step while play is active and count it once.
     * Walls, boundaries, diagonals and any move after victory leave the state unchanged.
     * Return true only when the move is applied.
     */
    public boolean move(int dr, int dc) {
        if (won()) return false;                                   // play is over
        Cell target = player.offset(dr, dc);
        if (!maze.neighbours(player).contains(target)) return false; // wall, boundary or diagonal
        player = target;
        moves++;
        return true;
    }

    /** Shortest route from the current position to the exit. Never changes position or count. */
    public List<Cell> route() { return finder.path(maze, player, maze.exit()); }
}

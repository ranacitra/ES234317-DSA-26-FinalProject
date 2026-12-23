package maze;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Swing front end in a "field notebook" style: graph paper, hatched ink walls, a pencil trail,
 * red-pen hints and a rubber-stamp victory. The panel only reads GameState and draws it.
 */
public final class MazeApp extends JPanel {
    static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");

    // ---- palette: paper, ink, pencil, red pen, highlighter ------------------------------
    static final Color PAPER = new Color(0xf3ead3);
    static final Color PAPER_LIGHT = new Color(0xfbf6ea);
    static final Color GRID = new Color(0x8fb0cf);
    static final Color MARGIN = new Color(0xd9786b);
    static final Color INK = new Color(0x1f2a44);
    static final Color PENCIL = new Color(0x6f6a5f);
    static final Color RED_PEN = new Color(0xc8352e);
    static final Color HIGHLIGHTER = new Color(0xf7dc4a);
    static final Color TAPE = new Color(0xe6d7ae);
    static final Color NOTE = new Color(0xfff0a6);
    private static final Color[] SCRAPS = {
        HIGHLIGHTER, RED_PEN, new Color(0x2546a8), new Color(0x3d8b5a), new Color(0xe5677f), PAPER_LIGHT
    };
    static final Font TYPE = new Font(Font.MONOSPACED, Font.BOLD, 12);
    static final Font HAND = new Font(Font.SERIF, Font.ITALIC, 16);

    // ---- state ---------------------------------------------------------------------------
    private GameState game;
    private int level;
    private Cell hint;
    private int shortest = -1;
    private final List<Cell> history = new ArrayList<>();   // every square visited, in order
    private long startedAt;     // nanoTime of first move, 0 = not started
    private long finishedAt;    // nanoTime of victory, 0 = still playing
    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();

    /** Shape and colour of the player token. */
    private final Avatar avatar = new Avatar();
    /** Optional photos from assets/player*.png (run from the project root). */
    private final List<BufferedImage> photos = loadPhotos();
    private int photo = -1;                                   // -1 = draw the avatar shape
    private BufferedImage photoCache;
    private int photoCacheSize;
    private int photoCacheIndex = -2;

    private final Board board = new Board();
    private final Stat levelStat = new Stat("LEVEL");
    private final Stat movesStat = new Stat("MOVES");
    private final Stat timeStat = new Stat("TIME");
    private final Stat bestStat = new Stat("SHORTEST");
    private final PlayerCard playerCard = new PlayerCard();
    private final JLabel message = new JLabel(" ", SwingConstants.CENTER);
    private final JButton soundButton;

    public MazeApp(GameState game) {
        super(new BorderLayout(0, 12));
        setBorder(new EmptyBorder(14, 58, 16, 24));           // left room for the binder margin

        JLabel title = new JLabel("Maze Escape");
        title.setFont(new Font(Font.SERIF, Font.BOLD | Font.ITALIC, 30));
        title.setForeground(INK);
        JLabel subtitle = new JLabel("field notebook  /  ES234317  /  breadth-first edition");
        subtitle.setFont(TYPE.deriveFont(Font.PLAIN, 11f));
        subtitle.setForeground(PENCIL);
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(title, BorderLayout.CENTER);
        heading.add(subtitle, BorderLayout.SOUTH);

        JPanel hud = new JPanel(new GridLayout(1, 5, 12, 0));
        hud.setOpaque(false);
        hud.add(levelStat);
        hud.add(movesStat);
        hud.add(timeStat);
        hud.add(bestStat);
        hud.add(playerCard);

        JPanel north = new JPanel(new BorderLayout(0, 10));
        north.setOpaque(false);
        north.add(heading, BorderLayout.NORTH);
        north.add(hud, BorderLayout.CENTER);

        message.setForeground(INK);
        message.setFont(HAND);

        Color plain = PAPER_LIGHT;
        JPanel dpad = row();
        dpad.add(new TagButton(direction("\u2191", "UP", "W", -1, 0), plain));
        dpad.add(new TagButton(direction("\u2193", "DOWN", "S", 1, 0), plain));
        dpad.add(new TagButton(direction("\u2190", "LEFT", "A", 0, -1), plain));
        dpad.add(new TagButton(direction("\u2192", "RIGHT", "D", 0, 1), plain));

        JPanel actions = row();
        actions.add(new TagButton(action("Hint [H]", "H", this::showHint), new Color(0xffd66b)));
        actions.add(new TagButton(action("Restart [R]", "R", this::restart), new Color(0xf4a79d)));
        actions.add(new TagButton(action("Next map [N]", "N", this::nextLevel), new Color(0xa8d5b5)));
        actions.add(new TagButton(action("Shape [P]", "P", this::nextShape), new Color(0xc9b6e8)));
        actions.add(new TagButton(action("Colour [C]", "C", this::nextColour), new Color(0xf7c3cf)));
        soundButton = new TagButton(action("Sound on [M]", "M", this::toggleSound), new Color(0xe3dccb));
        actions.add(soundButton);

        JPanel note = new StickyNote();
        note.add(message, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout(0, 10));
        south.setOpaque(false);
        JPanel buttons = new JPanel(new GridLayout(2, 1, 0, 8));
        buttons.setOpaque(false);
        buttons.add(dpad);
        buttons.add(actions);
        south.add(buttons, BorderLayout.NORTH);
        south.add(note, BorderLayout.SOUTH);

        add(north, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        loadLevel(game, "Walk your token to the red star. Arrow keys or WASD.");
        new Timer(16, e -> tick()).start();
    }

    private static JPanel row() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        p.setOpaque(false);
        return p;
    }

    // ---- controls ------------------------------------------------------------------------

    private Action direction(String label, String key, String altKey, int dr, int dc) {
        Action a = new AbstractAction(label) {
            public void actionPerformed(ActionEvent e) { step(dr, dc); }
        };
        bind(key, a);
        bind(altKey, a);
        return a;
    }

    private Action action(String label, String key, Runnable run) {
        Action a = new AbstractAction(label) {
            public void actionPerformed(ActionEvent e) { run.run(); }
        };
        bind(key, a);
        return a;
    }

    /** Key and button share one Action, so both inputs always behave identically. */
    private void bind(String key, Action a) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, a);
    }

    private void step(int dr, int dc) {
        if (game.won()) {
            say("Exit reached. Press R to replay or N for the next map.");
            return;
        }
        boolean moved = game.move(dr, dc);
        board.facing(dc, dr);
        if (!moved) {
            board.bump(dr, dc);
            Sound.bump();
            say("Blocked. Try another direction.");
            return;
        }
        hint = null;                                       // a successful move clears the marker
        history.add(game.player());
        if (startedAt == 0) startedAt = System.nanoTime();
        if (game.won()) {
            victory();
        } else {
            Sound.move();
            say("Keep exploring.");
        }
        updateStats();
    }

    private void showHint() {
        if (game.won()) { say("Already at the exit."); return; }
        try {
            List<Cell> route = game.route();
            hint = route.size() > 1 ? route.get(1) : null;
            if (hint == null) {
                Sound.bump();
                say("No route to the exit: it is walled off.");
            } else {
                Sound.hint();
                board.hintShown();
                say("Hint: go " + name(game.player(), hint) + " to (" + hint.row() + "," + hint.col() + "), "
                        + (route.size() - 1) + " moves to the exit.");
            }
        } catch (UnsupportedOperationException unfinished) {
            say(unfinished.getMessage());
        }
    }

    private void restart() {
        game.reset();
        hint = null;
        resetRun();
        board.snap();
        Sound.restart();
        say("Restarted. Fresh page.");
        updateStats();
    }

    private void nextLevel() {
        level++;
        Sound.level();
        loadLevel(new GameState(levelMaze(level), new BfsFinder()), "Map " + (level + 1) + ". Find the exit.");
    }

    /** P: cycle through the shapes, then any photos in assets/, then back to the first shape. */
    private void nextShape() {
        if (photo >= 0) {
            photo++;
            if (photo >= photos.size()) photo = -1;
        } else if (!avatar.nextForm() && !photos.isEmpty()) {
            photo = 0;
        }
        Sound.hint();
        say(photo >= 0 ? "Player: photo " + (photo + 1) + " of " + photos.size() + "." : "Player: " + avatar.describe() + ".");
        playerCard.repaint();
    }

    /** C: cycle the ink colour (also used for the photo frame). */
    private void nextColour() {
        avatar.nextColour();
        Sound.hint();
        say("Player colour: " + avatar.colourName() + ".");
        playerCard.repaint();
    }

    private void toggleSound() {
        boolean muted = Sound.toggleMute();
        soundButton.setText(muted ? "Sound off [M]" : "Sound on [M]");
        if (!muted) Sound.hint();
    }

    private void victory() {
        finishedAt = System.nanoTime();
        Sound.win();
        board.celebrate();
        say("Exit reached in " + game.moves() + " moves"
                + (shortest > 0 ? " (shortest " + shortest + ")" : "") + ". " + stars() + " of 3 stars.");
    }

    /** Victory summary: compare the player's moves with the shortest route from the entrance. */
    private int stars() {
        if (shortest <= 0 || game.moves() <= shortest) return 3;
        return game.moves() <= shortest * 3 / 2 ? 2 : 1;
    }

    private void resetRun() {
        history.clear();
        history.add(game.player());
        particles.clear();
        startedAt = 0;
        finishedAt = 0;
    }

    private void loadLevel(GameState next, String feedback) {
        game = next;
        hint = null;
        resetRun();
        try {
            List<Cell> route = game.route();
            shortest = route.isEmpty() ? -1 : route.size() - 1;
        } catch (UnsupportedOperationException unfinished) {
            shortest = -1;
        }
        board.configure();
        say(feedback);
        updateStats();
        revalidate();
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window != null) window.pack();
    }

    private void say(String text) { message.setText(text); }

    private void updateStats() {
        levelStat.set(String.valueOf(level + 1));
        movesStat.set(String.valueOf(game.moves()));
        bestStat.set(shortest >= 0 ? String.valueOf(shortest) : "-");
        timeStat.set(elapsed());
    }

    private String elapsed() {
        if (startedAt == 0) return "0:00";
        long end = finishedAt != 0 ? finishedAt : System.nanoTime();
        long seconds = (end - startedAt) / 1_000_000_000L;
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private void tick() {
        board.update();
        if (finishedAt == 0) timeStat.set(elapsed());
        board.repaint();
        if (photo < 0 && (avatar.form() == Avatar.Form.GHOST || avatar.form() == Avatar.Form.STAR)) playerCard.repaint();
    }

    private static String name(Cell from, Cell to) {
        int dr = to.row() - from.row();
        int dc = to.col() - from.col();
        return dr < 0 ? "up" : dr > 0 ? "down" : dc < 0 ? "left" : "right";
    }

    // ---- photos (optional) ---------------------------------------------------------------

    private static List<BufferedImage> loadPhotos() {
        List<BufferedImage> found = new ArrayList<>();
        File[] files = new File("assets").listFiles((d, n) -> n.matches("player.*\\.(png|jpg|jpeg)"));
        if (files == null) return found;
        Arrays.sort(files);
        for (File f : files) {
            try {
                BufferedImage img = ImageIO.read(f);
                if (img != null) found.add(img);
            } catch (java.io.IOException skip) {
                // unreadable file: ignore it
            }
        }
        return found;
    }

    /** Photo cropped to a square and scaled in halving steps for smooth edges; cached. */
    private BufferedImage photoImage(int size) {
        if (photoCache != null && photoCacheSize == size && photoCacheIndex == photo) return photoCache;
        BufferedImage src = photos.get(photo);
        int side = Math.min(src.getWidth(), src.getHeight());
        BufferedImage cur = src.getSubimage((src.getWidth() - side) / 2, (src.getHeight() - side) / 2, side, side);
        while (cur.getWidth() / 2 >= size) {
            int w = cur.getWidth() / 2;
            BufferedImage half = new BufferedImage(w, w, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = half.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(cur, 0, 0, w, w, null);
            g.dispose();
            cur = half;
        }
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(cur, 0, 0, size, size, null);
        g.dispose();
        photoCache = out;
        photoCacheSize = size;
        photoCacheIndex = photo;
        return out;
    }

    /** Draw the player (shape or photo) centred at (x, y). Shared by the board and the header card. */
    private void paintPlayer(Graphics2D g, double x, double y, double r, int fx, int fy, double t) {
        if (photo < 0) {
            avatar.paint(g, x, y, r, fx, fy, t);
            return;
        }
        double pr = r * 1.15;
        int size = Math.max(8, (int) Math.round(pr * 2));
        Shape circle = new Ellipse2D.Double(x - pr, y - pr, pr * 2, pr * 2);
        g.setColor(new Color(31, 42, 68, 70));
        g.fill(new Ellipse2D.Double(x - pr + r * 0.14, y - pr + r * 0.18, pr * 2, pr * 2));
        Shape oldClip = g.getClip();
        g.clip(circle);
        g.drawImage(photoImage(size), (int) Math.round(x - pr), (int) Math.round(y - pr), null);
        g.setClip(oldClip);
        g.setColor(avatar.colour());
        g.setStroke(new BasicStroke((float) Math.max(2, r * 0.16)));
        g.draw(circle);
    }

    // ---- levels --------------------------------------------------------------------------

    /** Level 0 is the supplied demo map. Later levels are generated and grow, with a few loops. */
    static Maze levelMaze(int index) {
        if (index == 0) return DEMO;
        int cellsW = Math.min(6 + index, 12);
        int cellsH = Math.min(4 + index, 8);
        return generate(cellsW, cellsH, 7919L * index, 2 + index);
    }

    /** Recursive-backtracker maze on a (2w+1) x (2h+1) grid, then extra openings to create loops. */
    static Maze generate(int cellsW, int cellsH, long seed, int loops) {
        int w = cellsW * 2 + 1;
        int h = cellsH * 2 + 1;
        char[][] grid = new char[h][w];
        for (char[] row : grid) Arrays.fill(row, '#');
        Random rnd = new Random(seed);
        java.util.ArrayDeque<int[]> stack = new java.util.ArrayDeque<>();
        grid[1][1] = '.';
        stack.push(new int[] {1, 1});
        int[][] dirs = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}};
        while (!stack.isEmpty()) {
            int[] at = stack.peek();
            List<int[]> options = new ArrayList<>();
            for (int[] d : dirs) {
                int r = at[0] + d[0];
                int c = at[1] + d[1];
                if (r > 0 && r < h - 1 && c > 0 && c < w - 1 && grid[r][c] == '#') options.add(d);
            }
            if (options.isEmpty()) { stack.pop(); continue; }
            int[] d = options.get(rnd.nextInt(options.size()));
            grid[at[0] + d[0] / 2][at[1] + d[1] / 2] = '.';
            grid[at[0] + d[0]][at[1] + d[1]] = '.';
            stack.push(new int[] {at[0] + d[0], at[1] + d[1]});
        }
        for (int i = 0; i < loops; i++) {              // knock out a wall between two corridors
            int r = 1 + rnd.nextInt(h - 2);
            int c = 1 + rnd.nextInt(w - 2);
            if ((r + c) % 2 == 1) grid[r][c] = '.';
        }
        grid[1][1] = 'S';
        grid[h - 2][w - 2] = 'E';
        String[] lines = new String[h];
        for (int r = 0; r < h; r++) lines[r] = new String(grid[r]);
        return new Maze(lines);
    }

    // ---- painting helpers ----------------------------------------------------------------

    /** Graph paper with a red margin and ring-binder holes. */
    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        hints(g);
        int w = getWidth();
        int h = getHeight();
        g.setColor(PAPER);
        g.fillRect(0, 0, w, h);
        g.setColor(new Color(GRID.getRed(), GRID.getGreen(), GRID.getBlue(), 55));
        g.setStroke(new BasicStroke(1f));
        for (int x = 0; x < w; x += 22) g.drawLine(x, 0, x, h);
        for (int y = 0; y < h; y += 22) g.drawLine(0, y, w, y);
        g.setColor(new Color(MARGIN.getRed(), MARGIN.getGreen(), MARGIN.getBlue(), 170));
        g.setStroke(new BasicStroke(1.6f));
        g.drawLine(44, 0, 44, h);
        g.drawLine(48, 0, 48, h);
        for (int y = 70; y < h - 30; y += 150) {                // binder holes
            g.setColor(new Color(0xd8cdb2));
            g.fill(new Ellipse2D.Double(12, y, 18, 18));
            g.setColor(new Color(0, 0, 0, 40));
            g.fill(new Ellipse2D.Double(14, y + 3, 14, 13));
        }
        // a soft vignette, like an old page
        float radius = (float) Math.max(w, h);
        g.setPaint(new RadialGradientPaint(w / 2f, h / 2f, radius, new float[] {0.45f, 1f},
                new Color[] {new Color(120, 90, 40, 0), new Color(120, 90, 40, 55)}));
        g.fillRect(0, 0, w, h);
        g.dispose();
    }

    static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /** A paper sticker: solid offset shadow, filled body and an ink outline. */
    static void sticker(Graphics2D g, double x, double y, double w, double h, Color fill, double offset, double shift) {
        g.setColor(INK);
        g.fill(new RoundRectangle2D.Double(x + offset, y + offset, w - offset, h - offset, 8, 8));
        RoundRectangle2D body = new RoundRectangle2D.Double(x + shift, y + shift, w - offset, h - offset, 8, 8);
        g.setColor(fill);
        g.fill(body);
        g.setColor(INK);
        g.setStroke(new BasicStroke(2f));
        g.draw(body);
    }

    private static Path2D star(double cx, double cy, double outer, double inner) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            double radius = i % 2 == 0 ? outer : inner;
            double x = cx + Math.cos(angle) * radius;
            double y = cy + Math.sin(angle) * radius;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }

    /** A hand-drawn line: slightly bent, with small overshoots at the ends. Deterministic per rnd. */
    private static void wobble(Graphics2D g, double x1, double y1, double x2, double y2, Random rnd, double amp) {
        double len = Math.hypot(x2 - x1, y2 - y1);
        if (len == 0) return;
        double ux = (x2 - x1) / len;
        double uy = (y2 - y1) / len;
        double nx = -uy;
        double ny = ux;
        double s1 = (rnd.nextDouble() - 0.3) * amp;
        double s2 = (rnd.nextDouble() - 0.3) * amp;
        double ax = x1 - ux * s1 + nx * (rnd.nextDouble() - 0.5) * amp * 0.4;
        double ay = y1 - uy * s1 + ny * (rnd.nextDouble() - 0.5) * amp * 0.4;
        double bx = x2 + ux * s2 + nx * (rnd.nextDouble() - 0.5) * amp * 0.4;
        double by = y2 + uy * s2 + ny * (rnd.nextDouble() - 0.5) * amp * 0.4;
        double bend = (rnd.nextDouble() - 0.5) * amp * 1.2;
        g.draw(new QuadCurve2D.Double(ax, ay, (ax + bx) / 2 + nx * bend, (ay + by) / 2 + ny * bend, bx, by));
    }

    private static void centre(Graphics2D g, String text, double cx, double baseline) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, (float) (cx - fm.stringWidth(text) / 2.0), (float) baseline);
    }

    private static final class Particle {
        double x, y, vx, vy, rotation, spin;
        float life = 1f;
        Color color;
    }

    // ---- the board -----------------------------------------------------------------------

    /** The maze: cached paper layer, eased movement, pencil trail, red-pen hint, stamp on victory. */
    private final class Board extends JPanel {
        private static final double PAD = 36;              // room for axis numbers and tape
        private double ax, ay;                              // animated player position in grid units
        private double nudgeX, nudgeY;                      // brief push toward a wall
        private int faceX = 1, faceY;                       // last direction, for the eyes
        private double cellSize = 40, originX, originY;
        private long wonAt;
        private long hintAt;
        private BufferedImage layer;                        // static paper, grid, walls, labels
        private Maze layerMaze;

        Board() { setOpaque(false); }

        void configure() {
            int cols = game.maze().width();
            int rows = game.maze().height();
            int px = cols <= 9 ? 58 : cols <= 17 ? 40 : 32;
            setPreferredSize(new Dimension((int) (cols * px + 2 * PAD), (int) (rows * px + 2 * PAD)));
            layer = null;
            snap();
        }

        void snap() {
            ax = game.player().col();
            ay = game.player().row();
            nudgeX = nudgeY = 0;
            wonAt = 0;
        }

        void facing(int dx, int dy) { if (dx != 0 || dy != 0) { faceX = dx; faceY = dy; } }

        void bump(int dr, int dc) { nudgeX = dc * 0.22; nudgeY = dr * 0.22; }

        void hintShown() { hintAt = System.nanoTime(); }

        void celebrate() {
            wonAt = System.nanoTime();
            double cx = cx(game.maze().exit().col());
            double cy = cy(game.maze().exit().row());
            for (int i = 0; i < 120; i++) {
                Particle p = new Particle();
                p.x = cx;
                p.y = cy;
                double angle = random.nextDouble() * Math.PI * 2;
                double speed = 2 + random.nextDouble() * 6;
                p.vx = Math.cos(angle) * speed;
                p.vy = Math.sin(angle) * speed - 3;
                p.spin = (random.nextDouble() - 0.5) * 0.4;
                p.color = SCRAPS[random.nextInt(SCRAPS.length)];
                particles.add(p);
            }
        }

        void update() {
            Cell p = game.player();
            ax += (p.col() - ax) * 0.30;
            ay += (p.row() - ay) * 0.30;
            nudgeX *= 0.78;
            nudgeY *= 0.78;
            for (int i = particles.size() - 1; i >= 0; i--) {
                Particle q = particles.get(i);
                q.vy += 0.22;
                q.x += q.vx;
                q.y += q.vy;
                q.rotation += q.spin;
                q.life -= 0.008f;
                if (q.life <= 0 || q.y > getHeight() + 20) particles.remove(i);
            }
        }

        private void measure() {
            Maze maze = game.maze();
            int cols = maze.width();
            int rows = maze.height();
            cellSize = Math.max(8, Math.floor(Math.min((getWidth() - 2 * PAD) / cols, (getHeight() - 2 * PAD) / rows)));
            originX = Math.round((getWidth() - cellSize * cols) / 2.0);
            originY = Math.round((getHeight() - cellSize * rows) / 2.0);
        }

        private double cx(int col) { return originX + (col + 0.5) * cellSize; }

        private double cy(int row) { return originY + (row + 0.5) * cellSize; }

        @Override
        protected void paintComponent(Graphics g0) {
            if (getWidth() <= 0 || getHeight() <= 0) return;
            measure();
            if (layer == null || layer.getWidth() != getWidth() || layer.getHeight() != getHeight()
                    || layerMaze != game.maze()) {
                layer = paintLayer();
                layerMaze = game.maze();
            }
            Graphics2D g = (Graphics2D) g0.create();
            hints(g);
            g.drawImage(layer, 0, 0, null);
            double t = System.nanoTime() / 1e9;
            Maze maze = game.maze();

            // pencil trail through every square visited, ending at the animated token
            if (history.size() > 1 || Math.abs(ax - game.player().col()) > 0.01 || Math.abs(ay - game.player().row()) > 0.01) {
                Path2D trail = new Path2D.Double();
                Cell first = history.get(0);
                trail.moveTo(cx(first.col()), cy(first.row()));
                for (int i = 1; i < history.size() - 1; i++) trail.lineTo(cx(history.get(i).col()), cy(history.get(i).row()));
                trail.lineTo(originX + (ax + 0.5) * cellSize, originY + (ay + 0.5) * cellSize);
                g.setColor(new Color(PENCIL.getRed(), PENCIL.getGreen(), PENCIL.getBlue(), 150));
                g.setStroke(new BasicStroke((float) Math.max(1.5, cellSize * 0.07), BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND, 1f, new float[] {(float) (cellSize * 0.16), (float) (cellSize * 0.12)}, 0f));
                g.draw(trail);
            }

            // exit: red star on the highlighter blob, gently rocking
            Cell ex = maze.exit();
            Graphics2D s = (Graphics2D) g.create();
            s.translate(cx(ex.col()), cy(ex.row()));
            s.rotate(Math.sin(t * 2) * 0.15);
            Path2D st = star(0, 0, cellSize * 0.33, cellSize * 0.15);
            s.setColor(RED_PEN);
            s.fill(st);
            s.setColor(INK);
            s.setStroke(new BasicStroke((float) Math.max(1.4, cellSize * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            s.draw(st);
            s.dispose();

            if (hint != null) paintHint(g);

            // player token
            double px = originX + (ax + 0.5 + nudgeX) * cellSize;
            double py = originY + (ay + 0.5 + nudgeY) * cellSize;
            paintPlayer(g, px, py, cellSize * 0.33, faceX, faceY, t);

            // paper scraps
            for (Particle p : particles) {
                Graphics2D c = (Graphics2D) g.create();
                c.translate(p.x, p.y);
                c.rotate(p.rotation);
                c.setComposite(AlphaComposite.SrcOver.derive(Math.max(0f, Math.min(1f, p.life))));
                c.setColor(p.color);
                c.fill(new Rectangle2D.Double(-5, -3, 10, 6));
                c.setColor(INK);
                c.setStroke(new BasicStroke(1f));
                c.draw(new Rectangle2D.Double(-5, -3, 10, 6));
                c.dispose();
            }

            if (wonAt != 0) paintStamp(g);
            g.dispose();
        }

        /** Static parts drawn once per size and maze: index card, tape, grid, hatched walls, labels. */
        private BufferedImage paintLayer() {
            BufferedImage img = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            hints(g);
            Maze maze = game.maze();
            int cols = maze.width();
            int rows = maze.height();
            double w = cellSize * cols;
            double h = cellSize * rows;
            double m = 10;

            // index card with shadow
            g.setColor(new Color(31, 42, 68, 45));
            g.fill(new Rectangle2D.Double(originX - m + 5, originY - m + 6, w + 2 * m, h + 2 * m));
            g.setColor(PAPER_LIGHT);
            g.fill(new Rectangle2D.Double(originX - m, originY - m, w + 2 * m, h + 2 * m));
            g.setColor(new Color(PENCIL.getRed(), PENCIL.getGreen(), PENCIL.getBlue(), 90));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Rectangle2D.Double(originX - m, originY - m, w + 2 * m, h + 2 * m));

            // cell grid
            g.setColor(new Color(GRID.getRed(), GRID.getGreen(), GRID.getBlue(), 110));
            for (int c = 0; c <= cols; c++) g.draw(new Line2D.Double(originX + c * cellSize, originY, originX + c * cellSize, originY + h));
            for (int r = 0; r <= rows; r++) g.draw(new Line2D.Double(originX, originY + r * cellSize, originX + w, originY + r * cellSize));

            // exit highlighter and start ring
            Cell ex = maze.exit();
            g.setColor(new Color(HIGHLIGHTER.getRed(), HIGHLIGHTER.getGreen(), HIGHLIGHTER.getBlue(), 190));
            g.fill(new RoundRectangle2D.Double(originX + ex.col() * cellSize + cellSize * 0.06, originY + ex.row() * cellSize + cellSize * 0.1,
                    cellSize * 0.9, cellSize * 0.82, cellSize * 0.35, cellSize * 0.5));
            Cell st = maze.start();
            g.setColor(new Color(PENCIL.getRed(), PENCIL.getGreen(), PENCIL.getBlue(), 170));
            g.setStroke(new BasicStroke((float) Math.max(1.2, cellSize * 0.04), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    1f, new float[] {(float) (cellSize * 0.08), (float) (cellSize * 0.07)}, 0f));
            double sr = cellSize * 0.42;
            g.draw(new Ellipse2D.Double(cx(st.col()) - sr, cy(st.row()) - sr, sr * 2, sr * 2));

            // walls: light ink wash, diagonal hatching, hand-drawn outline where a wall meets floor
            double ink = Math.max(1.6, cellSize * 0.06);
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    if (!isWall(maze, r, c)) continue;
                    double x = originX + c * cellSize;
                    double y = originY + r * cellSize;
                    Rectangle2D cell = new Rectangle2D.Double(x, y, cellSize, cellSize);
                    g.setColor(new Color(31, 42, 68, 30));
                    g.fill(cell);
                    Graphics2D hatch = (Graphics2D) g.create();
                    hatch.clip(cell);
                    hatch.setColor(new Color(31, 42, 68, 150));
                    hatch.setStroke(new BasicStroke((float) Math.max(1, cellSize * 0.03)));
                    double gap = Math.max(4, cellSize / 5.5);
                    for (double k = -cellSize; k < cellSize; k += gap) {
                        hatch.draw(new Line2D.Double(x + k, y + cellSize, x + k + cellSize, y));
                    }
                    hatch.dispose();
                }
            }
            g.setColor(INK);
            g.setStroke(new BasicStroke((float) ink, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    if (!isWall(maze, r, c)) continue;
                    double x = originX + c * cellSize;
                    double y = originY + r * cellSize;
                    double amp = cellSize * 0.06;
                    Random rnd = new Random(r * 7919L + c * 104729L);
                    if (!isWall(maze, r - 1, c)) wobble(g, x, y, x + cellSize, y, rnd, amp);
                    if (!isWall(maze, r, c + 1)) wobble(g, x + cellSize, y, x + cellSize, y + cellSize, rnd, amp);
                    if (!isWall(maze, r + 1, c)) wobble(g, x, y + cellSize, x + cellSize, y + cellSize, rnd, amp);
                    if (!isWall(maze, r, c - 1)) wobble(g, x, y, x, y + cellSize, rnd, amp);
                }
            }

            // masking tape on two corners
            tape(g, originX + w + m - 6, originY - m + 4, 0.75);
            tape(g, originX - m + 6, originY + h + m - 4, 0.75);

            // zero-based axis numbers, so a hand trace can be read straight off the board
            if (cellSize >= 18) {
                g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, (int) Math.max(9, Math.min(13, cellSize * 0.28))));
                g.setColor(PENCIL);
                FontMetrics fm = g.getFontMetrics();
                for (int c = 0; c < cols; c++) centre(g, String.valueOf(c), cx(c), originY - m - 6);
                for (int r = 0; r < rows; r++) {
                    String label = String.valueOf(r);
                    g.drawString(label, (float) (originX - m - 8 - fm.stringWidth(label)), (float) (cy(r) + fm.getAscent() / 2.0 - 2));
                }
            }
            g.dispose();
            return img;
        }

        private boolean isWall(Maze maze, int r, int c) {
            return r >= 0 && r < maze.height() && c >= 0 && c < maze.width() && !maze.open(new Cell(r, c));
        }

        private void tape(Graphics2D g, double x, double y, double angle) {
            Graphics2D t = (Graphics2D) g.create();
            t.translate(x, y);
            t.rotate(angle);
            t.setColor(new Color(TAPE.getRed(), TAPE.getGreen(), TAPE.getBlue(), 210));
            t.fill(new Rectangle2D.Double(-34, -10, 68, 20));
            t.setColor(new Color(255, 255, 255, 60));
            t.fill(new Rectangle2D.Double(-34, -10, 68, 6));
            t.dispose();
        }

        /** Red-pen loop drawn around the next square, an arrow inside, and a handwritten label. */
        private void paintHint(Graphics2D g) {
            double hx = cx(hint.col());
            double hy = cy(hint.row());
            double age = (System.nanoTime() - hintAt) / 1e9;
            double progress = Math.min(1, age / 0.35);
            double radius = cellSize * 0.42;
            Path2D loop = new Path2D.Double();
            int steps = 64;
            double span = 2.25 * Math.PI * progress;            // a bit more than one turn, like a real pen loop
            for (int i = 0; i <= steps; i++) {
                double a = -2.2 + span * i / steps;
                double rr = radius * (1 + 0.05 * Math.sin(3 * a + 1) + 0.07 * i / steps);
                double x = hx + Math.cos(a) * rr;
                double y = hy + Math.sin(a) * rr * 0.92;
                if (i == 0) loop.moveTo(x, y); else loop.lineTo(x, y);
            }
            g.setColor(RED_PEN);
            g.setStroke(new BasicStroke((float) Math.max(2, cellSize * 0.065), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(loop);
            if (progress < 1) return;

            Cell here = game.player();
            double dx = hint.col() - here.col();
            double dy = hint.row() - here.row();
            double a0 = radius * 0.5;
            double tipX = hx + dx * a0;
            double tipY = hy + dy * a0;
            g.draw(new Line2D.Double(hx - dx * a0, hy - dy * a0, tipX, tipY));
            double head = radius * 0.32;
            g.draw(new Line2D.Double(tipX, tipY, tipX - dx * head - dy * head, tipY - dy * head + dx * head));
            g.draw(new Line2D.Double(tipX, tipY, tipX - dx * head + dy * head, tipY - dy * head - dx * head));

            String label = "go " + name(here, hint);
            g.setFont(HAND.deriveFont((float) Math.max(12, Math.min(18, cellSize * 0.36))));
            FontMetrics fm = g.getFontMetrics();
            double gap = radius + 6;                           // write on the side away from the player
            double ly = dy > 0 ? hy + gap + fm.getAscent() : hy - gap;
            if (ly - fm.getAscent() < 2) ly = hy + gap + fm.getAscent();
            if (ly > getHeight() - 4) ly = hy - gap;
            double lx = Math.max(4, Math.min(getWidth() - fm.stringWidth(label) - 4, hx - fm.stringWidth(label) / 2.0));
            g.setColor(new Color(PAPER_LIGHT.getRed(), PAPER_LIGHT.getGreen(), PAPER_LIGHT.getBlue(), 220));
            g.fill(new RoundRectangle2D.Double(lx - 4, ly - fm.getAscent(), fm.stringWidth(label) + 8, fm.getAscent() + 5, 6, 6));
            g.setColor(RED_PEN);
            g.drawString(label, (float) lx, (float) ly);
        }

        /** A worn rubber stamp that slams onto the page. */
        private void paintStamp(Graphics2D g) {
            double age = (System.nanoTime() - wonAt) / 1e9;
            double k = Math.min(1, age / 0.22);
            double scale = 1 + 1.3 * Math.pow(1 - k, 3);
            Maze maze = game.maze();
            double m = 10;
            g.setColor(new Color(PAPER_LIGHT.getRed(), PAPER_LIGHT.getGreen(), PAPER_LIGHT.getBlue(), (int) (140 * k)));
            g.fill(new Rectangle2D.Double(originX - m, originY - m, cellSize * maze.width() + 2 * m, cellSize * maze.height() + 2 * m));

            Graphics2D s = (Graphics2D) g.create();
            s.translate(getWidth() / 2.0, getHeight() / 2.0);
            s.rotate(-0.13);
            s.scale(scale, scale);
            s.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, k * 1.4)));
            double w = Math.min(getWidth() * 0.72, 340);
            double h = 156;
            RoundRectangle2D outer = new RoundRectangle2D.Double(-w / 2, -h / 2, w, h, 20, 20);
            Color ink = new Color(RED_PEN.getRed(), RED_PEN.getGreen(), RED_PEN.getBlue(), 225);
            s.setColor(ink);
            s.setStroke(new BasicStroke(4.5f));
            s.draw(outer);
            s.setStroke(new BasicStroke(1.6f));
            s.draw(new RoundRectangle2D.Double(-w / 2 + 8, -h / 2 + 8, w - 16, h - 16, 14, 14));
            s.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 40));
            centre(s, "ESCAPED!", 0, -h / 2 + 56);
            int earned = stars();
            for (int i = 0; i < 3; i++) {
                Path2D st = star((i - 1) * 40, 4, 15, 6.5);
                s.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                if (i < earned) s.fill(st); else s.draw(st);
            }
            s.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
            centre(s, game.moves() + " moves" + (shortest > 0 ? " / shortest " + shortest : "") + " / " + elapsed(), 0, h / 2 - 24);
            // worn texture: speckles of paper showing through the ink
            s.setComposite(AlphaComposite.SrcOver);
            s.clip(outer);
            Random rnd = new Random(7);
            for (int i = 0; i < 320; i++) {
                double x = -w / 2 + rnd.nextDouble() * w;
                double y = -h / 2 + rnd.nextDouble() * h;
                double d = 0.8 + rnd.nextDouble() * 2.2;
                s.setColor(new Color(251, 246, 234, (int) ((90 + rnd.nextInt(120)) * k)));
                s.fill(new Ellipse2D.Double(x, y, d, d));
            }
            s.dispose();
        }
    }

    // ---- header and controls -------------------------------------------------------------

    /** One number in the header, on a paper label. */
    private static final class Stat extends JPanel {
        private final JLabel value = new JLabel("-", SwingConstants.CENTER);

        Stat(String title) {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(new EmptyBorder(6, 8, 9, 11));
            JLabel caption = new JLabel(title, SwingConstants.CENTER);
            caption.setForeground(PENCIL);
            caption.setFont(TYPE.deriveFont(10f));
            value.setForeground(INK);
            value.setFont(new Font(Font.SERIF, Font.BOLD, 24));
            add(caption, BorderLayout.NORTH);
            add(value, BorderLayout.CENTER);
        }

        void set(String text) { if (!text.equals(value.getText())) value.setText(text); }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            hints(g);
            sticker(g, 0, 0, getWidth() - 1, getHeight() - 1, PAPER_LIGHT, 4, 0);
            g.dispose();
        }
    }

    /** Header card with a live preview of the player; click it to change shape. */
    private final class PlayerCard extends JPanel {
        PlayerCard() {
            setOpaque(false);
            setPreferredSize(new Dimension(120, 62));
            setToolTipText("Click or press P for shape, C for colour");
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isRightMouseButton(e)) nextColour(); else nextShape();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            hints(g);
            int w = getWidth() - 1;
            int h = getHeight() - 1;
            sticker(g, 0, 0, w, h, PAPER_LIGHT, 4, 0);
            g.setColor(PENCIL);
            g.setFont(TYPE.deriveFont(10f));
            centre(g, "PLAYER", (w - 4) / 2.0, 17);
            double r = Math.min(h * 0.2, 13);
            paintPlayer(g, 24, h * 0.62, r, 1, 0, System.nanoTime() / 1e9);
            g.setColor(INK);
            g.setFont(TYPE.deriveFont(Font.PLAIN, 10f));
            String top = photo >= 0 ? "photo " + (photo + 1) : avatar.form().label;
            g.drawString(top, 44, (float) (h * 0.58));
            g.drawString(avatar.colourName(), 44, (float) (h * 0.58 + 12));
            g.dispose();
        }
    }

    /** Neo-brutalist paper tag: solid ink shadow, presses down when clicked. */
    private static final class TagButton extends JButton {
        private static final int OFFSET = 4;
        private final Color base;
        private boolean hover;

        TagButton(Action a, Color base) {
            super(a);
            this.base = base;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(false);               // keep arrow keys on the window bindings
            setForeground(INK);
            String text = (String) a.getValue(Action.NAME);
            boolean arrow = text != null && text.length() == 1;
            setFont(arrow ? new Font(Font.SANS_SERIF, Font.BOLD, 18) : TYPE);
            setBorder(arrow ? new EmptyBorder(5, 20, 9, 24) : new EmptyBorder(8, 14, 12, 18));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            hints(g);
            boolean down = getModel().isArmed() && getModel().isPressed();
            int shift = down ? OFFSET - 1 : hover ? -1 : 0;
            Color fill = hover && !down ? mix(base, Color.WHITE, 0.35) : base;
            sticker(g, 0, 0, getWidth() - 1, getHeight() - 1, fill, OFFSET, shift);
            g.dispose();
            Graphics2D text = (Graphics2D) g0.create();
            hints(text);
            text.translate(shift - OFFSET / 2, shift - OFFSET / 2);
            super.paintComponent(text);
            text.dispose();
        }

        private static Color mix(Color a, Color b, double t) {
            return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t),
                    (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                    (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
        }
    }

    /** Feedback line written on a yellow sticky note held by a strip of tape. */
    private static final class StickyNote extends JPanel {
        StickyNote() {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(new EmptyBorder(14, 16, 12, 16));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            hints(g);
            int w = getWidth();
            int h = getHeight();
            double nw = Math.min(w - 8, 640);
            double x = (w - nw) / 2;
            g.setColor(new Color(31, 42, 68, 40));
            g.fill(new Rectangle2D.Double(x + 4, 8, nw, h - 10));
            g.setColor(NOTE);
            g.fill(new Rectangle2D.Double(x, 4, nw, h - 10));
            g.setColor(new Color(TAPE.getRed(), TAPE.getGreen(), TAPE.getBlue(), 220));
            g.fill(new Rectangle2D.Double(w / 2.0 - 36, -2, 72, 14));
            g.dispose();
        }
    }

    // ---- launch --------------------------------------------------------------------------

    /**
     * Run with no arguments for the demo map. Pass rows to try a fixture without editing DEMO,
     * e.g. java -cp out maze.MazeApp "S#E"   or   java -cp out maze.MazeApp "S#E" "..."
     */
    public static void main(String[] args) {
        Maze first = args.length == 0 ? DEMO : new Maze(args);
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Maze Escape | ES234317");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.add(new MazeApp(new GameState(first, new BfsFinder())));
            frame.pack();
            frame.setMinimumSize(new Dimension(780, 640));
            frame.setLocationByPlatform(true);
            frame.setVisible(true);
        });
    }
}

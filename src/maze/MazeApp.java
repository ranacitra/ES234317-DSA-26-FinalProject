// package maze;

// import java.awt.*;
// import java.awt.event.ActionEvent;
// import java.util.List;
// import javax.swing.*;
// import javax.swing.border.EmptyBorder;

// public final class MazeApp extends JPanel {
//     static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");
//     private final GameState game;
//     private final JLabel[][] tiles;
//     private final JLabel message = new JLabel();
//     private Cell hint;

//     public MazeApp(GameState game) {
//         super(new BorderLayout(8, 8));
//         this.game = game;
//         setBorder(new EmptyBorder(12, 12, 12, 12));
//         Maze maze = game.maze();
//         tiles = new JLabel[maze.height()][maze.width()];
//         JPanel grid = new JPanel(new GridLayout(maze.height(), maze.width(), 2, 2));
//         for (int r = 0; r < maze.height(); r++) {
//             for (int c = 0; c < maze.width(); c++) {
//                 JLabel tile = new JLabel("", SwingConstants.CENTER);
//                 tile.setPreferredSize(new Dimension(42, 42));
//                 tile.setOpaque(true);
//                 tiles[r][c] = tile;
//                 grid.add(tile);
//             }
//         }
//         JPanel bar = new JPanel();
//         direction(bar, "Up", "UP", -1, 0);
//         direction(bar, "Down", "DOWN", 1, 0);
//         direction(bar, "Left", "LEFT", 0, -1);
//         direction(bar, "Right", "RIGHT", 0, 1);
//         JButton ask = new JButton("Hint");
//         ask.addActionListener(e -> showHint());
//         bar.add(ask);
//         JButton reset = new JButton("Restart");
//         reset.addActionListener(e -> { game.reset(); hint = null; draw("Restarted."); });
//         bar.add(reset);
//         add(grid, BorderLayout.CENTER);
//         add(bar, BorderLayout.NORTH);
//         add(message, BorderLayout.SOUTH);
//         draw("Guide P to E. Use the arrow keys or buttons.");
//     }

//     private void direction(JPanel bar, String label, String key, int dr, int dc) {
//         Action action = new AbstractAction(label) {
//             public void actionPerformed(ActionEvent event) {
//                 if (game.won()) { draw("Exit reached. Restart to play again."); return; }
//                 boolean moved = game.move(dr, dc);
//                 if (moved) hint = null;
//                 draw(game.won() ? "Exit reached!" : moved ? "Keep exploring." : "No move.");
//             }
//         };
//         bar.add(new JButton(action));
//         getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
//         getActionMap().put(key, action);
//     }

//     private void showHint() {
//         if (game.won()) { draw("Already at the exit."); return; }
//         try {
//             List<Cell> route = game.route();
//             hint = route.size() > 1 ? route.get(1) : null;
//             draw(hint == null ? "No route to the exit." : "Try the tile marked +.");
//         } catch (UnsupportedOperationException unfinished) {
//             draw(unfinished.getMessage());
//         }
//     }

//     private void draw(String feedback) {
//         Maze maze = game.maze();
//         for (int r = 0; r < tiles.length; r++) {
//             for (int c = 0; c < tiles[r].length; c++) {
//                 Cell p = new Cell(r, c);
//                 JLabel tile = tiles[r][c];
//                 String mark = p.equals(game.player()) ? "P" : p.equals(hint) ? "+" :
//                         p.equals(maze.exit()) ? "E" : p.equals(maze.start()) ? "S" :
//                         maze.open(p) ? "" : "#";
//                 tile.setText(mark);
//                 tile.setBackground(maze.open(p) ? new Color(225, 240, 234) : Color.DARK_GRAY);
//                 tile.setForeground(maze.open(p) ? Color.BLACK : Color.WHITE);
//             }
//         }
//         message.setText("Moves " + game.moves() + "   |   " + feedback);
//     }

//     public static void main(String[] args) {
//         SwingUtilities.invokeLater(() -> {
//             JFrame frame = new JFrame("Maze Escape | ES234317");
//             frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
//             frame.add(new MazeApp(new GameState(DEMO, new BfsFinder())));
//             frame.pack();
//             frame.setLocationByPlatform(true);
//             frame.setVisible(true);
//         });
//     }
// }
// package maze;

// import java.awt.*;
// import java.awt.event.ActionEvent;
// import java.awt.event.MouseAdapter;
// import java.awt.event.MouseEvent;
// import java.awt.geom.Ellipse2D;
// import java.awt.geom.Path2D;
// import java.awt.geom.RoundRectangle2D;
// import java.util.ArrayList;
// import java.util.LinkedHashSet;
// import java.util.List;
// import java.util.Random;
// import java.util.Set;
// import javax.swing.*;
// import javax.swing.border.EmptyBorder;

// /** Swing front end: animated board, HUD, sound effects. */
// public final class MazeApp extends JPanel {
//     static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");

//     // ---- palette -------------------------------------------------------------------------
//     private static final Color BG_TOP = new Color(0x12162b);
//     private static final Color BG_BOTTOM = new Color(0x232a4f);
//     private static final Color FLOOR = new Color(0x1a2040);
//     private static final Color WALL = new Color(0x4b57a8);
//     private static final Color WALL_LIGHT = new Color(0x7480d6);
//     private static final Color PLAYER = new Color(0x4cc9f0);
//     private static final Color HINT = new Color(0xffb703);
//     private static final Color EXIT = new Color(0x06d6a0);
//     private static final Color TRAIL = new Color(0x4cc9f0);
//     private static final Color TEXT = new Color(0xe8ecff);
//     private static final Color MUTED = new Color(0x9aa3d4);
//     private static final Color[] CONFETTI = {
//         new Color(0xffb703), new Color(0x06d6a0), new Color(0x4cc9f0), new Color(0xf72585), new Color(0xb5179e)
//     };

//     // ---- state ---------------------------------------------------------------------------
//     private GameState game;
//     private Cell hint;
//     private int shortest = -1;
//     private final Set<Cell> trail = new LinkedHashSet<>();
//     private long startedAt;     // nanoTime of first move, 0 = not started
//     private long finishedAt;    // nanoTime of victory, 0 = still playing
//     private final List<Particle> particles = new ArrayList<>();
//     private final Random random = new Random();

//     private final Board board = new Board();
//     private final Stat movesStat = new Stat("MOVES");
//     private final Stat timeStat = new Stat("TIME");
//     private final Stat bestStat = new Stat("SHORTEST");
//     private final JLabel message = new JLabel(" ", SwingConstants.CENTER);
//     private final JButton soundButton;

//     public MazeApp(GameState game) {
//         super(new BorderLayout(0, 10));
//         setBorder(new EmptyBorder(14, 16, 14, 16));

//         JPanel hud = new JPanel(new GridLayout(1, 3, 10, 0));
//         hud.setOpaque(false);
//         hud.add(movesStat);
//         hud.add(timeStat);
//         hud.add(bestStat);

//         message.setForeground(TEXT);
//         message.setFont(message.getFont().deriveFont(Font.PLAIN, 14f));

//         JPanel dpad = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
//         dpad.setOpaque(false);
//         dpad.add(button(direction("↑", "UP", "W", -1, 0), new Color(0x3d4785)));
//         dpad.add(button(direction("↓", "DOWN", "S", 1, 0), new Color(0x3d4785)));
//         dpad.add(button(direction("←", "LEFT", "A", 0, -1), new Color(0x3d4785)));
//         dpad.add(button(direction("→", "RIGHT", "D", 0, 1), new Color(0x3d4785)));

//         JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
//         actions.setOpaque(false);
//         actions.add(button(action("Hint (H)", "H", this::showHint), new Color(0xe09f00)));
//         actions.add(button(action("Restart (R)", "R", this::restart), new Color(0xd6455d)));
//         soundButton = button(action("Sound: on (M)", "M", this::toggleSound), new Color(0x6c5ce7));
//         actions.add(soundButton);

//         JPanel south = new JPanel(new GridLayout(3, 1, 0, 8));
//         south.setOpaque(false);
//         south.add(dpad);
//         south.add(actions);
//         south.add(message);

//         add(hud, BorderLayout.NORTH);
//         add(board, BorderLayout.CENTER);
//         add(south, BorderLayout.SOUTH);

//         loadLevel(game, "Guide the cyan ball to the green star. Arrow keys or WASD.");
//         new Timer(16, e -> tick()).start();
//     }

//     // ---- controls ------------------------------------------------------------------------

//     private Action direction(String label, String key, String altKey, int dr, int dc) {
//         Action a = new AbstractAction(label) {
//             public void actionPerformed(ActionEvent e) { step(dr, dc); }
//         };
//         bind(key, a);
//         bind(altKey, a);
//         return a;
//     }

//     private Action action(String label, String key, Runnable run) {
//         Action a = new AbstractAction(label) {
//             public void actionPerformed(ActionEvent e) { run.run(); }
//         };
//         bind(key, a);
//         return a;
//     }

//     private void bind(String key, Action a) {
//         getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
//         getActionMap().put(key, a);
//     }

//     private JButton button(Action a, Color color) {
//         return new FlatButton(a, color);
//     }

//     private void step(int dr, int dc) {
//         if (game.won()) {
//             say("Exit reached. Press R to play again.");
//             return;
//         }
//         Cell before = game.player();
//         boolean moved = game.move(dr, dc);
//         board.facing(dc, dr);
//         if (!moved) {
//             board.bump(dr, dc);
//             Sound.bump();
//             say("Blocked. Try another direction.");
//             return;
//         }
//         hint = null;
//         trail.add(before);
//         if (startedAt == 0) startedAt = System.nanoTime();
//         if (game.won()) {
//             victory();
//         } else {
//             Sound.move();
//             say("Keep exploring.");
//         }
//         updateStats();
//     }

//     private void showHint() {
//         if (game.won()) { say("Already at the exit."); return; }
//         try {
//             List<Cell> route = game.route();
//             hint = route.size() > 1 ? route.get(1) : null;
//             if (hint == null) {
//                 Sound.bump();
//                 say("No route to the exit.");
//             } else {
//                 Sound.hint();
//                 say("Hint: go " + name(game.player(), hint) + " (" + (route.size() - 1) + " moves to the exit).");
//             }
//         } catch (UnsupportedOperationException unfinished) {
//             say(unfinished.getMessage());
//         }
//     }

//     private void restart() {
//         game.reset();
//         hint = null;
//         trail.clear();
//         particles.clear();
//         startedAt = 0;
//         finishedAt = 0;
//         board.snap();
//         Sound.restart();
//         say("Restarted.");
//         updateStats();
//     }

//     private void toggleSound() {
//         boolean muted = Sound.toggleMute();
//         soundButton.setText(muted ? "Sound: off (M)" : "Sound: on (M)");
//         if (!muted) Sound.hint();
//     }

//     private void victory() {
//         finishedAt = System.nanoTime();
//         Sound.win();
//         board.celebrate();
//         int stars = stars();
//         say("Exit reached in " + game.moves() + " moves"
//                 + (shortest > 0 ? " (shortest " + shortest + ")" : "") + ". " + stars + " of 3 stars.");
//     }

//     private int stars() {
//         if (shortest <= 0 || game.moves() <= shortest) return 3;
//         return game.moves() <= shortest * 3 / 2 ? 2 : 1;
//     }

//     private void loadLevel(GameState next, String feedback) {
//         game = next;
//         hint = null;
//         trail.clear();
//         particles.clear();
//         startedAt = 0;
//         finishedAt = 0;
//         try {
//             List<Cell> route = game.route();
//             shortest = route.isEmpty() ? -1 : route.size() - 1;
//         } catch (UnsupportedOperationException unfinished) {
//             shortest = -1;
//         }
//         board.configure();
//         say(feedback);
//         updateStats();
//         revalidate();
//         Window window = SwingUtilities.getWindowAncestor(this);
//         if (window != null) window.pack();
//     }

//     private void say(String text) { message.setText(text); }

//     private void updateStats() {
//         movesStat.set(String.valueOf(game.moves()));
//         bestStat.set(shortest > 0 ? String.valueOf(shortest) : "-");
//         timeStat.set(elapsed());
//     }

//     private String elapsed() {
//         if (startedAt == 0) return "0:00";
//         long end = finishedAt != 0 ? finishedAt : System.nanoTime();
//         long seconds = (end - startedAt) / 1_000_000_000L;
//         return seconds / 60 + ":" + String.format("%02d", seconds % 60);
//     }

//     private void tick() {
//         board.update();
//         if (finishedAt == 0) timeStat.set(elapsed());
//         board.repaint();
//     }

//     private static String name(Cell from, Cell to) {
//         int dr = to.row() - from.row();
//         int dc = to.col() - from.col();
//         return dr < 0 ? "up" : dr > 0 ? "down" : dc < 0 ? "left" : "right";
//     }

//     // ---- painting ------------------------------------------------------------------------

//     @Override
//     protected void paintComponent(Graphics g0) {
//         Graphics2D g = (Graphics2D) g0.create();
//         g.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM));
//         g.fillRect(0, 0, getWidth(), getHeight());
//         g.dispose();
//     }

//     private static Path2D star(double cx, double cy, double outer, double inner) {
//         Path2D p = new Path2D.Double();
//         for (int i = 0; i < 10; i++) {
//             double angle = -Math.PI / 2 + i * Math.PI / 5;
//             double radius = i % 2 == 0 ? outer : inner;
//             double x = cx + Math.cos(angle) * radius;
//             double y = cy + Math.sin(angle) * radius;
//             if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
//         }
//         p.closePath();
//         return p;
//     }

//     private static void hints(Graphics2D g) {
//         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
//         g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
//         g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
//     }

//     private static final class Particle {
//         double x, y, vx, vy, rotation, spin;
//         float life = 1f;
//         Color color;
//     }

//     /** The maze itself: eased player movement, pulsing hint, trail, shake and confetti. */
//     private final class Board extends JPanel {
//         private double ax, ay;              // animated player position in grid units
//         private double nudgeX, nudgeY;      // brief push toward a wall
//         private int faceX = 1, faceY;       // last direction, for the eyes
//         private double cellSize = 40, originX, originY;
//         private long wonAt;

//         Board() { setOpaque(false); }

//         void configure() {
//             int cols = game.maze().width();
//             int rows = game.maze().height();
//             int px = cols <= 9 ? 56 : cols <= 17 ? 42 : 34;
//             setPreferredSize(new Dimension(cols * px + 20, rows * px + 20));
//             wonAt = 0;
//             snap();
//         }

//         void snap() {
//             ax = game.player().col();
//             ay = game.player().row();
//             nudgeX = nudgeY = 0;
//             wonAt = 0;
//         }

//         void facing(int dx, int dy) { if (dx != 0 || dy != 0) { faceX = dx; faceY = dy; } }

//         void bump(int dr, int dc) { nudgeX = dc * 0.22; nudgeY = dr * 0.22; }

//         void celebrate() {
//             wonAt = System.nanoTime();
//             double cx = originX + (game.maze().exit().col() + 0.5) * cellSize;
//             double cy = originY + (game.maze().exit().row() + 0.5) * cellSize;
//             for (int i = 0; i < 110; i++) {
//                 Particle p = new Particle();
//                 p.x = cx;
//                 p.y = cy;
//                 double angle = random.nextDouble() * Math.PI * 2;
//                 double speed = 2 + random.nextDouble() * 6;
//                 p.vx = Math.cos(angle) * speed;
//                 p.vy = Math.sin(angle) * speed - 3;
//                 p.spin = (random.nextDouble() - 0.5) * 0.4;
//                 p.color = CONFETTI[random.nextInt(CONFETTI.length)];
//                 particles.add(p);
//             }
//         }

//         void update() {
//             Cell p = game.player();
//             ax += (p.col() - ax) * 0.30;
//             ay += (p.row() - ay) * 0.30;
//             nudgeX *= 0.78;
//             nudgeY *= 0.78;
//             for (int i = particles.size() - 1; i >= 0; i--) {
//                 Particle q = particles.get(i);
//                 q.vy += 0.22;
//                 q.x += q.vx;
//                 q.y += q.vy;
//                 q.rotation += q.spin;
//                 q.life -= 0.008f;
//                 if (q.life <= 0 || q.y > getHeight() + 20) particles.remove(i);
//             }
//         }

//         @Override
//         protected void paintComponent(Graphics g0) {
//             Graphics2D g = (Graphics2D) g0.create();
//             hints(g);
//             Maze maze = game.maze();
//             int rows = maze.height();
//             int cols = maze.width();
//             cellSize = Math.floor(Math.min((getWidth() - 20.0) / cols, (getHeight() - 20.0) / rows));
//             originX = Math.round((getWidth() - cellSize * cols) / 2.0);
//             originY = Math.round((getHeight() - cellSize * rows) / 2.0);
//             double t = System.nanoTime() / 1e9;
//             double pulse = (Math.sin(t * 5) + 1) / 2;

//             // board card with soft shadow
//             g.setColor(new Color(0, 0, 0, 70));
//             g.fill(new RoundRectangle2D.Double(originX - 6, originY - 2, cellSize * cols + 12, cellSize * rows + 14, 22, 22));
//             g.setColor(FLOOR);
//             g.fill(new RoundRectangle2D.Double(originX - 6, originY - 6, cellSize * cols + 12, cellSize * rows + 12, 22, 22));

//             double inset = Math.max(1, cellSize * 0.04);
//             for (int r = 0; r < rows; r++) {
//                 for (int c = 0; c < cols; c++) {
//                     Cell cell = new Cell(r, c);
//                     double x = originX + c * cellSize + inset;
//                     double y = originY + r * cellSize + inset;
//                     double s = cellSize - 2 * inset;
//                     if (!maze.open(cell)) {
//                         g.setColor(WALL);
//                         g.fill(new RoundRectangle2D.Double(x, y, s, s, s * 0.28, s * 0.28));
//                         g.setColor(WALL_LIGHT);
//                         g.fill(new RoundRectangle2D.Double(x + s * 0.1, y + s * 0.08, s * 0.8, s * 0.22, s * 0.2, s * 0.2));
//                     } else if (trail.contains(cell)) {
//                         g.setColor(new Color(TRAIL.getRed(), TRAIL.getGreen(), TRAIL.getBlue(), 55));
//                         g.fill(new Ellipse2D.Double(x + s * 0.3, y + s * 0.3, s * 0.4, s * 0.4));
//                     }
//                 }
//             }

//             // start ring and exit star
//             Cell st = maze.start();
//             g.setColor(new Color(PLAYER.getRed(), PLAYER.getGreen(), PLAYER.getBlue(), 120));
//             g.setStroke(new BasicStroke((float) (cellSize * 0.06)));
//             double sr = cellSize * 0.34;
//             g.draw(new Ellipse2D.Double(cx(st.col()) - sr, cy(st.row()) - sr, sr * 2, sr * 2));

//             Cell ex = maze.exit();
//             double ecx = cx(ex.col());
//             double ecy = cy(ex.row());
//             double glow = cellSize * (0.55 + 0.12 * pulse);
//             g.setPaint(new RadialGradientPaint((float) ecx, (float) ecy, (float) glow,
//                     new float[] {0f, 1f}, new Color[] {new Color(6, 214, 160, 150), new Color(6, 214, 160, 0)}));
//             g.fill(new Ellipse2D.Double(ecx - glow, ecy - glow, glow * 2, glow * 2));
//             g.setColor(EXIT);
//             g.fill(star(ecx, ecy, cellSize * 0.34, cellSize * 0.15));

//             // hint marker: pulsing glow with an arrow toward the suggested square
//             if (hint != null) {
//                 double hx = cx(hint.col());
//                 double hy = cy(hint.row());
//                 double radius = cellSize * (0.30 + 0.08 * pulse);
//                 g.setPaint(new RadialGradientPaint((float) hx, (float) hy, (float) (radius * 1.8),
//                         new float[] {0f, 1f}, new Color[] {new Color(255, 183, 3, 170), new Color(255, 183, 3, 0)}));
//                 g.fill(new Ellipse2D.Double(hx - radius * 1.8, hy - radius * 1.8, radius * 3.6, radius * 3.6));
//                 g.setColor(HINT);
//                 g.fill(new Ellipse2D.Double(hx - radius, hy - radius, radius * 2, radius * 2));
//                 Cell here = game.player();
//                 double angle = Math.atan2(hint.row() - here.row(), hint.col() - here.col());
//                 Graphics2D a = (Graphics2D) g.create();
//                 a.translate(hx, hy);
//                 a.rotate(angle);
//                 Path2D arrow = new Path2D.Double();
//                 arrow.moveTo(radius * 0.7, 0);
//                 arrow.lineTo(-radius * 0.4, -radius * 0.55);
//                 arrow.lineTo(-radius * 0.4, radius * 0.55);
//                 arrow.closePath();
//                 a.setColor(new Color(0x2b2000));
//                 a.fill(arrow);
//                 a.dispose();
//             }

//             // player
//             double px = originX + (ax + 0.5 + nudgeX) * cellSize;
//             double py = originY + (ay + 0.5 + nudgeY) * cellSize;
//             double pr = cellSize * 0.34;
//             g.setColor(new Color(0, 0, 0, 70));
//             g.fill(new Ellipse2D.Double(px - pr, py - pr + pr * 0.35, pr * 2, pr * 2));
//             g.setPaint(new RadialGradientPaint((float) (px - pr * 0.3), (float) (py - pr * 0.35), (float) (pr * 1.3),
//                     new float[] {0f, 1f}, new Color[] {new Color(0xbdf0ff), PLAYER}));
//             g.fill(new Ellipse2D.Double(px - pr, py - pr, pr * 2, pr * 2));
//             double len = Math.hypot(faceX, faceY);
//             double dx = faceX / len;
//             double dy = faceY / len;
//             for (int side = -1; side <= 1; side += 2) {
//                 double ex1 = px + dx * pr * 0.35 + -dy * side * pr * 0.38;
//                 double ey1 = py + dy * pr * 0.35 + dx * side * pr * 0.38;
//                 g.setColor(Color.WHITE);
//                 g.fill(new Ellipse2D.Double(ex1 - pr * 0.24, ey1 - pr * 0.24, pr * 0.48, pr * 0.48));
//                 g.setColor(new Color(0x10142a));
//                 g.fill(new Ellipse2D.Double(ex1 + dx * pr * 0.08 - pr * 0.12, ey1 + dy * pr * 0.08 - pr * 0.12, pr * 0.24, pr * 0.24));
//             }

//             // confetti
//             for (Particle p : particles) {
//                 Graphics2D c = (Graphics2D) g.create();
//                 c.translate(p.x, p.y);
//                 c.rotate(p.rotation);
//                 c.setColor(new Color(p.color.getRed(), p.color.getGreen(), p.color.getBlue(), Math.max(0, Math.min(255, (int) (p.life * 255)))));
//                 c.fillRect(-4, -2, 8, 4);
//                 c.dispose();
//             }

//             if (wonAt != 0) paintVictory(g);
//             g.dispose();
//         }

//         private double cx(int index) { return originX + (index + 0.5) * cellSize; }

//         private double cy(int index) { return originY + (index + 0.5) * cellSize; }

//         private void paintVictory(Graphics2D g) {
//             double age = (System.nanoTime() - wonAt) / 1e9;
//             double ease = Math.min(1, age / 0.5);
//             ease = 1 - Math.pow(1 - ease, 3);
//             double w = Math.min(getWidth() * 0.78, 360) * ease;
//             double h = 150 * ease;
//             double x = (getWidth() - w) / 2;
//             double y = (getHeight() - h) / 2;
//             g.setColor(new Color(12, 16, 40, (int) (225 * ease)));
//             g.fill(new RoundRectangle2D.Double(x, y, w, h, 26, 26));
//             if (ease < 1) return;
//             g.setColor(TEXT);
//             g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
//             center(g, "You escaped!", getWidth() / 2.0, y + 42);
//             int stars = stars();
//             for (int i = 0; i < 3; i++) {
//                 double sx = getWidth() / 2.0 + (i - 1) * 46;
//                 double sy = y + 78;
//                 g.setColor(i < stars ? HINT : new Color(0x39406b));
//                 g.fill(star(sx, sy, 18, 8));
//             }
//             g.setColor(MUTED);
//             g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
//             center(g, game.moves() + " moves" + (shortest > 0 ? " · shortest " + shortest : "") + " · " + elapsed(),
//                     getWidth() / 2.0, y + 118);
//         }

//         private void center(Graphics2D g, String text, double cx, double baseline) {
//             FontMetrics fm = g.getFontMetrics();
//             g.drawString(text, (float) (cx - fm.stringWidth(text) / 2.0), (float) baseline);
//         }
//     }

//     /** Small rounded card showing one number in the header. */
//     private static final class Stat extends JPanel {
//         private final JLabel value = new JLabel("-", SwingConstants.CENTER);

//         Stat(String title) {
//             super(new BorderLayout());
//             setOpaque(false);
//             setBorder(new EmptyBorder(6, 8, 6, 8));
//             JLabel caption = new JLabel(title, SwingConstants.CENTER);
//             caption.setForeground(MUTED);
//             caption.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
//             value.setForeground(TEXT);
//             value.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
//             add(caption, BorderLayout.NORTH);
//             add(value, BorderLayout.CENTER);
//         }

//         void set(String text) { if (!text.equals(value.getText())) value.setText(text); }

//         @Override
//         protected void paintComponent(Graphics g0) {
//             Graphics2D g = (Graphics2D) g0.create();
//             hints(g);
//             g.setColor(new Color(255, 255, 255, 18));
//             g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
//             g.dispose();
//         }
//     }

//     /** Flat rounded button with hover and pressed colours. */
//     private static final class FlatButton extends JButton {
//         private final Color base;
//         private boolean hover;

//         FlatButton(Action a, Color base) {
//             super(a);
//             this.base = base;
//             setOpaque(false);
//             setContentAreaFilled(false);
//             setBorderPainted(false);
//             setFocusPainted(false);
//             setFocusable(false);               // keep arrow keys on the window bindings
//             setForeground(Color.WHITE);
//             setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
//             setBorder(new EmptyBorder(9, 16, 9, 16));
//             setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
//             addMouseListener(new MouseAdapter() {
//                 @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
//                 @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
//             });
//         }

//         @Override
//         protected void paintComponent(Graphics g0) {
//             Graphics2D g = (Graphics2D) g0.create();
//             hints(g);
//             Color c = getModel().isPressed() ? base.darker() : hover ? base.brighter() : base;
//             g.setColor(c);
//             g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
//             g.dispose();
//             super.paintComponent(g0);
//         }
//     }

//     public static void main(String[] args) {
//         SwingUtilities.invokeLater(() -> {
//             JFrame frame = new JFrame("Maze Escape | ES234317");
//             frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
//             frame.add(new MazeApp(new GameState(DEMO, new BfsFinder())));
//             frame.pack();
//             frame.setMinimumSize(new Dimension(560, 560));
//             frame.setLocationByPlatform(true);
//             frame.setVisible(true);
//         });
//     }
// }

package maze;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Swing front end: animated board, HUD, sound effects. */
public final class MazeApp extends JPanel {
    static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");

    // ---- palette -------------------------------------------------------------------------
    private static final Color BG_TOP = new Color(0x12162b);
    private static final Color BG_BOTTOM = new Color(0x232a4f);
    private static final Color FLOOR = new Color(0x1a2040);
    private static final Color WALL = new Color(0x4b57a8);
    private static final Color WALL_LIGHT = new Color(0x7480d6);
    private static final Color PLAYER = new Color(0x4cc9f0);
    private static final Color HINT = new Color(0xffb703);
    private static final Color EXIT = new Color(0x06d6a0);
    private static final Color TRAIL = new Color(0x4cc9f0);
    private static final Color TEXT = new Color(0xe8ecff);
    private static final Color MUTED = new Color(0x9aa3d4);
    private static final Color[] CONFETTI = {
        new Color(0xffb703), new Color(0x06d6a0), new Color(0x4cc9f0), new Color(0xf72585), new Color(0xb5179e)
    };

    // ---- state ---------------------------------------------------------------------------
    private GameState game;
    private int level;
    private Cell hint;
    private int shortest = -1;
    private final Set<Cell> trail = new LinkedHashSet<>();
    private long startedAt;     // nanoTime of first move, 0 = not started
    private long finishedAt;    // nanoTime of victory, 0 = still playing
    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();
    /** Player photos from assets/player*.png (run from the project root). Empty = classic ball. */
    private final List<BufferedImage> skins = loadSkins();
    private int skin = skins.isEmpty() ? -1 : 0;          // -1 = classic ball
    private BufferedImage skinCache;
    private int skinCacheSize;
    private int skinCacheIndex = -2;

    private final Board board = new Board();
    private final Stat levelStat = new Stat("LEVEL");
    private final Stat movesStat = new Stat("MOVES");
    private final Stat timeStat = new Stat("TIME");
    private final Stat bestStat = new Stat("SHORTEST");
    private final JLabel message = new JLabel(" ", SwingConstants.CENTER);
    private final JButton soundButton;

    public MazeApp(GameState game) {
        super(new BorderLayout(0, 10));
        setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel hud = new JPanel(new GridLayout(1, 4, 10, 0));
        hud.setOpaque(false);
        hud.add(levelStat);
        hud.add(movesStat);
        hud.add(timeStat);
        hud.add(bestStat);

        message.setForeground(TEXT);
        message.setFont(message.getFont().deriveFont(Font.PLAIN, 14f));

        JPanel dpad = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        dpad.setOpaque(false);
        dpad.add(button(direction("↑", "UP", "W", -1, 0), new Color(0x3d4785)));
        dpad.add(button(direction("↓", "DOWN", "S", 1, 0), new Color(0x3d4785)));
        dpad.add(button(direction("←", "LEFT", "A", 0, -1), new Color(0x3d4785)));
        dpad.add(button(direction("→", "RIGHT", "D", 0, 1), new Color(0x3d4785)));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        actions.setOpaque(false);
        actions.add(button(action("Hint (H)", "H", this::showHint), new Color(0xe09f00)));
        actions.add(button(action("Restart (R)", "R", this::restart), new Color(0xd6455d)));
        actions.add(button(action("Next level (N)", "N", this::nextLevel), new Color(0x13a57f)));
        if (!skins.isEmpty()) actions.add(button(action("Player (P)", "P", this::nextSkin), new Color(0x3d4785)));
        soundButton = button(action("Sound: on (M)", "M", this::toggleSound), new Color(0x6c5ce7));
        actions.add(soundButton);

        JPanel south = new JPanel(new GridLayout(3, 1, 0, 8));
        south.setOpaque(false);
        south.add(dpad);
        south.add(actions);
        south.add(message);

        add(hud, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        loadLevel(game, "Guide your player to the green star. Arrow keys or WASD.");
        new Timer(16, e -> tick()).start();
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

    private void bind(String key, Action a) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, a);
    }

    private JButton button(Action a, Color color) {
        return new FlatButton(a, color);
    }

    private void step(int dr, int dc) {
        if (game.won()) {
            say("Exit reached. Press R to replay or N for the next level.");
            return;
        }
        Cell before = game.player();
        boolean moved = game.move(dr, dc);
        board.facing(dc, dr);
        if (!moved) {
            board.bump(dr, dc);
            Sound.bump();
            say("Blocked. Try another direction.");
            return;
        }
        hint = null;
        trail.add(before);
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
                say("No route to the exit.");
            } else {
                Sound.hint();
                say("Hint: go " + name(game.player(), hint) + " (" + (route.size() - 1) + " moves to the exit).");
            }
        } catch (UnsupportedOperationException unfinished) {
            say(unfinished.getMessage());
        }
    }

    private void restart() {
        game.reset();
        hint = null;
        trail.clear();
        particles.clear();
        startedAt = 0;
        finishedAt = 0;
        board.snap();
        Sound.restart();
        say("Restarted.");
        updateStats();
    }

    private void nextLevel() {
        level++;
        Sound.level();
        loadLevel(new GameState(levelMaze(level), new BfsFinder()), "Level " + (level + 1) + ". Find the exit.");
    }

    private void nextSkin() {
        skin = skin + 1 >= skins.size() ? -1 : skin + 1;   // photos, then the classic ball, then wrap
        Sound.hint();
        say(skin < 0 ? "Player: classic ball." : "Player: photo " + (skin + 1) + " of " + skins.size() + ".");
    }

    private static List<BufferedImage> loadSkins() {
        List<BufferedImage> found = new ArrayList<>();
        File[] files = new File("assets").listFiles((d, n) -> n.matches("player.*\\.(png|jpg|jpeg)"));
        if (files == null) return found;
        java.util.Arrays.sort(files);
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

    /** Photo scaled to a square of the given size, cached; scaled in halving steps for smooth edges. */
    private BufferedImage skinImage(int size) {
        if (skinCache != null && skinCacheSize == size && skinCacheIndex == skin) return skinCache;
        BufferedImage src = skins.get(skin);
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
        skinCache = out;
        skinCacheSize = size;
        skinCacheIndex = skin;
        return out;
    }

    private void toggleSound() {
        boolean muted = Sound.toggleMute();
        soundButton.setText(muted ? "Sound: off (M)" : "Sound: on (M)");
        if (!muted) Sound.hint();
    }

    private void victory() {
        finishedAt = System.nanoTime();
        Sound.win();
        board.celebrate();
        int stars = stars();
        say("Exit reached in " + game.moves() + " moves"
                + (shortest > 0 ? " (shortest " + shortest + ")" : "") + ". " + stars + " of 3 stars.");
    }

    private int stars() {
        if (shortest <= 0 || game.moves() <= shortest) return 3;
        return game.moves() <= shortest * 3 / 2 ? 2 : 1;
    }

    private void loadLevel(GameState next, String feedback) {
        game = next;
        hint = null;
        trail.clear();
        particles.clear();
        startedAt = 0;
        finishedAt = 0;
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
        bestStat.set(shortest > 0 ? String.valueOf(shortest) : "-");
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
    }

    private static String name(Cell from, Cell to) {
        int dr = to.row() - from.row();
        int dc = to.col() - from.col();
        return dr < 0 ? "up" : dr > 0 ? "down" : dc < 0 ? "left" : "right";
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
        for (char[] row : grid) java.util.Arrays.fill(row, '#');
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

    // ---- painting ------------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setPaint(new GradientPaint(0, 0, BG_TOP, 0, getHeight(), BG_BOTTOM));
        g.fillRect(0, 0, getWidth(), getHeight());
        g.dispose();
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

    private static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static final class Particle {
        double x, y, vx, vy, rotation, spin;
        float life = 1f;
        Color color;
    }

    /** The maze itself: eased player movement, pulsing hint, trail, shake and confetti. */
    private final class Board extends JPanel {
        private double ax, ay;              // animated player position in grid units
        private double nudgeX, nudgeY;      // brief push toward a wall
        private int faceX = 1, faceY;       // last direction, for the eyes
        private double cellSize = 40, originX, originY;
        private long wonAt;

        Board() { setOpaque(false); }

        void configure() {
            int cols = game.maze().width();
            int rows = game.maze().height();
            int px = cols <= 9 ? 56 : cols <= 17 ? 42 : 34;
            setPreferredSize(new Dimension(cols * px + 20, rows * px + 20));
            wonAt = 0;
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

        void celebrate() {
            wonAt = System.nanoTime();
            double cx = originX + (game.maze().exit().col() + 0.5) * cellSize;
            double cy = originY + (game.maze().exit().row() + 0.5) * cellSize;
            for (int i = 0; i < 110; i++) {
                Particle p = new Particle();
                p.x = cx;
                p.y = cy;
                double angle = random.nextDouble() * Math.PI * 2;
                double speed = 2 + random.nextDouble() * 6;
                p.vx = Math.cos(angle) * speed;
                p.vy = Math.sin(angle) * speed - 3;
                p.spin = (random.nextDouble() - 0.5) * 0.4;
                p.color = CONFETTI[random.nextInt(CONFETTI.length)];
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

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            hints(g);
            Maze maze = game.maze();
            int rows = maze.height();
            int cols = maze.width();
            cellSize = Math.floor(Math.min((getWidth() - 20.0) / cols, (getHeight() - 20.0) / rows));
            originX = Math.round((getWidth() - cellSize * cols) / 2.0);
            originY = Math.round((getHeight() - cellSize * rows) / 2.0);
            double t = System.nanoTime() / 1e9;
            double pulse = (Math.sin(t * 5) + 1) / 2;

            // board card with soft shadow
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new RoundRectangle2D.Double(originX - 6, originY - 2, cellSize * cols + 12, cellSize * rows + 14, 22, 22));
            g.setColor(FLOOR);
            g.fill(new RoundRectangle2D.Double(originX - 6, originY - 6, cellSize * cols + 12, cellSize * rows + 12, 22, 22));

            double inset = Math.max(1, cellSize * 0.04);
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    Cell cell = new Cell(r, c);
                    double x = originX + c * cellSize + inset;
                    double y = originY + r * cellSize + inset;
                    double s = cellSize - 2 * inset;
                    if (!maze.open(cell)) {
                        g.setColor(WALL);
                        g.fill(new RoundRectangle2D.Double(x, y, s, s, s * 0.28, s * 0.28));
                        g.setColor(WALL_LIGHT);
                        g.fill(new RoundRectangle2D.Double(x + s * 0.1, y + s * 0.08, s * 0.8, s * 0.22, s * 0.2, s * 0.2));
                    } else if (trail.contains(cell)) {
                        g.setColor(new Color(TRAIL.getRed(), TRAIL.getGreen(), TRAIL.getBlue(), 55));
                        g.fill(new Ellipse2D.Double(x + s * 0.3, y + s * 0.3, s * 0.4, s * 0.4));
                    }
                }
            }

            // start ring and exit star
            Cell st = maze.start();
            g.setColor(new Color(PLAYER.getRed(), PLAYER.getGreen(), PLAYER.getBlue(), 120));
            g.setStroke(new BasicStroke((float) (cellSize * 0.06)));
            double sr = cellSize * 0.34;
            g.draw(new Ellipse2D.Double(cx(st.col()) - sr, cy(st.row()) - sr, sr * 2, sr * 2));

            Cell ex = maze.exit();
            double ecx = cx(ex.col());
            double ecy = cy(ex.row());
            double glow = cellSize * (0.55 + 0.12 * pulse);
            g.setPaint(new RadialGradientPaint((float) ecx, (float) ecy, (float) glow,
                    new float[] {0f, 1f}, new Color[] {new Color(6, 214, 160, 150), new Color(6, 214, 160, 0)}));
            g.fill(new Ellipse2D.Double(ecx - glow, ecy - glow, glow * 2, glow * 2));
            g.setColor(EXIT);
            g.fill(star(ecx, ecy, cellSize * 0.34, cellSize * 0.15));

            // hint marker: pulsing glow with an arrow toward the suggested square
            if (hint != null) {
                double hx = cx(hint.col());
                double hy = cy(hint.row());
                double radius = cellSize * (0.30 + 0.08 * pulse);
                g.setPaint(new RadialGradientPaint((float) hx, (float) hy, (float) (radius * 1.8),
                        new float[] {0f, 1f}, new Color[] {new Color(255, 183, 3, 170), new Color(255, 183, 3, 0)}));
                g.fill(new Ellipse2D.Double(hx - radius * 1.8, hy - radius * 1.8, radius * 3.6, radius * 3.6));
                g.setColor(HINT);
                g.fill(new Ellipse2D.Double(hx - radius, hy - radius, radius * 2, radius * 2));
                Cell here = game.player();
                double angle = Math.atan2(hint.row() - here.row(), hint.col() - here.col());
                Graphics2D a = (Graphics2D) g.create();
                a.translate(hx, hy);
                a.rotate(angle);
                Path2D arrow = new Path2D.Double();
                arrow.moveTo(radius * 0.7, 0);
                arrow.lineTo(-radius * 0.4, -radius * 0.55);
                arrow.lineTo(-radius * 0.4, radius * 0.55);
                arrow.closePath();
                a.setColor(new Color(0x2b2000));
                a.fill(arrow);
                a.dispose();
            }

            // player
            double px = originX + (ax + 0.5 + nudgeX) * cellSize;
            double py = originY + (ay + 0.5 + nudgeY) * cellSize;
            double pr = cellSize * 0.34;
            g.setColor(new Color(0, 0, 0, 70));
            g.fill(new Ellipse2D.Double(px - pr, py - pr + pr * 0.35, pr * 2, pr * 2));
            if (skin >= 0) {
                double photoR = pr * 1.2;                      // photo avatars are a little larger
                int size = Math.max(8, (int) Math.round(photoR * 2));
                Shape circle = new Ellipse2D.Double(px - photoR, py - photoR, photoR * 2, photoR * 2);
                Shape oldClip = g.getClip();
                g.setClip(circle);
                g.drawImage(skinImage(size), (int) Math.round(px - photoR), (int) Math.round(py - photoR), null);
                g.setClip(oldClip);
                g.setColor(PLAYER);
                g.setStroke(new BasicStroke((float) Math.max(2, cellSize * 0.07)));
                g.draw(circle);
            } else {
                g.setPaint(new RadialGradientPaint((float) (px - pr * 0.3), (float) (py - pr * 0.35), (float) (pr * 1.3),
                        new float[] {0f, 1f}, new Color[] {new Color(0xbdf0ff), PLAYER}));
                g.fill(new Ellipse2D.Double(px - pr, py - pr, pr * 2, pr * 2));
                double len = Math.hypot(faceX, faceY);
                double dx = faceX / len;
                double dy = faceY / len;
                for (int side = -1; side <= 1; side += 2) {
                    double ex1 = px + dx * pr * 0.35 + -dy * side * pr * 0.38;
                    double ey1 = py + dy * pr * 0.35 + dx * side * pr * 0.38;
                    g.setColor(Color.WHITE);
                    g.fill(new Ellipse2D.Double(ex1 - pr * 0.24, ey1 - pr * 0.24, pr * 0.48, pr * 0.48));
                    g.setColor(new Color(0x10142a));
                    g.fill(new Ellipse2D.Double(ex1 + dx * pr * 0.08 - pr * 0.12, ey1 + dy * pr * 0.08 - pr * 0.12, pr * 0.24, pr * 0.24));
                }
            }

            // confetti
            for (Particle p : particles) {
                Graphics2D c = (Graphics2D) g.create();
                c.translate(p.x, p.y);
                c.rotate(p.rotation);
                c.setColor(new Color(p.color.getRed(), p.color.getGreen(), p.color.getBlue(), Math.max(0, Math.min(255, (int) (p.life * 255)))));
                c.fillRect(-4, -2, 8, 4);
                c.dispose();
            }

            if (wonAt != 0) paintVictory(g);
            g.dispose();
        }

        private double cx(int index) { return originX + (index + 0.5) * cellSize; }

        private double cy(int index) { return originY + (index + 0.5) * cellSize; }

        private void paintVictory(Graphics2D g) {
            double age = (System.nanoTime() - wonAt) / 1e9;
            double ease = Math.min(1, age / 0.5);
            ease = 1 - Math.pow(1 - ease, 3);
            double w = Math.min(getWidth() * 0.78, 360) * ease;
            double h = 150 * ease;
            double x = (getWidth() - w) / 2;
            double y = (getHeight() - h) / 2;
            g.setColor(new Color(12, 16, 40, (int) (225 * ease)));
            g.fill(new RoundRectangle2D.Double(x, y, w, h, 26, 26));
            if (ease < 1) return;
            g.setColor(TEXT);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
            center(g, "You escaped!", getWidth() / 2.0, y + 42);
            int stars = stars();
            for (int i = 0; i < 3; i++) {
                double sx = getWidth() / 2.0 + (i - 1) * 46;
                double sy = y + 78;
                g.setColor(i < stars ? HINT : new Color(0x39406b));
                g.fill(star(sx, sy, 18, 8));
            }
            g.setColor(MUTED);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            center(g, game.moves() + " moves" + (shortest > 0 ? " · shortest " + shortest : "") + " · " + elapsed(),
                    getWidth() / 2.0, y + 118);
        }

        private void center(Graphics2D g, String text, double cx, double baseline) {
            FontMetrics fm = g.getFontMetrics();
            g.drawString(text, (float) (cx - fm.stringWidth(text) / 2.0), (float) baseline);
        }
    }

    /** Small rounded card showing one number in the header. */
    private static final class Stat extends JPanel {
        private final JLabel value = new JLabel("-", SwingConstants.CENTER);

        Stat(String title) {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(new EmptyBorder(6, 8, 6, 8));
            JLabel caption = new JLabel(title, SwingConstants.CENTER);
            caption.setForeground(MUTED);
            caption.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            value.setForeground(TEXT);
            value.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
            add(caption, BorderLayout.NORTH);
            add(value, BorderLayout.CENTER);
        }

        void set(String text) { if (!text.equals(value.getText())) value.setText(text); }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            hints(g);
            g.setColor(new Color(255, 255, 255, 18));
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
            g.dispose();
        }
    }

    /** Flat rounded button with hover and pressed colours. */
    private static final class FlatButton extends JButton {
        private final Color base;
        private boolean hover;

        FlatButton(Action a, Color base) {
            super(a);
            this.base = base;
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(false);               // keep arrow keys on the window bindings
            setForeground(Color.WHITE);
            setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            setBorder(new EmptyBorder(9, 16, 9, 16));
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
            Color c = getModel().isPressed() ? base.darker() : hover ? base.brighter() : base;
            g.setColor(c);
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
            g.dispose();
            super.paintComponent(g0);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Maze Escape | ES234317");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.add(new MazeApp(new GameState(DEMO, new BfsFinder())));
            frame.pack();
            frame.setMinimumSize(new Dimension(560, 560));
            frame.setLocationByPlatform(true);
            frame.setVisible(true);
        });
    }
}
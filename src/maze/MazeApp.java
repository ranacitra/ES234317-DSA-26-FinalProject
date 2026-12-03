package maze;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/**
 * OTW Beli Dimsum Keju: tampilan Swing untuk Maze Escape.
 * Logika game (Maze, GameState, BfsFinder) tidak disentuh; class ini hanya
 * membaca state lalu menggambar, memutar animasi, dan memainkan suara.
 */
public final class MazeApp extends JPanel {
    static final Maze DEMO = new Maze("S..#...", ".#.#.#.", "...#.#.", ".#...#E", ".......");

    private static final String TITLE = "OTW Beli Dimsum Keju";
    private static final Color CREAM = new Color(0xFFF4E0);
    private static final Color BROWN = new Color(0x4A2C0A);

    private final GameState game;
    private final Board board;
    private final JLabel message = new JLabel();
    // Foto opsional. Kalau file tidak ada, game memakai gambar cadangan buatan kode.
    private final BufferedImage meImg = loadImage("assets/me.png", "assets/me.jpg");
    private final BufferedImage dimsumImg = loadImage("assets/dimsum.png", "assets/dimsum.jpg");
    private final BufferedImage wallImg = loadImage("assets/wall.png", "assets/wall.jpg");
    private final BufferedImage bgImg = loadImage("assets/background.png", "assets/background.jpg");
    private final List<Piece> confetti = new ArrayList<>();
    private final Random rnd = new Random();
    private Cell hint;
    private double drawR, drawC, tick; // posisi gambar (halus) dan waktu animasi
    private int shake;                 // sisa frame getar saat menabrak
    private double popup;              // 0..1, animasi muncul pop up kemenangan
    private boolean popupClosed;       // pemain menutup pop up dengan klik
    private BufferedImage paving;      // cache background paving block

    public MazeApp(GameState game) {
        super(new BorderLayout(8, 8));
        this.game = game;
        this.board = new Board();
        setBackground(CREAM);
        setBorder(new EmptyBorder(12, 12, 12, 12));
        snapToPlayer();

        JLabel title = new JLabel(TITLE, SwingConstants.CENTER);
        title.setFont(new Font(Font.SERIF, Font.BOLD, 26));
        title.setForeground(BROWN);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
        bar.setOpaque(false);
        direction(bar, "Atas", "UP", -1, 0);
        direction(bar, "Bawah", "DOWN", 1, 0);
        direction(bar, "Kiri", "LEFT", 0, -1);
        direction(bar, "Kanan", "RIGHT", 0, 1);
        JButton ask = styled(new JButton("Hint"));
        ask.addActionListener(e -> showHint());
        bar.add(ask);
        JButton reset = styled(new JButton("Restart"));
        reset.addActionListener(e -> {
            game.reset();
            hint = null;
            confetti.clear();
            shake = 0;
            popup = 0;
            popupClosed = false;
            snapToPlayer();
            draw("Mulai lagi! Ayo cari dimsum keju.");
        });
        bar.add(reset);
        JCheckBox mute = new JCheckBox("Mute");
        mute.setOpaque(false);
        mute.setFocusable(false);
        mute.addActionListener(e -> Sfx.muted = mute.isSelected());
        bar.add(mute);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title, BorderLayout.NORTH);
        top.add(bar, BorderLayout.CENTER);

        message.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        message.setForeground(BROWN);
        add(top, BorderLayout.NORTH);
        add(board, BorderLayout.CENTER);
        add(message, BorderLayout.SOUTH);
        board.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { if (popup > 0.3) popupClosed = true; }
        });

        new Timer(16, e -> step()).start();
        draw("Ayo cari dimsum keju! Pakai tombol panah atau tombol di atas.");
    }

    // ---------------------------------------------------------------- input

    private void direction(JPanel bar, String label, String key, int dr, int dc) {
        Action action = new AbstractAction(label) {
            public void actionPerformed(ActionEvent event) {
                if (game.won()) { draw("Dimsum sudah didapat. Restart untuk main lagi."); return; }
                boolean moved = game.move(dr, dc);
                if (moved) { hint = null; Sfx.step(); } else { shake = 12; Sfx.bump(); }
                if (game.won()) {
                    spawnConfetti();
                    Sfx.win();
                    draw("Dimsum keju didapat dalam " + game.moves() + " langkah!");
                } else {
                    draw(moved ? "Gas terus, dimsumnya menunggu!" : "Aduh, es teh! Kan mau cut sugar :(");
                }
            }
        };
        bar.add(styled(new JButton(action)));
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, action);
    }

    private void showHint() {
        if (game.won()) { draw("Sudah sampai di dimsum!"); return; }
        try {
            List<Cell> route = game.route();
            hint = route.size() > 1 ? route.get(1) : null;
            if (hint == null) {
                draw("Rute ke dimsum tidak ada.");
            } else {
                Sfx.hint();
                draw("Lewat sini ya, dimsumnya udah dekat (" + (route.size() - 1) + " langkah lagi).");
            }
        } catch (UnsupportedOperationException unfinished) {
            draw(unfinished.getMessage());
        }
    }

    private void draw(String feedback) {
        message.setText("Langkah " + game.moves() + "   |   " + feedback);
        board.repaint();
    }

    // ------------------------------------------------------------ animation

    private void snapToPlayer() {
        Cell p = game.player();
        drawR = p.row();
        drawC = p.col();
    }

    private void step() {
        tick += 0.1;
        Cell p = game.player();
        drawR += (p.row() - drawR) * 0.25; // easing: tiap frame mendekat 25%
        drawC += (p.col() - drawC) * 0.25;
        if (Math.abs(p.row() - drawR) < 0.002) drawR = p.row();
        if (Math.abs(p.col() - drawC) < 0.002) drawC = p.col();
        if (shake > 0) shake--;
        if (game.won() && Math.hypot(p.row() - drawR, p.col() - drawC) < 0.05) {
            popup = Math.min(1, popup + 0.06); // pop up muncul setelah pemain tiba di exit
        } else {
            popup = 0;
            if (!game.won()) popupClosed = false;
        }
        for (Piece c : confetti) {
            c.vy += 0.03;
            c.x += c.vx;
            c.y += c.vy;
        }
        confetti.removeIf(c -> c.y > board.getHeight() + 10);
        board.repaint();
    }

    private void spawnConfetti() {
        Color[] palette = { new Color(0xFFD54F), new Color(0xF59E0B), new Color(0xFFF3C4),
                            new Color(0x66BB6A), new Color(0xEF6C00) };
        int w = Math.max(board.getWidth(), 1);
        for (int i = 0; i < 70; i++) {
            confetti.add(new Piece(rnd.nextDouble() * w, -rnd.nextDouble() * 120,
                    (rnd.nextDouble() - 0.5) * 2, 1 + rnd.nextDouble() * 2.5,
                    palette[rnd.nextInt(palette.length)], 4 + rnd.nextInt(5)));
        }
    }

    private static final class Piece {
        double x, y, vx, vy;
        final Color color;
        final int size;
        Piece(double x, double y, double vx, double vy, Color color, int size) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.color = color; this.size = size;
        }
    }

    // ------------------------------------------------------------- the board

    private final class Board extends JPanel {
        Board() {
            Maze m = game.maze();
            setPreferredSize(new Dimension(m.width() * 58, m.height() * 58));
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);

            if (paving == null || paving.getWidth() != w || paving.getHeight() != h) paving = makePaving(w, h);
            g.drawImage(paving, 0, 0, null);

            Maze maze = game.maze();
            int s = Math.min(w / maze.width(), h / maze.height());
            int ox = (w - s * maze.width()) / 2, oy = (h - s * maze.height()) / 2;

            for (int r = 0; r < maze.height(); r++) {
                for (int c = 0; c < maze.width(); c++) {
                    Cell p = new Cell(r, c);
                    int x = ox + c * s, y = oy + r * s;
                    if (!maze.open(p)) drawHedge(g, x, y, s);
                    else if (p.equals(maze.start())) drawStart(g, x, y, s);
                }
            }
            Cell exit = maze.exit();
            drawExit(g, ox + exit.col() * s, oy + exit.row() * s, s);
            if (hint != null) drawHint(g, ox + hint.col() * s, oy + hint.row() * s, s);
            drawPlayer(g, ox, oy, s);

            for (Piece c : confetti) {
                g.setColor(c.color);
                g.fillRect((int) c.x, (int) c.y, c.size, c.size);
            }
            if (popup > 0 && !popupClosed) drawWinPopup(g, w, h);
            g.dispose();
        }
    }

    // ------------------------------------------------------------- drawing

    private BufferedImage makePaving(int w, int h) {
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = bi.createGraphics();
        if (bgImg != null) { // foto background: diperbesar memenuhi papan (bagian lebih dipotong)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            double sc = Math.max((double) w / bgImg.getWidth(), (double) h / bgImg.getHeight());
            int dw = (int) Math.ceil(bgImg.getWidth() * sc), dh = (int) Math.ceil(bgImg.getHeight() * sc);
            g.drawImage(bgImg, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
            g.setColor(new Color(0, 0, 0, 40)); // sedikit digelapkan supaya pemain dan hint tetap jelas
            g.fillRect(0, 0, w, h);
            g.dispose();
            return bi;
        }
        g.setColor(new Color(0x80807C)); // warna nat antar paving
        g.fillRect(0, 0, w, h);
        Random pr = new Random(7);       // seed tetap, pola tidak berubah tiap repaint
        int bw = 30, bh = 15;
        for (int row = 0; row * bh < h; row++) {
            int off = (row % 2 == 0) ? 0 : bw / 2;
            for (int x = -bw; x < w + bw; x += bw) {
                int v = 150 + pr.nextInt(30);
                g.setColor(new Color(v, v, v - 4));
                g.fillRect(x + off + 1, row * bh + 1, bw - 2, bh - 2);
            }
        }
        g.dispose();
        return bi;
    }

    /** Foto penghalang. PNG transparan digambar utuh; foto biasa dipotong persegi dengan sudut membulat. */
    private boolean drawWallPhoto(Graphics2D g, int x, int y, int s) {
        if (wallImg == null) return false;
        int pad = 2, d = s - 2 * pad;
        int iw = wallImg.getWidth(), ih = wallImg.getHeight();
        Shape old = g.getClip();
        if (wallImg.getColorModel().hasAlpha()) {
            double sc = Math.min((double) d / iw, (double) d / ih);
            int dw = (int) (iw * sc), dh = (int) (ih * sc);
            g.drawImage(wallImg, x + pad + (d - dw) / 2, y + pad + (d - dh) / 2, dw, dh, null);
        } else {
            int side = Math.min(iw, ih), sx = (iw - side) / 2, sy = (ih - side) / 2;
            g.setClip(new RoundRectangle2D.Double(x + pad, y + pad, d, d, 14, 14));
            g.drawImage(wallImg, x + pad, y + pad, x + pad + d, y + pad + d, sx, sy, sx + side, sy + side, null);
            g.setClip(old);
            g.setColor(new Color(0, 0, 0, 110));
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(x + pad, y + pad, d - 1, d - 1, 14, 14);
        }
        g.setClip(old);
        return true;
    }

    private void drawHedge(Graphics2D g, int x, int y, int s) {
        if (drawWallPhoto(g, x, y, s)) return;
        g.setColor(new Color(0x2E7D32));
        g.fillRoundRect(x + 2, y + 2, s - 4, s - 4, 16, 16);
        g.setColor(new Color(0x43A047));
        g.fillOval(x + 6, y + 6, s / 2, s / 2);
        g.fillOval(x + s / 2 - 2, y + s / 2 - 2, s / 2 - 2, s / 2 - 2);
        g.setColor(new Color(0x66BB6A));
        g.fillOval(x + s / 2, y + 8, s / 6, s / 6);
        g.setColor(new Color(0x1B5E20));
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(x + 2, y + 2, s - 4, s - 4, 16, 16);
    }

    private void drawStart(Graphics2D g, int x, int y, int s) {
        g.setColor(new Color(255, 255, 255, 110));
        g.fillRoundRect(x + 4, y + 4, s - 8, s - 8, 12, 12);
        g.setColor(BROWN);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(11, s / 5)));
        FontMetrics fm = g.getFontMetrics();
        g.drawString("START", x + (s - fm.stringWidth("START")) / 2, y + (s + fm.getAscent()) / 2 - 3);
    }

    private void drawExit(Graphics2D g, int x, int y, int s) {
        int pad = 4, d = s - 2 * pad, ix = x + pad, iy = y + pad;
        int glow = 90 + (int) (50 * Math.sin(tick));
        g.setColor(new Color(255, 200, 40, glow));
        g.fillOval(ix - 4, iy - 4, d + 8, d + 8);
        if (!drawPhoto(g, dimsumImg, ix, iy, d, new Color(0xF59E0B))) drawDumpling(g, ix, iy, d);
        for (int i = 0; i < 3; i++) { // uap di atas dimsum
            double a = (tick * 0.25 + i * 0.9) % 2.5;
            int alpha = (int) Math.max(0, 150 - a * 60);
            int sx = (int) (x + s / 3 + i * s / 6 + Math.sin(a * 3 + i) * 3);
            int sy = (int) (y + 4 - a * 6);
            g.setColor(new Color(255, 255, 255, alpha));
            g.fillOval(sx, sy, 8, 8);
        }
    }

    /** Dimsum goreng keju buatan kode, dipakai kalau foto dimsum belum ada. */
    private void drawDumpling(Graphics2D g, int ix, int iy, int d) {
        g.setColor(new Color(0xE9A23B));
        g.fillOval(ix, iy + d / 6, d, d * 2 / 3);
        g.setColor(new Color(0xFFD54F));
        g.fillOval(ix + d / 6, iy + d / 4, d * 2 / 3, d / 3);
        g.setColor(new Color(0xB36B12));
        g.setStroke(new BasicStroke(2f));
        g.drawOval(ix, iy + d / 6, d, d * 2 / 3);
        for (int i = 0; i < 3; i++) g.drawLine(ix + d / 3 + i * d / 6, iy + d / 5, ix + d / 3 + i * d / 6 + 2, iy + d / 3);
    }

    /** Pop up kemenangan: kartu dengan foto dimsum yang membesar dengan efek memantul. */
    private void drawWinPopup(Graphics2D g0, int w, int h) {
        double t = popup, c1 = 1.70158, c3 = c1 + 1;
        double sc = 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2); // easeOutBack
        g0.setColor(new Color(0, 0, 0, (int) (150 * t)));
        g0.fillRect(0, 0, w, h);

        int ch = (int) Math.min(h * 0.92, w * 0.7), cw = (int) (ch * 0.82);
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(w / 2.0, h / 2.0);
        g.scale(sc, sc);
        int x = -cw / 2, y = -ch / 2;
        g.setColor(new Color(0, 0, 0, 60));
        g.fillRoundRect(x + 4, y + 6, cw, ch, 28, 28);
        g.setColor(CREAM);
        g.fillRoundRect(x, y, cw, ch, 28, 28);
        g.setColor(new Color(0xF59E0B));
        g.setStroke(new BasicStroke(4f));
        g.drawRoundRect(x, y, cw, ch, 28, 28);

        int side = (int) (cw * 0.66), px = -side / 2, py = y + (int) (ch * 0.06);
        if (dimsumImg != null) {
            int iw = dimsumImg.getWidth(), ih = dimsumImg.getHeight(), sd = Math.min(iw, ih);
            int sx = (iw - sd) / 2, sy = (ih - sd) / 2;
            Shape old = g.getClip();
            g.setClip(new RoundRectangle2D.Double(px, py, side, side, 24, 24));
            g.drawImage(dimsumImg, px, py, px + side, py + side, sx, sy, sx + sd, sy + sd, null);
            g.setClip(old);
        } else {
            g.setColor(new Color(0xFFE8A3));
            g.fillRoundRect(px, py, side, side, 24, 24);
            drawDumpling(g, px + side / 8, py + side / 8, side * 3 / 4);
        }
        g.setColor(new Color(0xF59E0B));
        g.setStroke(new BasicStroke(3f));
        g.drawRoundRect(px, py, side, side, 24, 24);

        g.setColor(BROWN);
        int ty = py + side + (int) (ch * 0.11);
        g.setFont(new Font(Font.SERIF, Font.BOLD, Math.max(13, (int) (cw * 0.068))));
        drawCentered(g, "Dimsum keju didapat!", ty);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(12, (int) (cw * 0.07))));
        drawCentered(g, game.moves() + " langkah", ty + (int) (ch * 0.09));
        g.setColor(new Color(0x4A2C0A).brighter());
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(11, (int) (cw * 0.055))));
        drawCentered(g, "Klik untuk menutup", ty + (int) (ch * 0.17));
        g.dispose();
    }

    private static void drawCentered(Graphics2D g, String text, int baselineY) {
        g.drawString(text, -g.getFontMetrics().stringWidth(text) / 2, baselineY);
    }

    private void drawHint(Graphics2D g, int x, int y, int s) {
        int cx = x + s / 2, cy = y + s / 2;
        int r = (int) (s * 0.30 + 3 * Math.sin(tick * 2)); // berdenyut
        g.setColor(new Color(255, 140, 0, 215));
        g.fillOval(cx - r, cy - r, 2 * r, 2 * r);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(2f));
        g.drawOval(cx - r, cy - r, 2 * r, 2 * r);

        Cell p = game.player();
        double angle = Math.atan2(hint.row() - p.row(), hint.col() - p.col());
        double k = r * 0.6;
        Polygon arrow = new Polygon(
                new int[] { (int) -k, 0, 0, (int) k, 0, 0, (int) -k },
                new int[] { (int) (-k / 3), (int) (-k / 3), (int) (-k * 0.7), 0, (int) (k * 0.7), (int) (k / 3), (int) (k / 3) },
                7);
        AffineTransform old = g.getTransform();
        g.translate(cx, cy);
        g.rotate(angle);
        g.fillPolygon(arrow);
        g.setTransform(old);
    }

    private void drawPlayer(Graphics2D g, int ox, int oy, int s) {
        Cell p = game.player();
        double dist = Math.hypot(p.row() - drawR, p.col() - drawC);
        int hop = (int) (Math.sin(Math.min(dist, 1) * Math.PI) * 8); // loncat kecil saat bergerak
        int wobble = shake > 0 ? (int) (Math.sin(shake * 1.2) * 4) : 0;
        int pad = 4, d = s - 2 * pad;
        int ix = (int) (ox + drawC * s) + pad + wobble;
        int iy = (int) (oy + drawR * s) + pad - hop;

        g.setColor(new Color(0, 0, 0, 55)); // bayangan
        g.fillOval(ix + 3, iy + d - 6 + hop, d - 6, 10);
        if (!drawPhoto(g, meImg, ix, iy, d, Color.WHITE)) {
            g.setColor(new Color(0x2F80ED)); // gambar cadangan kalau foto belum ada
            g.fillOval(ix, iy, d, d);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(3f));
            g.drawOval(ix, iy, d, d);
            g.fillOval(ix + d / 3 - 3, iy + d / 3, 6, 6);
            g.fillOval(ix + 2 * d / 3 - 3, iy + d / 3, 6, 6);
            g.setStroke(new BasicStroke(2.5f));
            g.drawArc(ix + d / 4, iy + d / 3, d / 2, d / 3, 200, 140);
        }
    }

    /** Foto dipotong persegi di tengah, ditampilkan bulat dengan bingkai. False kalau foto belum ada. */
    private boolean drawPhoto(Graphics2D g, BufferedImage img, int ix, int iy, int d, Color ring) {
        if (img == null) return false;
        int w = img.getWidth(), h = img.getHeight(), side = Math.min(w, h);
        int sx = (w - side) / 2, sy = (h - side) / 2;
        Shape old = g.getClip();
        g.setClip(new Ellipse2D.Double(ix, iy, d, d));
        g.drawImage(img, ix, iy, ix + d, iy + d, sx, sy, sx + side, sy + side, null);
        g.setClip(old);
        g.setColor(ring);
        g.setStroke(new BasicStroke(3f));
        g.drawOval(ix, iy, d, d);
        return true;
    }

    // ------------------------------------------------------------- helpers

    private static BufferedImage loadImage(String... paths) {
        for (String path : paths) {
            File f = new File(path);
            if (!f.isFile()) continue;
            try {
                BufferedImage img = ImageIO.read(f);
                if (img != null) return img;
                System.err.println("Format tidak didukung (hanya PNG/JPG/GIF): " + f.getAbsolutePath());
            } catch (Exception e) {
                System.err.println("Gagal membaca " + f.getAbsolutePath() + ": " + e);
            }
        }
        System.err.println("Foto tidak ditemukan. Program dijalankan dari: "
                + new File("").getAbsolutePath() + ", mencari: " + String.join(", ", paths));
        return null;
    }

    private static JButton styled(JButton b) {
        b.setFocusable(false);
        b.setBackground(new Color(0xF59E0B));
        b.setForeground(BROWN);
        b.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x92400E), 2), new EmptyBorder(6, 12, 6, 12)));
        b.setContentAreaFilled(true);
        b.setOpaque(true);
        return b;
    }

    // --------------------------------------------------------------- sound

    /** Efek suara dibuat langsung dari kode (tanpa file audio). Kalau tidak ada perangkat audio, diabaikan. */
    private static final class Sfx {
        static volatile boolean muted;

        static void step() { tone(70, 520); }
        static void bump() { tone(130, 110); }
        static void hint() { tone(140, 880); }
        static void win() { tone(130, 523, 659, 784, 1047); }

        private static void tone(int ms, double... hz) {
            if (muted) return;
            Thread t = new Thread(() -> {
                try {
                    float rate = 22050f;
                    int n = (int) (rate * ms / 1000);
                    byte[] buf = new byte[n * 2 * hz.length];
                    for (int k = 0; k < hz.length; k++) {
                        for (int i = 0; i < n; i++) {
                            double env = 1.0 - (double) i / n; // fade out supaya tidak berbunyi "klik"
                            short v = (short) (Math.sin(2 * Math.PI * hz[k] * i / rate) * 0.3 * env * Short.MAX_VALUE);
                            int idx = (k * n + i) * 2;
                            buf[idx] = (byte) v;
                            buf[idx + 1] = (byte) (v >> 8);
                        }
                    }
                    AudioFormat fmt = new AudioFormat(rate, 16, 1, true, false);
                    try (SourceDataLine line = AudioSystem.getSourceDataLine(fmt)) {
                        line.open(fmt);
                        line.start();
                        line.write(buf, 0, buf.length);
                        line.drain();
                    }
                } catch (Exception ignored) { }
            });
            t.setDaemon(true);
            t.start();
        }
    }

    // ---------------------------------------------------------------- main

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
            } catch (Exception ignored) { }
            JFrame frame = new JFrame(TITLE);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.add(new MazeApp(new GameState(DEMO, new BfsFinder())));
            frame.pack();
            frame.setLocationByPlatform(true);
            frame.setVisible(true);
        });
    }
}
package maze;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The player's token: a form (shape) and an ink colour, painted like a sticker on the notebook.
 * Pure drawing and a little state; it knows nothing about the maze, so it can be reused for the
 * board and for the preview card in the header.
 */
final class Avatar {
    /** Each form also says where its eyes sit (forward, sideways, size, lift), in radius units. */
    enum Form {
        BALL("ball", 0.35, 0.38, 1.00, 0.00),
        BLOCK("block", 0.30, 0.40, 1.00, 0.00),
        ARROW("arrow", -0.15, 0.30, 0.80, 0.00),
        GEM("gem", 0.20, 0.30, 0.80, 0.00),
        STAR("star", 0.02, 0.24, 0.70, 0.00),
        GHOST("ghost", 0.25, 0.36, 0.95, 0.18);

        final String label;
        final double eyeForward, eyeSide, eyeScale, eyeLift;

        Form(String label, double eyeForward, double eyeSide, double eyeScale, double eyeLift) {
            this.label = label;
            this.eyeForward = eyeForward;
            this.eyeSide = eyeSide;
            this.eyeScale = eyeScale;
            this.eyeLift = eyeLift;
        }
    }

    static final Color[] COLOURS = {
        new Color(0x2546a8), new Color(0xd1362f), new Color(0x3d8b5a), new Color(0xe89a1c),
        new Color(0x7a4fb3), new Color(0x1c8c8c), new Color(0xe5677f), new Color(0x4a4a4a)
    };
    static final String[] COLOUR_NAMES = {
        "ink blue", "red pen", "moss", "marigold", "violet", "teal", "coral", "graphite"
    };

    private static final Color OUTLINE = new Color(0x1f2a44);
    private static final Color SHADOW = new Color(31, 42, 68, 70);

    private Form form = Form.BALL;
    private int colour;

    Form form() { return form; }
    Color colour() { return COLOURS[colour]; }
    String colourName() { return COLOUR_NAMES[colour]; }
    String describe() { return colourName() + " " + form.label; }

    void nextColour() { colour = (colour + 1) % COLOURS.length; }

    /** Advance to the next form. Returns false when it wrapped back to the first one. */
    boolean nextForm() {
        Form[] all = Form.values();
        int next = form.ordinal() + 1;
        form = all[next % all.length];
        return next < all.length;
    }

    /** Paint centred at (cx, cy) with radius r, looking toward (fx, fy). time drives idle motion. */
    void paint(Graphics2D g0, double cx, double cy, double r, int fx, int fy, double time) {
        Graphics2D g = (Graphics2D) g0.create();
        double len = Math.hypot(fx, fy);
        double dx = len == 0 ? 1 : fx / len;
        double dy = len == 0 ? 0 : fy / len;
        double bob = form == Form.GHOST ? Math.sin(time * 4) * r * 0.08 : 0;
        double y = cy + bob;

        Shape body = body(cx, y, r, dx, dy, time);
        g.setColor(SHADOW);
        g.fill(AffineTransform.getTranslateInstance(r * 0.14, r * 0.18).createTransformedShape(body));
        g.setColor(colour());
        g.fill(body);

        Graphics2D gloss = (Graphics2D) g.create();       // a soft highlight, clipped to the body
        gloss.clip(body);
        gloss.setColor(new Color(255, 255, 255, 85));
        gloss.fill(new Ellipse2D.Double(cx - r * 0.78, y - r * 0.98, r * 0.95, r * 0.55));
        gloss.dispose();

        g.setColor(OUTLINE);
        g.setStroke(new BasicStroke((float) Math.max(1.6, r * 0.13), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(body);
        eyes(g, cx, y - form.eyeLift * r, r, dx, dy);
        g.dispose();
    }

    private Shape body(double cx, double cy, double r, double dx, double dy, double time) {
        AffineTransform at = new AffineTransform();
        at.translate(cx, cy);
        at.scale(r, r);
        Shape unit;
        switch (form) {
            case BLOCK -> unit = new RoundRectangle2D.Double(-0.88, -0.88, 1.76, 1.76, 0.7, 0.7);
            case ARROW -> {
                at.rotate(Math.atan2(dy, dx));               // the dart points where you walk
                Path2D p = new Path2D.Double();
                p.moveTo(1.08, 0);
                p.lineTo(-0.78, -0.92);
                p.quadTo(-0.55, 0, -0.78, 0.92);
                p.closePath();
                unit = p;
            }
            case GEM -> {
                Path2D p = new Path2D.Double();
                p.moveTo(0, -1.08);
                p.lineTo(0.95, -0.2);
                p.lineTo(0, 1.05);
                p.lineTo(-0.95, -0.2);
                p.closePath();
                unit = p;
            }
            case STAR -> {
                at.rotate(Math.sin(time * 2.2) * 0.10);
                unit = star(1.12, 0.52);
            }
            case GHOST -> unit = ghost(time);
            default -> unit = new Ellipse2D.Double(-1, -1, 2, 2);
        }
        return at.createTransformedShape(unit);
    }

    private static Path2D star(double outer, double inner) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double rad = i % 2 == 0 ? outer : inner;
            if (i == 0) p.moveTo(Math.cos(a) * rad, Math.sin(a) * rad);
            else p.lineTo(Math.cos(a) * rad, Math.sin(a) * rad);
        }
        p.closePath();
        return p;
    }

    private static Path2D ghost(double time) {
        double w = Math.sin(time * 6) * 0.08;                // the hem ripples
        Path2D p = new Path2D.Double();
        p.moveTo(-0.9, 0.0);
        p.curveTo(-0.9, -1.25, 0.9, -1.25, 0.9, 0.0);
        p.lineTo(0.9, 0.95);
        p.quadTo(0.6, 0.55 + w, 0.3, 0.95);
        p.quadTo(0.0, 0.55 - w, -0.3, 0.95);
        p.quadTo(-0.6, 0.55 + w, -0.9, 0.95);
        p.closePath();
        return p;
    }

    private void eyes(Graphics2D g, double cx, double cy, double r, double dx, double dy) {
        double s = form.eyeScale;
        double bx = cx + dx * r * form.eyeForward;
        double by = cy + dy * r * form.eyeForward;
        g.setStroke(new BasicStroke((float) Math.max(1, r * 0.05)));
        for (int side = -1; side <= 1; side += 2) {
            double ex = bx - dy * side * r * form.eyeSide;
            double ey = by + dx * side * r * form.eyeSide;
            double er = r * 0.24 * s;
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(ex - er, ey - er, er * 2, er * 2));
            g.setColor(OUTLINE);
            g.draw(new Ellipse2D.Double(ex - er, ey - er, er * 2, er * 2));
            double pr = r * 0.12 * s;
            double px = ex + dx * r * 0.08 * s;
            double py = ey + dy * r * 0.08 * s;
            g.fill(new Ellipse2D.Double(px - pr, py - pr, pr * 2, pr * 2));
        }
    }
}

package ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * Bộ icon vector vẽ trực tiếp bằng Java2D (sắc nét ở mọi DPI, không bao giờ lỗi ký tự □).
 */
public final class Icons {
    private Icons() {
    }

    @FunctionalInterface
    private interface Painter {
        void paint(Graphics2D g2, int s);
    }

    private static Icon vector(int size, Color color, Painter painter) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.translate(x, y);
                g2.setColor(color);
                painter.paint(g2, size);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    /** Biểu tượng logo ChatNest (hình bo tròn gradient Indigo-Blue cùng bong bóng trò chuyện). */
    public static Icon brandLogo(int size) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(x, y);

                int arc = Math.max(8, (int) (size * 0.28));
                GradientPaint gp = new GradientPaint(0, 0, Theme.PRIMARY, size, size, Theme.PRIMARY_BLUE);
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, size, size, arc, arc);

                // Bong bóng trò chuyện trắng bên trong
                double pad = size * 0.22;
                double w = size - pad * 2;
                double h = w * 0.80;
                double bx = pad;
                double by = size * 0.21;
                g2.setColor(Color.WHITE);
                g2.fill(new RoundRectangle2D.Double(bx, by, w, h, h * 0.45, h * 0.45));

                Path2D tail = new Path2D.Double();
                tail.moveTo(bx + w * 0.22, by + h - 1);
                tail.lineTo(bx + w * 0.14, by + h + size * 0.14);
                tail.lineTo(bx + w * 0.42, by + h - 1);
                tail.closePath();
                g2.fill(tail);

                // 3 chấm tin nhắn màu Indigo
                g2.setColor(Theme.PRIMARY);
                double dotR = Math.max(1.6, size * 0.055);
                double cy = by + h * 0.5;
                for (int i = -1; i <= 1; i++) {
                    double cx = size * 0.5 + i * (dotR * 3.1);
                    g2.fill(new Ellipse2D.Double(cx - dotR, cy - dotR, dotR * 2, dotR * 2));
                }

                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    public static Icon send(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            Path2D p = new Path2D.Double();
            p.moveTo(s * 0.12, s * 0.18);
            p.lineTo(s * 0.90, s * 0.50);
            p.lineTo(s * 0.12, s * 0.82);
            p.lineTo(s * 0.26, s * 0.54);
            p.lineTo(s * 0.60, s * 0.50);
            p.lineTo(s * 0.26, s * 0.46);
            p.closePath();
            g2.fill(p);
        });
    }

    public static Icon paperclip(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.6f, s * 0.095f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Double();
            p.moveTo(s * 0.72, s * 0.32);
            p.lineTo(s * 0.36, s * 0.68);
            p.curveTo(s * 0.26, s * 0.78, s * 0.42, s * 0.92, s * 0.52, s * 0.82);
            p.lineTo(s * 0.84, s * 0.50);
            p.curveTo(s * 0.96, s * 0.36, s * 0.74, s * 0.14, s * 0.60, s * 0.26);
            p.lineTo(s * 0.22, s * 0.64);
            p.curveTo(s * 0.10, s * 0.78, s * 0.32, s * 0.98, s * 0.46, s * 0.86);
            g2.draw(p);
        });
    }

    public static Icon microphone(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            float stroke = Math.max(1.6f, s * 0.095f);
            g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double mw = s * 0.30;
            double mh = s * 0.44;
            g2.draw(new RoundRectangle2D.Double((s - mw) / 2.0, s * 0.14, mw, mh, mw, mw));
            g2.draw(new Arc2D.Double(s * 0.22, s * 0.32, s * 0.56, s * 0.40, 180, 180, Arc2D.OPEN));
            g2.draw(new Line2D.Double(s * 0.50, s * 0.72, s * 0.50, s * 0.88));
            g2.draw(new Line2D.Double(s * 0.34, s * 0.88, s * 0.66, s * 0.88));
        });
    }

    public static Icon image(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.09f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new RoundRectangle2D.Double(s * 0.12, s * 0.18, s * 0.76, s * 0.64, s * 0.14, s * 0.14));
            g2.fill(new Ellipse2D.Double(s * 0.26, s * 0.30, s * 0.14, s * 0.14));
            Path2D m = new Path2D.Double();
            m.moveTo(s * 0.16, s * 0.76);
            m.lineTo(s * 0.42, s * 0.52);
            m.lineTo(s * 0.58, s * 0.66);
            m.lineTo(s * 0.70, s * 0.55);
            m.lineTo(s * 0.85, s * 0.76);
            g2.draw(m);
        });
    }

    public static Icon video(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.09f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new RoundRectangle2D.Double(s * 0.10, s * 0.24, s * 0.54, s * 0.52, s * 0.14, s * 0.14));
            Path2D lens = new Path2D.Double();
            lens.moveTo(s * 0.64, s * 0.42);
            lens.lineTo(s * 0.90, s * 0.28);
            lens.lineTo(s * 0.90, s * 0.72);
            lens.lineTo(s * 0.64, s * 0.58);
            lens.closePath();
            g2.draw(lens);
        });
    }

    public static Icon fileDoc(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.09f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Double();
            p.moveTo(s * 0.22, s * 0.12);
            p.lineTo(s * 0.60, s * 0.12);
            p.lineTo(s * 0.78, s * 0.30);
            p.lineTo(s * 0.78, s * 0.88);
            p.lineTo(s * 0.22, s * 0.88);
            p.closePath();
            g2.draw(p);
            g2.draw(new Line2D.Double(s * 0.60, s * 0.12, s * 0.60, s * 0.30));
            g2.draw(new Line2D.Double(s * 0.60, s * 0.30, s * 0.78, s * 0.30));
            g2.draw(new Line2D.Double(s * 0.34, s * 0.50, s * 0.66, s * 0.50));
            g2.draw(new Line2D.Double(s * 0.34, s * 0.66, s * 0.58, s * 0.66));
        });
    }

    public static Icon download(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.10f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Line2D.Double(s * 0.50, s * 0.16, s * 0.50, s * 0.66));
            Path2D arrow = new Path2D.Double();
            arrow.moveTo(s * 0.30, s * 0.48);
            arrow.lineTo(s * 0.50, s * 0.68);
            arrow.lineTo(s * 0.70, s * 0.48);
            g2.draw(arrow);
            Path2D tray = new Path2D.Double();
            tray.moveTo(s * 0.18, s * 0.72);
            tray.lineTo(s * 0.18, s * 0.86);
            tray.lineTo(s * 0.82, s * 0.86);
            tray.lineTo(s * 0.82, s * 0.72);
            g2.draw(tray);
        });
    }

    public static Icon play(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            Path2D p = new Path2D.Double();
            p.moveTo(s * 0.28, s * 0.18);
            p.lineTo(s * 0.82, s * 0.50);
            p.lineTo(s * 0.28, s * 0.82);
            p.closePath();
            g2.fill(p);
        });
    }

    public static Icon pause(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.fill(new RoundRectangle2D.Double(s * 0.24, s * 0.18, s * 0.18, s * 0.64, 3, 3));
            g2.fill(new RoundRectangle2D.Double(s * 0.58, s * 0.18, s * 0.18, s * 0.64, 3, 3));
        });
    }

    public static Icon stopSquare(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.fill(new RoundRectangle2D.Double(s * 0.22, s * 0.22, s * 0.56, s * 0.56, 3, 3));
        });
    }

    public static Icon user(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.095f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Ellipse2D.Double(s * 0.32, s * 0.14, s * 0.36, s * 0.36));
            g2.draw(new Arc2D.Double(s * 0.16, s * 0.56, s * 0.68, s * 0.52, 0, 180, Arc2D.OPEN));
        });
    }

    public static Icon users(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.4f, s * 0.09f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Ellipse2D.Double(s * 0.22, s * 0.18, s * 0.30, s * 0.30));
            g2.draw(new Arc2D.Double(s * 0.08, s * 0.56, s * 0.58, s * 0.44, 0, 180, Arc2D.OPEN));
            g2.draw(new Ellipse2D.Double(s * 0.56, s * 0.24, s * 0.24, s * 0.24));
            g2.draw(new Arc2D.Double(s * 0.54, s * 0.58, s * 0.38, s * 0.36, 0, 140, Arc2D.OPEN));
        });
    }

    public static Icon key(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.095f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Ellipse2D.Double(s * 0.14, s * 0.32, s * 0.34, s * 0.34));
            g2.draw(new Line2D.Double(s * 0.48, s * 0.49, s * 0.88, s * 0.49));
            g2.draw(new Line2D.Double(s * 0.72, s * 0.49, s * 0.72, s * 0.66));
            g2.draw(new Line2D.Double(s * 0.86, s * 0.49, s * 0.86, s * 0.62));
        });
    }

    public static Icon logout(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.095f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D door = new Path2D.Double();
            door.moveTo(s * 0.46, s * 0.16);
            door.lineTo(s * 0.20, s * 0.16);
            door.lineTo(s * 0.20, s * 0.84);
            door.lineTo(s * 0.46, s * 0.84);
            g2.draw(door);
            g2.draw(new Line2D.Double(s * 0.44, s * 0.50, s * 0.86, s * 0.50));
            Path2D arrow = new Path2D.Double();
            arrow.moveTo(s * 0.68, s * 0.32);
            arrow.lineTo(s * 0.86, s * 0.50);
            arrow.lineTo(s * 0.68, s * 0.68);
            g2.draw(arrow);
        });
    }

    public static Icon plus(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.6f, s * 0.11f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Line2D.Double(s * 0.50, s * 0.20, s * 0.50, s * 0.80));
            g2.draw(new Line2D.Double(s * 0.20, s * 0.50, s * 0.80, s * 0.50));
        });
    }

    public static Icon close(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.6f, s * 0.12f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Line2D.Double(s * 0.24, s * 0.24, s * 0.76, s * 0.76));
            g2.draw(new Line2D.Double(s * 0.76, s * 0.24, s * 0.24, s * 0.76));
        });
    }

    public static Icon search(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.10f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Ellipse2D.Double(s * 0.16, s * 0.16, s * 0.50, s * 0.50));
            g2.draw(new Line2D.Double(s * 0.60, s * 0.60, s * 0.84, s * 0.84));
        });
    }

    public static Icon chatBubble(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.085f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new RoundRectangle2D.Double(s * 0.12, s * 0.16, s * 0.76, s * 0.56, s * 0.22, s * 0.22));
            Path2D tail = new Path2D.Double();
            tail.moveTo(s * 0.28, s * 0.72);
            tail.lineTo(s * 0.22, s * 0.88);
            tail.lineTo(s * 0.46, s * 0.72);
            g2.draw(tail);
        });
    }

    public static Icon zoomIn(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.10f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Ellipse2D.Double(s * 0.14, s * 0.14, s * 0.54, s * 0.54));
            g2.draw(new Line2D.Double(s * 0.60, s * 0.60, s * 0.86, s * 0.86));
            g2.draw(new Line2D.Double(s * 0.41, s * 0.28, s * 0.41, s * 0.54));
            g2.draw(new Line2D.Double(s * 0.28, s * 0.41, s * 0.54, s * 0.41));
        });
    }

    public static Icon zoomOut(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.10f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new Ellipse2D.Double(s * 0.14, s * 0.14, s * 0.54, s * 0.54));
            g2.draw(new Line2D.Double(s * 0.60, s * 0.60, s * 0.86, s * 0.86));
            g2.draw(new Line2D.Double(s * 0.28, s * 0.41, s * 0.54, s * 0.41));
        });
    }

    public static Icon statusDot(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.fill(new Ellipse2D.Double(1, 1, s - 2, s - 2));
        });
    }

    public static Icon star(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            Path2D p = new Path2D.Double();
            double cx = s / 2.0, cy = s / 2.0;
            double outer = s * 0.44, inner = s * 0.20;
            for (int i = 0; i < 10; i++) {
                double angle = Math.toRadians(-90 + i * 36);
                double r = (i % 2 == 0) ? outer : inner;
                double px = cx + Math.cos(angle) * r;
                double py = cy + Math.sin(angle) * r;
                if (i == 0) p.moveTo(px, py);
                else p.lineTo(px, py);
            }
            p.closePath();
            g2.fill(p);
        });
    }

    public static Icon reply(int size, Color color) {
        return vector(size, color, (g2, s) -> {
            g2.setStroke(new BasicStroke(Math.max(1.5f, s * 0.11f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D arrow = new Path2D.Double();
            arrow.moveTo(s * 0.42, s * 0.20);
            arrow.lineTo(s * 0.16, s * 0.44);
            arrow.lineTo(s * 0.42, s * 0.68);
            g2.draw(arrow);
            Path2D curve = new Path2D.Double();
            curve.moveTo(s * 0.18, s * 0.44);
            curve.lineTo(s * 0.62, s * 0.44);
            curve.quadTo(s * 0.86, s * 0.44, s * 0.86, s * 0.78);
            g2.draw(curve);
        });
    }
}

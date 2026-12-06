package ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;

/**
 * Các thành phần UI tái sử dụng (avatar tròn, nút hiện đại, nhãn pill, màn hình chờ).
 */
public final class UiComponents {
    private UiComponents() {
    }

    /** Avatar tròn có chữ cái đầu và tùy chọn chấm trạng thái online/offline ở góc dưới phải. */
    public static class AvatarBadge extends JComponent {
        private int diameter;
        private String text = "?";
        private Color bgColor = Theme.PRIMARY;
        private boolean showStatus;
        private boolean online;
        private boolean groupStyle;

        public AvatarBadge(int diameter) {
            this.diameter = diameter;
            setPreferredSize(new Dimension(diameter, diameter));
            setMinimumSize(new Dimension(diameter, diameter));
            setMaximumSize(new Dimension(diameter, diameter));
            setOpaque(false);
        }

        public void setUser(String key, String displayName, boolean showStatus, boolean online) {
            this.groupStyle = false;
            this.bgColor = Theme.avatarColor(key != null && !key.isEmpty() ? key : displayName);
            this.text = Theme.initials(displayName);
            this.showStatus = showStatus;
            this.online = online;
            repaint();
        }

        public void setGroup(String groupName) {
            this.groupStyle = true;
            this.bgColor = Theme.avatarColor("grp:" + (groupName == null ? "" : groupName));
            this.text = Theme.initials(groupName);
            this.showStatus = false;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int d = Math.min(getWidth(), getHeight());
            int x = (getWidth() - d) / 2;
            int y = (getHeight() - d) / 2;

            if (groupStyle) {
                int arc = Math.max(10, (int) (d * 0.34));
                g2.setColor(bgColor);
                g2.fillRoundRect(x, y, d, d, arc, arc);
            } else {
                g2.setColor(bgColor);
                g2.fill(new Ellipse2D.Double(x, y, d, d));
            }

            // Chữ cái viết tắt
            int fontSize = Math.max(11, (int) (d * (text.length() > 1 ? 0.36 : 0.44)));
            g2.setFont(Theme.fontBold(fontSize));
            g2.setColor(Color.WHITE);
            FontMetrics fm = g2.getFontMetrics();
            int tx = x + (d - fm.stringWidth(text)) / 2;
            int ty = y + (d - fm.getHeight()) / 2 + fm.getAscent();
            g2.drawString(text, tx, ty);

            // Chấm trạng thái có viền trắng ở góc dưới phải
            if (showStatus) {
                int dotSize = Math.max(10, (int) (d * 0.28));
                int dx = x + d - dotSize;
                int dy = y + d - dotSize;
                g2.setColor(Color.WHITE);
                g2.fill(new Ellipse2D.Double(dx - 1.5, dy - 1.5, dotSize + 3, dotSize + 3));
                g2.setColor(online ? Theme.ONLINE : Theme.OFFLINE);
                g2.fill(new Ellipse2D.Double(dx, dy, dotSize, dotSize));
            }

            g2.dispose();
        }
    }

    /** Nhãn dạng viên thuốc bo tròn (dùng cho badge chưa đọc, trưởng nhóm, mốc ngày...). */
    public static class PillLabel extends JLabel {
        private Color pillBg;
        private Color pillBorder;

        public PillLabel(String text, Color bg, Color fg) {
            this(text, bg, fg, null);
        }

        public PillLabel(String text, Color bg, Color fg, Color border) {
            super(text);
            this.pillBg = bg;
            this.pillBorder = border;
            setForeground(fg);
            setOpaque(false);
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        public void setPillColors(Color bg, Color fg, Color border) {
            this.pillBg = bg;
            this.pillBorder = border;
            setForeground(fg);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (getText() != null && !getText().isEmpty()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int h = getHeight();
                if (pillBg != null) {
                    g2.setColor(pillBg);
                    g2.fillRoundRect(0, 0, getWidth(), h, h, h);
                }
                if (pillBorder != null) {
                    g2.setColor(pillBorder);
                    g2.drawRoundRect(0, 0, getWidth() - 1, h - 1, h, h);
                }
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /** Nút nhấn chính màu Indigo bo tròn, có hiệu ứng hover. */
    public static JButton createPrimaryButton(String text) {
        return createStyledButton(text, Theme.PRIMARY, Theme.PRIMARY_HOVER, Color.WHITE, null, 10);
    }

    /** Nút phụ nền trắng có viền nhẹ, hover sáng dịu. */
    public static JButton createSecondaryButton(String text) {
        return createStyledButton(text, Theme.BG_SURFACE, Theme.BG_SUBTLE, Theme.TEXT_PRIMARY, Theme.BORDER_STRONG, 10);
    }

    /** Nút nhấn nhẹ tông Indigo nhạt (dùng cho Tạo nhóm mới, Hành động phụ nổi bật). */
    public static JButton createTintedButton(String text) {
        return createStyledButton(text, Theme.BG_SELECTED, Theme.BG_PRIMARY_TINT, Theme.PRIMARY, null, 10);
    }

    /** Nút nguy hiểm (Xóa nhóm / Đăng xuất). */
    public static JButton createDangerSoftButton(String text) {
        return createStyledButton(text, Theme.DANGER_SOFT, new Color(254, 226, 226), Theme.DANGER, Theme.DANGER_BORDER, 10);
    }

    /** Nút chỉ có biểu tượng với nền tròn khi hover. */
    public static JButton createIconButton(Icon icon, String tooltip, int size) {
        JButton btn = new JButton(icon) {
            private boolean hovered;
            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hovered = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (hovered && isEnabled()) {
                    g2.setColor(Theme.BG_SUBTLE);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setToolTipText(tooltip);
        btn.setPreferredSize(new Dimension(size, size));
        btn.setMinimumSize(new Dimension(size, size));
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private static JButton createStyledButton(String text, Color normalBg, Color hoverBg, Color fg, Color borderColor, int arc) {
        JButton btn = new JButton(text) {
            private boolean hovered;
            {
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseEntered(MouseEvent e) {
                        hovered = true;
                        repaint();
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        hovered = false;
                        repaint();
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = !isEnabled() ? Theme.BG_SUBTLE : (hovered ? hoverBg : normalBg);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                if (borderColor != null) {
                    g2.setColor(isEnabled() ? borderColor : Theme.BORDER);
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(Theme.fontBold(13));
        btn.setForeground(fg);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setFocusPainted(false);
        btn.setOpaque(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setMargin(new Insets(8, 14, 8, 14));
        return btn;
    }

    /** Tạo ô nhập liệu có padding thoải mái và placeholder. */
    public static void styleTextField(JTextField field, String placeholder) {
        field.setFont(Theme.font(13));
        field.setForeground(Theme.TEXT_PRIMARY);
        field.setBackground(Theme.BG_SURFACE);
        field.putClientProperty("JTextField.placeholderText", placeholder);
        field.putClientProperty("FlatLaf.style", "arc: 10; borderWidth: 1; focusWidth: 2");
        field.setMargin(new Insets(6, 10, 6, 10));
        field.setPreferredSize(new Dimension(340, 40));
        field.setMinimumSize(new Dimension(200, 40));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
    }

    /** Màn hình chờ trang nhã khi chưa chọn hội thoại hoặc nhóm. */
    public static JPanel createEmptyStatePanel(String title, String subtitle, boolean isGroup) {
        JPanel wrapper = new JPanel(new GridBagLayout());
        wrapper.setBackground(Theme.BG_CHAT);

        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setOpaque(false);

        JPanel badge = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_SELECTED);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        badge.setOpaque(false);
        badge.setPreferredSize(new Dimension(76, 76));
        badge.setMaximumSize(new Dimension(76, 76));
        badge.setAlignmentX(Component.CENTER_ALIGNMENT);
        JLabel iconLbl = new JLabel(isGroup ? Icons.users(34, Theme.PRIMARY) : Icons.chatBubble(34, Theme.PRIMARY));
        badge.add(iconLbl);

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.fontBold(17));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblSub = new JLabel(subtitle);
        lblSub.setFont(Theme.font(13));
        lblSub.setForeground(Theme.TEXT_SECONDARY);
        lblSub.setAlignmentX(Component.CENTER_ALIGNMENT);

        box.add(badge);
        box.add(Box.createVerticalStrut(16));
        box.add(lblTitle);
        box.add(Box.createVerticalStrut(6));
        box.add(lblSub);

        wrapper.add(box);
        return wrapper;
    }

    /** Tạo nhãn trường nhập liệu trong form (Login, Register, Dialog). */
    public static JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(Theme.fontBold(12));
        lbl.setForeground(Theme.TEXT_PRIMARY);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }
}

package file_notification.notification;

import ui.Icons;
import ui.Theme;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class NotificationToast extends JWindow {

    @FunctionalInterface
    public interface NotificationClickListener {
        void onClick(String senderUsername);
    }

    private static NotificationToast activeToast = null;

    /** Đóng thông báo còn hiển thị khi người dùng đăng xuất. */
    public static synchronized void dismissActive() {
        if (activeToast != null) {
            activeToast.dispose();
            activeToast = null;
        }
    }

    // Thông báo chat riêng: dòng tiêu đề là "Họ tên (@username)"
    public static void showNotification(JFrame parent, String type, String senderUsername,
                                        String senderFullName, String message,
                                        NotificationClickListener listener) {
        showNotification(parent, type, senderFullName + " (@" + senderUsername + ")", message,
                listener != null ? () -> listener.onClick(senderUsername) : null);
    }

    // Thông báo với tiêu đề tùy ý (chat nhóm dùng tên nhóm làm tiêu đề)
    public static synchronized void showNotification(JFrame parent, String type, String title, String message,
                                                     Runnable onClick) {
        // Đóng thông báo cũ nếu còn
        if (activeToast != null) {
            activeToast.dispose();
            activeToast = null;
        }

        activeToast = new NotificationToast(parent, type, title, message, onClick);
        activeToast.setVisible(true);

        // Phát âm báo
        playChimeSound();
    }

    private NotificationToast(JFrame parent, String type, String title, String message, Runnable onClick) {
        super(parent);

        setSize(348, 84);

        // Góc dưới bên phải màn hình
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        Rectangle screenRect = ge.getMaximumWindowBounds();
        int x = screenRect.x + screenRect.width - getWidth() - 20;
        int y = screenRect.y + screenRect.height - getHeight() - 20;
        setLocation(x, y);

        setAlwaysOnTop(true);

        JPanel panel = new JPanel(new BorderLayout(12, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_SURFACE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                // Thanh nhấn Indigo mảnh bên trái
                g2.setColor(Theme.PRIMARY);
                g2.fillRoundRect(0, 0, 5, getHeight(), 6, 6);
                // Viền tinh tế
                g2.setColor(Theme.BORDER_STRONG);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                g2.dispose();
            }
        };
        panel.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 12));
        panel.setCursor(new Cursor(Cursor.HAND_CURSOR));

        // Icon vector theo loại thông báo trong huy hiệu tròn dịu
        Icon notifIcon;
        switch (type != null ? type.toUpperCase() : "TEXT") {
            case "IMAGE":
                notifIcon = Icons.image(20, Theme.PRIMARY);
                break;
            case "AUDIO":
                notifIcon = Icons.microphone(20, Theme.PRIMARY);
                break;
            case "VIDEO":
                notifIcon = Icons.video(20, Theme.PRIMARY);
                break;
            case "FILE":
                notifIcon = Icons.fileDoc(20, Theme.PRIMARY);
                break;
            default:
                notifIcon = Icons.chatBubble(20, Theme.PRIMARY);
                break;
        }

        JPanel iconBadge = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_SELECTED);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        iconBadge.setOpaque(false);
        iconBadge.setPreferredSize(new Dimension(42, 42));
        iconBadge.add(new JLabel(notifIcon));

        JPanel iconWrap = new JPanel(new GridBagLayout());
        iconWrap.setOpaque(false);
        iconWrap.add(iconBadge);

        // Nội dung thông báo
        JPanel textPanel = new JPanel();
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.setOpaque(false);

        JLabel lblSender = new JLabel(title);
        lblSender.setFont(Theme.fontBold(13));
        lblSender.setForeground(Theme.TEXT_PRIMARY);

        String safeMsg = message != null ? message : "Đã gửi một thông điệp";
        if (safeMsg.length() > 46) {
            safeMsg = safeMsg.substring(0, 44) + "...";
        }
        JLabel lblMessage = new JLabel(safeMsg);
        lblMessage.setFont(Theme.font(12));
        lblMessage.setForeground(Theme.TEXT_SECONDARY);

        textPanel.add(Box.createVerticalGlue());
        textPanel.add(lblSender);
        textPanel.add(Box.createVerticalStrut(3));
        textPanel.add(lblMessage);
        textPanel.add(Box.createVerticalGlue());

        // Nút đóng bằng icon vector X sắc nét
        JLabel lblClose = new JLabel(Icons.close(13, Theme.TEXT_MUTED));
        lblClose.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 2));
        lblClose.setVerticalAlignment(SwingConstants.TOP);
        lblClose.setCursor(new Cursor(Cursor.HAND_CURSOR));
        lblClose.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                dispose();
            }
        });

        panel.add(iconWrap, BorderLayout.WEST);
        panel.add(textPanel, BorderLayout.CENTER);
        panel.add(lblClose, BorderLayout.EAST);

        setContentPane(panel);

        // Bấm vào thì mở hội thoại
        panel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (onClick != null) {
                    onClick.run();
                }
                dispose();
            }
        });

        // Tự đóng sau 4,5 giây
        Timer autoCloseTimer = new Timer(4500, e -> dispose());
        autoCloseTimer.setRepeats(false);
        autoCloseTimer.start();
    }

    // Âm báo tự tạo bằng Java Sound, không cần tệp âm thanh
    private static void playChimeSound() {
        new Thread(() -> {
            try {
                AudioFormat format = new AudioFormat(44100, 8, 1, true, false);
                SourceDataLine line = AudioSystem.getSourceDataLine(format);
                line.open(format);
                line.start();

                // Hai nốt ngắn kiểu ding-dong
                byte[] ding = generateTone(880, 70, 44100);
                byte[] dong = generateTone(1174, 110, 44100);

                line.write(ding, 0, ding.length);
                line.write(dong, 0, dong.length);
                line.drain();
                line.stop();
                line.close();
            } catch (Exception e) {
                // Không mở được SourceDataLine thì kêu beep
                Toolkit.getDefaultToolkit().beep();
            }
        }).start();
    }

    private static byte[] generateTone(int freq, int ms, int sampleRate) {
        int length = (int) (sampleRate * (ms / 1000.0));
        byte[] sin = new byte[length];
        for (int i = 0; i < length; i++) {
            double angle = 2.0 * Math.PI * i / (sampleRate / (double) freq);
            // Giảm dần âm lượng cuối nốt cho đỡ chói
            double decay = 1.0 - ((double) i / length);
            sin[i] = (byte) (Math.sin(angle) * 70 * decay);
        }
        return sin;
    }
}

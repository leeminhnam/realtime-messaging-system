package file_notification.audio;

import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;

public class VoiceRecordDialog extends JDialog {

    @FunctionalInterface
    public interface VoiceRecordCallback {
        void onSendVoice(byte[] wavBytes, int durationSeconds);
    }

    private final AudioRecorder recorder = new AudioRecorder();
    private final VoiceRecordCallback callback;

    private JLabel lblTimer;
    private JLabel lblStatus;
    private JPanel micCircle;
    private JButton btnStopAndSend;
    private JButton btnPreview;
    private JButton btnCancel;
    private Timer timer;
    private int elapsedSeconds = 0;
    private boolean recordingActive = true;
    private byte[] recordedBytes = null;

    public VoiceRecordDialog(Frame parent, VoiceRecordCallback callback) {
        super(parent, "Ghi âm tin nhắn thoại", true);
        this.callback = callback;

        setResizable(false);

        initUI();
        pack();
        setSize(Math.max(400, getWidth()), getHeight());
        setLocationRelativeTo(parent);
        startRecording();
    }

    private void initUI() {
        JPanel contentPane = new JPanel(new BorderLayout(0, 14));
        contentPane.setBorder(BorderFactory.createEmptyBorder(24, 24, 20, 24));
        contentPane.setBackground(Theme.BG_SURFACE);

        // Giữa: biểu tượng micro tròn, trạng thái và bộ đếm thời gian
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setOpaque(false);

        micCircle = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(recordingActive ? Theme.DANGER_SOFT : Theme.BG_SELECTED);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.setColor(recordingActive ? Theme.DANGER_BORDER : Theme.BG_PRIMARY_TINT);
                g2.setStroke(new BasicStroke(2f));
                g2.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
                g2.dispose();
            }
        };
        micCircle.setOpaque(false);
        micCircle.setPreferredSize(new Dimension(56, 56));
        micCircle.setMaximumSize(new Dimension(56, 56));
        micCircle.setAlignmentX(Component.CENTER_ALIGNMENT);
        micCircle.add(new JLabel(Icons.microphone(26, Theme.DANGER)));

        lblStatus = new JLabel("Đang ghi âm...", Icons.statusDot(9, Theme.DANGER), SwingConstants.CENTER);
        lblStatus.setIconTextGap(7);
        lblStatus.setFont(Theme.fontBold(13));
        lblStatus.setForeground(Theme.DANGER);
        lblStatus.setAlignmentX(Component.CENTER_ALIGNMENT);

        lblTimer = new JLabel("00:00");
        lblTimer.setFont(Theme.fontBold(34));
        lblTimer.setForeground(Theme.TEXT_PRIMARY);
        lblTimer.setAlignmentX(Component.CENTER_ALIGNMENT);

        centerPanel.add(micCircle);
        centerPanel.add(Box.createVerticalStrut(12));
        centerPanel.add(lblStatus);
        centerPanel.add(Box.createVerticalStrut(4));
        centerPanel.add(lblTimer);

        // Dưới: các nút điều khiển
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        bottomPanel.setOpaque(false);

        btnStopAndSend = UiComponents.createPrimaryButton("Dừng & Gửi");
        btnStopAndSend.setIcon(Icons.stopSquare(12, Color.WHITE));
        btnStopAndSend.setIconTextGap(6);
        btnStopAndSend.setFont(Theme.fontBold(12));
        btnStopAndSend.setMargin(new Insets(8, 14, 8, 14));

        btnPreview = UiComponents.createSecondaryButton("Nghe lại");
        btnPreview.setIcon(Icons.play(11, Theme.TEXT_PRIMARY));
        btnPreview.setIconTextGap(6);
        btnPreview.setFont(Theme.fontBold(12));
        btnPreview.setMargin(new Insets(8, 12, 8, 12));
        btnPreview.setEnabled(false);

        btnCancel = UiComponents.createSecondaryButton("Hủy");
        btnCancel.setFont(Theme.fontBold(12));
        btnCancel.setMargin(new Insets(8, 14, 8, 14));

        bottomPanel.add(btnStopAndSend);
        bottomPanel.add(btnPreview);
        bottomPanel.add(btnCancel);

        contentPane.add(centerPanel, BorderLayout.CENTER);
        contentPane.add(bottomPanel, BorderLayout.SOUTH);

        setContentPane(contentPane);

        // Sự kiện các nút
        btnStopAndSend.addActionListener(e -> {
            if (recorder.isRecording()) {
                stopRecording();
            }
            if (recordedBytes != null && recordedBytes.length > 0) {
                if (callback != null) {
                    callback.onSendVoice(recordedBytes, Math.max(1, elapsedSeconds));
                }
                dispose();
            }
        });

        btnPreview.addActionListener(e -> {
            if (recordedBytes != null) {
                if (AudioPlayer.getInstance().isPlaying()) {
                    AudioPlayer.getInstance().stop();
                    btnPreview.setIcon(Icons.play(11, Theme.TEXT_PRIMARY));
                    btnPreview.setText("Nghe lại");
                } else {
                    btnPreview.setIcon(Icons.pause(11, Theme.TEXT_PRIMARY));
                    btnPreview.setText("Tạm dừng");
                    AudioPlayer.getInstance().play(recordedBytes, () -> {
                        SwingUtilities.invokeLater(() -> {
                            btnPreview.setIcon(Icons.play(11, Theme.TEXT_PRIMARY));
                            btnPreview.setText("Nghe lại");
                        });
                    });
                }
            }
        });

        btnCancel.addActionListener(e -> {
            cancelRecording();
            dispose();
        });
    }

    private void startRecording() {
        try {
            recorder.startRecording();
            elapsedSeconds = 0;
            recordingActive = true;
            timer = new Timer(1000, e -> {
                elapsedSeconds++;
                int m = elapsedSeconds / 60;
                int s = elapsedSeconds % 60;
                lblTimer.setText(String.format("%02d:%02d", m, s));
            });
            timer.start();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Không thể kích hoạt Microphone: " + ex.getMessage(),
                    "Lỗi thiết bị âm thanh", JOptionPane.ERROR_MESSAGE);
            dispose();
        }
    }

    private void stopRecording() {
        if (timer != null) timer.stop();
        recordingActive = false;
        recordedBytes = recorder.stopRecording();
        lblStatus.setIcon(Icons.statusDot(9, Theme.ONLINE));
        lblStatus.setText("Đã hoàn tất ghi âm");
        lblStatus.setForeground(Theme.ONLINE);
        micCircle.removeAll();
        micCircle.add(new JLabel(Icons.microphone(26, Theme.PRIMARY)));
        micCircle.revalidate();
        micCircle.repaint();
        btnStopAndSend.setIcon(Icons.send(12, Color.WHITE));
        btnStopAndSend.setText("Gửi ghi âm");
        btnPreview.setEnabled(true);
    }

    private void cancelRecording() {
        if (timer != null) timer.stop();
        recorder.cancelRecording();
        AudioPlayer.getInstance().stop();
    }
}

package private_chat.view;

import file_notification.audio.VoiceRecordDialog;
import private_chat.model.ChatMessage;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.File;

public class ChatInputPanel extends JPanel {

    @FunctionalInterface
    public interface SendMessageListener {
        void onSendMessage(String content);
    }

    @FunctionalInterface
    public interface EditMessageListener {
        void onEditMessage(ChatMessage message, String newContent);
    }

    @FunctionalInterface
    public interface SendFileListener {
        void onSendFile(File file, String fileType);
    }

    @FunctionalInterface
    public interface SendVoiceListener {
        void onSendVoice(byte[] wavBytes, int durationSeconds);
    }

    private final JTextField txtInput = new JTextField();
    private final JButton btnSend = new JButton("Gửi");
    private final JButton btnAttach = new JButton("📎");
    private final JButton btnVoice = new JButton("🎙️");
    private final JPanel editBar = new JPanel(new BorderLayout(8, 0));
    private final JLabel lblEditInfo = new JLabel();
    private final JButton btnCancelEdit = new JButton("Hủy");

    private ChatMessage editingMessage;
    private SendMessageListener sendListener;
    private EditMessageListener editListener;
    private SendFileListener sendFileListener;
    private SendVoiceListener sendVoiceListener;

    public ChatInputPanel() {
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(225, 228, 232)),
                BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        setBackground(Color.WHITE);

        editBar.setBackground(new Color(235, 245, 255));
        editBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 3, 0, 0, new Color(0, 132, 255)),
                BorderFactory.createEmptyBorder(4, 8, 4, 6)));
        lblEditInfo.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblEditInfo.setForeground(new Color(40, 80, 140));
        btnCancelEdit.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        btnCancelEdit.setFocusPainted(false);
        btnCancelEdit.setMargin(new Insets(1, 8, 1, 8));
        btnCancelEdit.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnCancelEdit.addActionListener(e -> cancelEdit());
        editBar.add(lblEditInfo, BorderLayout.CENTER);
        editBar.add(btnCancelEdit, BorderLayout.EAST);
        editBar.setVisible(false);

        JPanel inputRow = new JPanel(new BorderLayout(8, 0));
        inputRow.setOpaque(false);

        // Nút đính kèm và nút ghi âm
        JPanel leftActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        leftActionPanel.setOpaque(false);

        btnAttach.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 18));
        btnAttach.setToolTipText("Đính kèm tệp, ảnh hoặc video");
        btnAttach.setFocusPainted(false);
        btnAttach.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnAttach.setPreferredSize(new Dimension(40, 38));

        btnVoice.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 18));
        btnVoice.setToolTipText("Ghi âm tin nhắn thoại");
        btnVoice.setFocusPainted(false);
        btnVoice.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnVoice.setPreferredSize(new Dimension(40, 38));

        leftActionPanel.add(btnAttach);
        leftActionPanel.add(btnVoice);

        // Ô nhập tin nhắn
        txtInput.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        txtInput.putClientProperty("JTextField.placeholderText", "Nhập tin nhắn... (nhấn Enter để gửi)");
        txtInput.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(205, 210, 218), 1, true),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));

        // Nút gửi
        btnSend.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnSend.setBackground(new Color(0, 132, 255));
        btnSend.setForeground(Color.WHITE);
        btnSend.setFocusPainted(false);
        btnSend.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btnSend.setPreferredSize(new Dimension(75, 38));

        // Bấm nút gửi
        btnSend.addActionListener(e -> triggerSend());

        // Nhấn Enter trong ô nhập cũng gửi
        txtInput.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    triggerSend();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE && editingMessage != null) {
                    cancelEdit();
                }
            }
        });

        // Nút đính kèm mở menu chọn loại tệp
        btnAttach.addActionListener(e -> showAttachMenu(btnAttach));

        // Nút ghi âm
        btnVoice.addActionListener(e -> openVoiceRecordDialog());

        inputRow.add(leftActionPanel, BorderLayout.WEST);
        inputRow.add(txtInput, BorderLayout.CENTER);
        inputRow.add(btnSend, BorderLayout.EAST);

        add(editBar, BorderLayout.NORTH);
        add(inputRow, BorderLayout.CENTER);
    }

    private void showAttachMenu(Component invoker) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem itemImage = new JMenuItem("🖼️  Gửi hình ảnh...");
        JMenuItem itemVideo = new JMenuItem("🎬  Gửi video clip...");
        JMenuItem itemFile = new JMenuItem("📄  Gửi tệp tin khác...");

        itemImage.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        itemVideo.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        itemFile.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        itemImage.addActionListener(e -> chooseAndSendFile("IMAGE", "Hình ảnh (*.png, *.jpg, *.jpeg, *.gif)", "png", "jpg", "jpeg", "gif", "bmp"));
        itemVideo.addActionListener(e -> chooseAndSendFile("VIDEO", "Video (*.mp4, *.avi, *.mkv, *.mov)", "mp4", "avi", "mkv", "mov", "wmv"));
        itemFile.addActionListener(e -> chooseAndSendFile("FILE", "Tất cả các tệp (*.*)"));

        menu.add(itemImage);
        menu.add(itemVideo);
        menu.addSeparator();
        menu.add(itemFile);

        menu.show(invoker, 0, -menu.getPreferredSize().height);
    }

    private void chooseAndSendFile(String fileType, String description, String... extensions) {
        JFileChooser chooser = new JFileChooser();
        if (extensions != null && extensions.length > 0) {
            chooser.setFileFilter(new FileNameExtensionFilter(description, extensions));
        }

        int result = chooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File selectedFile = chooser.getSelectedFile();
            if (sendFileListener != null) {
                sendFileListener.onSendFile(selectedFile, fileType);
            }
        }
    }

    private void openVoiceRecordDialog() {
        Frame parentFrame = (Frame) SwingUtilities.getWindowAncestor(this);
        VoiceRecordDialog dialog = new VoiceRecordDialog(parentFrame, (wavBytes, durationSeconds) -> {
            if (sendVoiceListener != null) {
                sendVoiceListener.onSendVoice(wavBytes, durationSeconds);
            }
        });
        dialog.setVisible(true);
    }

    private void triggerSend() {
        String text = txtInput.getText().trim();
        if (editingMessage != null) {
            if (text.isEmpty()) {
                return;
            }
            if (text.equals(editingMessage.getContent())) {
                cancelEdit();
                return;
            }
            if (editListener != null) {
                editListener.onEditMessage(editingMessage, text);
            }
            return;
        }
        if (!text.isEmpty()) {
            if (sendListener != null) {
                sendListener.onSendMessage(text);
            }
            txtInput.setText("");
            txtInput.requestFocusInWindow();
        }
    }

    public void startEdit(ChatMessage message) {
        if (message == null || message.isRecalled()) {
            return;
        }
        editingMessage = message;
        String preview = message.getContent();
        if (preview.length() > 60) {
            preview = preview.substring(0, 60) + "...";
        }
        lblEditInfo.setText("Đang chỉnh sửa: " + preview);
        editBar.setVisible(true);
        txtInput.setText(message.getContent());
        txtInput.selectAll();
        txtInput.requestFocusInWindow();
        btnSend.setText("Lưu");
        btnAttach.setEnabled(false);
        btnVoice.setEnabled(false);
        revalidate();
        repaint();
    }

    public void cancelEdit() {
        if (editingMessage == null) {
            return;
        }
        editingMessage = null;
        editBar.setVisible(false);
        txtInput.setText("");
        btnSend.setText("Gửi");
        btnAttach.setEnabled(txtInput.isEnabled());
        btnVoice.setEnabled(txtInput.isEnabled());
        revalidate();
        repaint();
    }

    public void cancelEditIfMatches(int messageId) {
        if (editingMessage != null && editingMessage.getId() == messageId) {
            cancelEdit();
        }
    }

    public boolean isEditing() {
        return editingMessage != null;
    }

    public void setSendMessageListener(SendMessageListener listener) {
        this.sendListener = listener;
    }

    public void setEditMessageListener(EditMessageListener listener) {
        this.editListener = listener;
    }

    public void setSendFileListener(SendFileListener listener) {
        this.sendFileListener = listener;
    }

    public void setSendVoiceListener(SendVoiceListener listener) {
        this.sendVoiceListener = listener;
    }

    public void setInputEnabled(boolean enabled) {
        if (!enabled) {
            cancelEdit();
        }
        txtInput.setEnabled(enabled);
        btnSend.setEnabled(enabled);
        btnAttach.setEnabled(enabled && editingMessage == null);
        btnVoice.setEnabled(enabled && editingMessage == null);
    }

    public void focusInput() {
        txtInput.requestFocusInWindow();
    }
}

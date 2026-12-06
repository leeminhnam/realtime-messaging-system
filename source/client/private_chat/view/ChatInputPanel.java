package private_chat.view;

import file_notification.audio.VoiceRecordDialog;
import private_chat.model.ChatMessage;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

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
    private final JButton btnSend;
    private final JButton btnAttach;
    private final JButton btnVoice;
    private final JPanel editBar;
    private final JLabel lblEditInfo = new JLabel();
    private final JButton btnCancelEdit;
    private final JPanel replyBar;
    private final JLabel lblReplyHeader = new JLabel();
    private final JLabel lblReplyPreview = new JLabel();
    private final JButton btnCancelReply;

    private ChatMessage editingMessage;
    private ChatMessage replyingMessage;
    private SendMessageListener sendListener;
    private EditMessageListener editListener;
    private SendFileListener sendFileListener;
    private SendVoiceListener sendVoiceListener;

    public ChatInputPanel() {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 16, 12, 16)));
        setBackground(Theme.BG_SURFACE);

        // Thanh thông báo đang chỉnh sửa tin nhắn
        editBar = createContextBanner();
        lblEditInfo.setFont(Theme.font(12));
        lblEditInfo.setForeground(Theme.PRIMARY);
        btnCancelEdit = UiComponents.createIconButton(Icons.close(13, Theme.TEXT_SECONDARY), "Hủy chỉnh sửa", 26);
        btnCancelEdit.addActionListener(e -> cancelEdit());
        editBar.add(lblEditInfo, BorderLayout.CENTER);
        editBar.add(btnCancelEdit, BorderLayout.EAST);
        editBar.setVisible(false);

        // Thanh thông báo đang trả lời tin nhắn
        replyBar = createContextBanner();
        lblReplyHeader.setFont(Theme.fontBold(11));
        lblReplyHeader.setForeground(Theme.PRIMARY);
        lblReplyHeader.setIcon(Icons.reply(13, Theme.PRIMARY));
        lblReplyHeader.setIconTextGap(6);
        lblReplyPreview.setFont(Theme.font(12));
        lblReplyPreview.setForeground(Theme.TEXT_SECONDARY);
        JPanel replyTextBox = new JPanel();
        replyTextBox.setLayout(new BoxLayout(replyTextBox, BoxLayout.Y_AXIS));
        replyTextBox.setOpaque(false);
        replyTextBox.add(lblReplyHeader);
        replyTextBox.add(Box.createVerticalStrut(1));
        replyTextBox.add(lblReplyPreview);

        btnCancelReply = UiComponents.createIconButton(Icons.close(13, Theme.TEXT_SECONDARY), "Hủy trả lời", 26);
        btnCancelReply.addActionListener(e -> cancelReply());
        replyBar.add(replyTextBox, BorderLayout.CENTER);
        replyBar.add(btnCancelReply, BorderLayout.EAST);
        replyBar.setVisible(false);

        JPanel inputRow = new JPanel(new BorderLayout(8, 0));
        inputRow.setOpaque(false);

        // Nút đính kèm và nút ghi âm (dùng icon vector sắc nét)
        JPanel leftActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        leftActionPanel.setOpaque(false);

        btnAttach = UiComponents.createIconButton(
                Icons.paperclip(19, Theme.TEXT_SECONDARY), "Đính kèm tệp, ảnh hoặc video", 40);
        btnVoice = UiComponents.createIconButton(
                Icons.microphone(19, Theme.TEXT_SECONDARY), "Ghi âm tin nhắn thoại", 40);

        leftActionPanel.add(btnAttach);
        leftActionPanel.add(btnVoice);

        // Ô nhập tin nhắn bo tròn sáng sạch
        txtInput.setFont(Theme.font(13));
        txtInput.setForeground(Theme.TEXT_PRIMARY);
        txtInput.setBackground(Theme.BG_APP);
        txtInput.putClientProperty("JTextField.placeholderText", "Nhập tin nhắn... (nhấn Enter để gửi)");
        txtInput.putClientProperty("FlatLaf.style", "arc: 12; borderWidth: 1; focusWidth: 1");
        txtInput.setBorder(BorderFactory.createCompoundBorder(
                txtInput.getBorder(),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        txtInput.setPreferredSize(new Dimension(0, 40));

        // Nút gửi Indigo hiện đại
        btnSend = UiComponents.createPrimaryButton("Gửi");
        btnSend.setIcon(Icons.send(14, Color.WHITE));
        btnSend.setIconTextGap(7);
        btnSend.setPreferredSize(new Dimension(88, 40));

        btnSend.addActionListener(e -> triggerSend());

        // Nhấn Enter trong ô nhập cũng gửi
        txtInput.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    triggerSend();
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    if (editingMessage != null) {
                        cancelEdit();
                    } else if (replyingMessage != null) {
                        cancelReply();
                    }
                }
            }
        });

        btnAttach.addActionListener(e -> showAttachMenu(btnAttach));
        btnVoice.addActionListener(e -> openVoiceRecordDialog());

        inputRow.add(leftActionPanel, BorderLayout.WEST);
        inputRow.add(txtInput, BorderLayout.CENTER);
        inputRow.add(btnSend, BorderLayout.EAST);

        JPanel topBars = new JPanel();
        topBars.setLayout(new BoxLayout(topBars, BoxLayout.Y_AXIS));
        topBars.setOpaque(false);
        topBars.add(editBar);
        topBars.add(replyBar);

        add(topBars, BorderLayout.NORTH);
        add(inputRow, BorderLayout.CENTER);
    }

    private JPanel createContextBanner() {
        JPanel banner = new JPanel(new BorderLayout(8, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_SELECTED);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(Theme.PRIMARY);
                g2.fillRoundRect(0, 0, 4, getHeight(), 4, 4);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        banner.setOpaque(false);
        banner.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 8));
        return banner;
    }

    private void showAttachMenu(Component invoker) {
        JPopupMenu menu = new JPopupMenu();

        JMenuItem itemImage = new JMenuItem("Gửi hình ảnh...", Icons.image(16, Theme.PRIMARY));
        JMenuItem itemVideo = new JMenuItem("Gửi video clip...", Icons.video(16, Theme.PRIMARY));
        JMenuItem itemFile = new JMenuItem("Gửi tệp tin khác...", Icons.fileDoc(16, Theme.PRIMARY));

        itemImage.setFont(Theme.font(13));
        itemVideo.setFont(Theme.font(13));
        itemFile.setFont(Theme.font(13));
        itemImage.setIconTextGap(10);
        itemVideo.setIconTextGap(10);
        itemFile.setIconTextGap(10);

        itemImage.addActionListener(e -> chooseAndSendFile("IMAGE", "Hình ảnh (*.png, *.jpg, *.jpeg, *.gif)", "png", "jpg", "jpeg", "gif", "bmp"));
        itemVideo.addActionListener(e -> chooseAndSendFile("VIDEO", "Video (*.mp4, *.avi, *.mkv, *.mov)", "mp4", "avi", "mkv", "mov", "wmv"));
        itemFile.addActionListener(e -> chooseAndSendFile("FILE", "Tất cả các tệp (*.*)"));

        menu.add(itemImage);
        menu.add(itemVideo);
        menu.addSeparator();
        menu.add(itemFile);

        menu.show(invoker, 0, -menu.getPreferredSize().height - 4);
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
        cancelReply();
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

    public void startReply(ChatMessage message) {
        startReply(message, null);
    }

    public void startReply(ChatMessage message, String overrideSenderName) {
        if (message == null || message.isRecalled() || message.getId() <= 0) {
            return;
        }
        cancelEdit();
        replyingMessage = message;
        String senderLabel;
        if (message.isMine()) {
            senderLabel = "chính mình";
        } else if (overrideSenderName != null && !overrideSenderName.trim().isEmpty()) {
            senderLabel = overrideSenderName.trim();
        } else {
            senderLabel = message.getSenderName();
        }
        lblReplyHeader.setText("Đang trả lời " + senderLabel);
        lblReplyPreview.setText(ChatMessage.formatContentPreview(message.getContent(), 75));
        replyBar.setVisible(true);
        txtInput.requestFocusInWindow();
        revalidate();
        repaint();
    }

    public void cancelReply() {
        if (replyingMessage == null) {
            return;
        }
        replyingMessage = null;
        replyBar.setVisible(false);
        revalidate();
        repaint();
    }

    public void cancelReplyIfMatches(int messageId) {
        if (replyingMessage != null && replyingMessage.getId() == messageId) {
            cancelReply();
        }
    }

    public void updateReplyPreviewIfMatches(int messageId, String newContent) {
        if (replyingMessage != null && replyingMessage.getId() == messageId) {
            lblReplyPreview.setText(ChatMessage.formatContentPreview(newContent, 75));
            revalidate();
            repaint();
        }
    }

    public void updateReplySenderIfMatches(String username, String fullName) {
        if (replyingMessage != null && !replyingMessage.isMine()
                && username != null && username.equalsIgnoreCase(replyingMessage.getSender())) {
            String displayName = (fullName != null && !fullName.trim().isEmpty())
                    ? fullName.trim()
                    : replyingMessage.getSenderName();
            lblReplyHeader.setText("Đang trả lời " + displayName);
            revalidate();
            repaint();
        }
    }

    public boolean isReplying() {
        return replyingMessage != null;
    }

    public ChatMessage getReplyingMessage() {
        return replyingMessage;
    }

    public int getReplyingMessageId() {
        return replyingMessage != null ? replyingMessage.getId() : 0;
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
            cancelReply();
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

package private_chat.view;

import private_chat.model.ChatMessage;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

public class MessageListPanel extends JPanel {
    private final JPanel contentPanel = new JPanel();
    private final JScrollPane scrollPane;
    private Consumer<ChatMessage> recallListener = ignored -> {};
    private Consumer<ChatMessage> editListener = ignored -> {};
    private Consumer<ChatMessage> replyListener = ignored -> {};
    private Consumer<Integer> replyClickListener = ignored -> {};
    private final java.util.Set<Integer> recalledIds = new java.util.HashSet<>();
    private final Map<Integer, String> editedContents = new HashMap<>();
    private final Map<Integer, MessageBubblePanel> bubbles = new HashMap<>();
    private MessageBubblePanel highlightedBubble;
    private Timer highlightTimer;
    private boolean hasMoreMessages = false;

    public void updateSenderName(String username, String fullName) {
        for (MessageBubblePanel bubble : bubbles.values()) {
            bubble.updateSenderName(username, fullName);
        }
    }

    public void setRecallListener(Consumer<ChatMessage> listener) {
        recallListener = listener;
    }

    public void setEditListener(Consumer<ChatMessage> listener) {
        editListener = listener;
    }

    public void setReplyListener(Consumer<ChatMessage> listener) {
        replyListener = listener != null ? listener : ignored -> {};
    }

    public void setReplyClickListener(Consumer<Integer> listener) {
        replyClickListener = listener != null ? listener : ignored -> {};
    }

    public void recallMessage(int messageId) {
        recalledIds.add(messageId);
        editedContents.remove(messageId);
        MessageBubblePanel bubble = bubbles.get(messageId);
        if (bubble != null) bubble.recall();
        for (MessageBubblePanel candidate : bubbles.values()) {
            if (candidate.getReplyToMessageId() == messageId) {
                candidate.markReplyTargetRecalled();
            }
        }
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    public void editMessage(int messageId, String newContent) {
        if (recalledIds.contains(messageId)) return;
        editedContents.put(messageId, newContent);
        MessageBubblePanel bubble = bubbles.get(messageId);
        if (bubble != null) bubble.edit(newContent);
        for (MessageBubblePanel candidate : bubbles.values()) {
            if (candidate.getReplyToMessageId() == messageId) {
                candidate.updateReplyTargetContent(newContent);
            }
        }
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    private MessageBubblePanel createBubble(ChatMessage msg) {
        if (recalledIds.contains(msg.getId())) {
            msg.recall();
        } else if (editedContents.containsKey(msg.getId())) {
            msg.edit(editedContents.get(msg.getId()));
        }
        if (!msg.isRecalled() && msg.hasReply()) {
            if (recalledIds.contains(msg.getReplyToMessageId())) {
                msg.markReplyTargetRecalled();
            } else if (editedContents.containsKey(msg.getReplyToMessageId())) {
                msg.updateReplyTargetContent(editedContents.get(msg.getReplyToMessageId()));
            }
        }
        MessageBubblePanel bubble = new MessageBubblePanel(
                msg, showSenderName, recallListener, editListener, replyListener, replyClickListener);
        bubbles.put(msg.getId(), bubble);
        return bubble;
    }

    // Có hiện tên người gửi trên bong bóng của người khác không (dùng cho chat nhóm)
    private boolean showSenderName = false;

    public void setShowSenderName(boolean showSenderName) {
        this.showSenderName = showSenderName;
    }

    // Nút "Xem tin nhắn cũ hơn" luôn nằm đầu danh sách, chỉ hiện khi còn tin cũ
    private final JButton btnLoadOlder = new JButton("Xem tin nhắn cũ hơn");
    private final JPanel loadOlderRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 4));
    private Runnable loadOlderListener = () -> {};

    public void setLoadOlderListener(Runnable listener) {
        loadOlderListener = listener;
    }

    public MessageListPanel() {
        setLayout(new BorderLayout());

        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(new Color(250, 250, 252));
        contentPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        btnLoadOlder.setFocusPainted(false);
        btnLoadOlder.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btnLoadOlder.addActionListener(e -> {
            btnLoadOlder.setEnabled(false);
            btnLoadOlder.setText("Đang tải...");
            loadOlderListener.run();
        });
        loadOlderRow.setOpaque(false);
        loadOlderRow.add(btnLoadOlder);
        loadOlderRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, loadOlderRow.getPreferredSize().height));

        // Bọc trong JScrollPane
        scrollPane = new JScrollPane(contentPanel);
        scrollPane.setBorder(null);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        add(scrollPane, BorderLayout.CENTER);
        contentPanel.add(loadOlderRow);
        setHasMore(false);
    }

    // Ngày của tin đầu tiên và tin cuối cùng đang hiển thị, để biết khi nào cần vạch ngăn ngày mới
    private String firstDateKey = null;
    private String lastDateKey = null;

    // Id của tin cũ nhất đang hiển thị, dùng làm beforeId khi tải thêm tin cũ
    private int oldestMessageId = 0;

    public int getOldestMessageId() {
        return oldestMessageId;
    }

    // Thêm tin vào cuối rồi cuộn xuống
    public void addMessage(ChatMessage msg) {
        appendMessage(msg);
        contentPanel.revalidate();
        contentPanel.repaint();
        scrollToBottom();
    }

    // Nạp trang lịch sử mới nhất, hasMore cho biết còn tin cũ hơn để tải tiếp không
    public void setMessages(List<ChatMessage> messages, boolean hasMore) {
        resetMessages();
        if (messages != null) {
            for (ChatMessage msg : messages) {
                appendMessage(msg);
            }
        }
        setHasMore(hasMore);
        contentPanel.revalidate();
        contentPanel.repaint();
        scrollToBottom();
    }

    // Chèn một trang tin cũ hơn lên đầu, giữ nguyên vị trí đang xem
    public void prependMessages(List<ChatMessage> olderMessages, boolean hasMore) {
        JScrollBar vertical = scrollPane.getVerticalScrollBar();
        int heightBefore = contentPanel.getPreferredSize().height;
        int valueBefore = vertical.getValue();

        // Tin cuối của trang cũ cùng ngày với tin đầu đang hiện thì bỏ vạch ngăn ngày đang đứng đầu
        if (olderMessages != null && !olderMessages.isEmpty()) {
            String olderLastDateKey = olderMessages.get(olderMessages.size() - 1).getDateKey();
            if (!olderLastDateKey.isEmpty() && olderLastDateKey.equals(firstDateKey)) {
                contentPanel.remove(1);
            }

            int insertIndex = 1;
            String previousDateKey = null;
            for (ChatMessage msg : olderMessages) {
                String dateKey = msg.getDateKey();
                if (!dateKey.isEmpty() && !dateKey.equals(previousDateKey)) {
                    contentPanel.add(createDateSeparator(msg.getFormattedDate()), insertIndex++);
                    previousDateKey = dateKey;
                }
                contentPanel.add(createBubble(msg), insertIndex++);
            }
            firstDateKey = olderMessages.get(0).getDateKey();
            oldestMessageId = olderMessages.get(0).getId();
        }

        setHasMore(hasMore);
        contentPanel.revalidate();
        contentPanel.repaint();

        // Phần mới chèn làm nội dung cao thêm bao nhiêu thì cuộn xuống bấy nhiêu
        SwingUtilities.invokeLater(() -> {
            int addedHeight = contentPanel.getPreferredSize().height - heightBefore;
            vertical.setValue(valueBefore + addedHeight);
        });
    }

    // Xóa hết bong bóng tin nhắn, chỉ giữ lại hàng nút tải tin cũ
    public void clearMessages() {
        recalledIds.clear();
        editedContents.clear();
        resetMessages();
    }

    private void resetMessages() {
        clearHighlight();
        bubbles.clear();
        contentPanel.removeAll();
        contentPanel.add(loadOlderRow);
        setHasMore(false);
        firstDateKey = null;
        lastDateKey = null;
        oldestMessageId = 0;
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    // Hiện hoặc ẩn nút tải tin cũ, đồng thời đưa nút về trạng thái bấm được
    private void setHasMore(boolean hasMore) {
        hasMoreMessages = hasMore;
        loadOlderRow.setVisible(hasMore);
        btnLoadOlder.setEnabled(true);
        btnLoadOlder.setText("Xem tin nhắn cũ hơn");
    }

    public boolean hasMoreMessages() {
        return hasMoreMessages;
    }

    public boolean containsMessage(int messageId) {
        return bubbles.containsKey(messageId);
    }

    // Cuộn tới tin nhắn theo ID và làm nổi bật tạm thời; trả về false nếu tin chưa được tải vào danh sách
    public boolean scrollToMessage(int messageId) {
        MessageBubblePanel bubble = bubbles.get(messageId);
        if (bubble == null) {
            return false;
        }
        clearHighlight();
        highlightedBubble = bubble;
        bubble.setHighlighted(true);

        SwingUtilities.invokeLater(() -> {
            Rectangle bounds = bubble.getBounds();
            JViewport viewport = scrollPane.getViewport();
            int targetY = Math.max(0, bounds.y - Math.max(0, (viewport.getHeight() - bounds.height) / 2));
            JScrollBar vertical = scrollPane.getVerticalScrollBar();
            vertical.setValue(Math.min(targetY, vertical.getMaximum()));
        });

        highlightTimer = new Timer(1800, e -> clearHighlight());
        highlightTimer.setRepeats(false);
        highlightTimer.start();
        return true;
    }

    private void clearHighlight() {
        if (highlightTimer != null) {
            highlightTimer.stop();
            highlightTimer = null;
        }
        if (highlightedBubble != null) {
            highlightedBubble.setHighlighted(false);
            highlightedBubble = null;
        }
    }

    // Sang ngày khác so với tin trước thì chèn vạch ngăn ghi ngày, rồi mới thêm bong bóng
    private void appendMessage(ChatMessage msg) {
        String dateKey = msg.getDateKey();
        if (!dateKey.isEmpty() && !dateKey.equals(lastDateKey)) {
            contentPanel.add(createDateSeparator(msg.getFormattedDate()));
            lastDateKey = dateKey;
        }
        contentPanel.add(createBubble(msg));

        if (oldestMessageId == 0) {
            firstDateKey = dateKey;
            oldestMessageId = msg.getId();
        }
    }

    // Nhãn ngày nằm giữa khung chat
    private JPanel createDateSeparator(String text) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 8));
        row.setOpaque(false);

        JLabel lbl = new JLabel(text) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(228, 230, 235));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(new Color(101, 103, 107));
        lbl.setBorder(BorderFactory.createEmptyBorder(3, 12, 3, 12));
        row.add(lbl);

        // Không để BoxLayout kéo giãn hàng này theo chiều cao
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    // Cuộn sau khi layout xong, nếu không sẽ chưa xuống hết
    public void scrollToBottom() {
        SwingUtilities.invokeLater(() -> {
            JScrollBar vertical = scrollPane.getVerticalScrollBar();
            vertical.setValue(vertical.getMaximum());
        });
    }
}

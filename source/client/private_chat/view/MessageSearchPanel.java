package private_chat.view;

import file_notification.model.MediaContent;
import private_chat.model.ChatMessage;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Thanh tìm kiếm tin nhắn dùng chung cho cả chat riêng và chat nhóm.
 * Hiển thị danh sách kết quả riêng bên dưới header để không ghi đè khung chat chính.
 */
public class MessageSearchPanel extends JPanel {
    private final JTextField txtKeyword = new JTextField();
    private final JButton btnSearch = new JButton("Tìm");
    private final JButton btnClose = new JButton("✕");
    private final JLabel lblStatus = new JLabel(" ");
    private final DefaultListModel<ChatMessage> listModel = new DefaultListModel<>();
    private final JList<ChatMessage> resultList = new JList<>(listModel);
    private final JScrollPane resultScrollPane;
    private final JButton btnLoadMore = new JButton("Tải thêm kết quả");
    private final JPanel resultsContainer = new JPanel(new BorderLayout(0, 4));

    private String activeKeyword = "";
    private int oldestResultId = 0;
    private boolean hasMoreResults = false;

    private BiConsumer<String, Integer> searchListener = (keyword, beforeId) -> {};
    private Consumer<ChatMessage> resultSelectListener = ignored -> {};
    private Runnable closeListener = () -> {};

    public MessageSearchPanel() {
        setLayout(new BorderLayout());
        setBackground(new Color(247, 248, 250));
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(225, 228, 232)));
        setVisible(false);

        JPanel barPanel = new JPanel(new BorderLayout(8, 0));
        barPanel.setOpaque(false);
        barPanel.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        txtKeyword.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtKeyword.putClientProperty("JTextField.placeholderText", "Tìm kiếm tin nhắn...");
        txtKeyword.addActionListener(e -> triggerNewSearch());
        txtKeyword.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    close();
                }
            }
        });

        btnSearch.setFocusPainted(false);
        btnSearch.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btnSearch.addActionListener(e -> triggerNewSearch());

        btnClose.setFocusPainted(false);
        btnClose.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        btnClose.setToolTipText("Đóng tìm kiếm");
        btnClose.addActionListener(e -> close());

        JPanel rightButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightButtons.setOpaque(false);
        rightButtons.add(btnSearch);
        rightButtons.add(btnClose);

        barPanel.add(txtKeyword, BorderLayout.CENTER);
        barPanel.add(rightButtons, BorderLayout.EAST);

        lblStatus.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblStatus.setForeground(new Color(100, 105, 112));
        lblStatus.setBorder(BorderFactory.createEmptyBorder(0, 14, 2, 14));

        resultList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        resultList.setBackground(Color.WHITE);
        resultList.setCellRenderer(new ResultCellRenderer());
        resultList.setCursor(new Cursor(Cursor.HAND_CURSOR));
        resultList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                int index = resultList.locationToIndex(e.getPoint());
                if (index >= 0 && index < listModel.size()) {
                    resultList.setSelectedIndex(index);
                    resultSelectListener.accept(listModel.getElementAt(index));
                }
            }
        });

        resultScrollPane = new JScrollPane(resultList);
        resultScrollPane.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(235, 237, 240)));
        resultScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        resultScrollPane.setPreferredSize(new Dimension(0, 165));

        btnLoadMore.setFocusPainted(false);
        btnLoadMore.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        btnLoadMore.setVisible(false);
        btnLoadMore.addActionListener(e -> {
            if (!activeKeyword.isEmpty() && oldestResultId > 0) {
                btnLoadMore.setEnabled(false);
                btnLoadMore.setText("Đang tải...");
                searchListener.accept(activeKeyword, oldestResultId);
            }
        });

        JPanel footerPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 4));
        footerPanel.setOpaque(false);
        footerPanel.add(btnLoadMore);

        resultsContainer.setOpaque(false);
        resultsContainer.add(lblStatus, BorderLayout.NORTH);
        resultsContainer.add(resultScrollPane, BorderLayout.CENTER);
        resultsContainer.add(footerPanel, BorderLayout.SOUTH);
        resultsContainer.setVisible(false);

        add(barPanel, BorderLayout.NORTH);
        add(resultsContainer, BorderLayout.CENTER);
    }

    public void setSearchListener(BiConsumer<String, Integer> listener) {
        this.searchListener = listener != null ? listener : (k, b) -> {};
    }

    public void setResultSelectListener(Consumer<ChatMessage> listener) {
        this.resultSelectListener = listener != null ? listener : ignored -> {};
    }

    public void setCloseListener(Runnable listener) {
        this.closeListener = listener != null ? listener : () -> {};
    }

    public void open() {
        setVisible(true);
        revalidate();
        repaint();
        SwingUtilities.invokeLater(() -> {
            txtKeyword.requestFocusInWindow();
            txtKeyword.selectAll();
        });
    }

    public void close() {
        reset();
        closeListener.run();
    }

    public void toggle() {
        if (isVisible()) {
            close();
        } else {
            open();
        }
    }

    public void reset() {
        activeKeyword = "";
        oldestResultId = 0;
        hasMoreResults = false;
        txtKeyword.setText("");
        listModel.clear();
        lblStatus.setText(" ");
        btnLoadMore.setVisible(false);
        btnLoadMore.setEnabled(true);
        btnLoadMore.setText("Tải thêm kết quả");
        resultsContainer.setVisible(false);
        setVisible(false);
        revalidate();
        repaint();
    }

    public String getActiveKeyword() {
        return activeKeyword;
    }

    public int getResultCount() {
        return listModel.size();
    }

    public void triggerSearch(String keyword) {
        txtKeyword.setText(keyword != null ? keyword : "");
        if (!isVisible()) {
            setVisible(true);
        }
        triggerNewSearch();
    }

    private void triggerNewSearch() {
        String keyword = txtKeyword.getText().trim();
        if (keyword.isEmpty()) {
            activeKeyword = "";
            listModel.clear();
            lblStatus.setText("Nhập từ khóa để tìm kiếm tin nhắn");
            resultScrollPane.setVisible(false);
            btnLoadMore.setVisible(false);
            resultsContainer.setVisible(true);
            revalidate();
            repaint();
            return;
        }
        activeKeyword = keyword;
        oldestResultId = 0;
        hasMoreResults = false;
        listModel.clear();
        lblStatus.setText("Đang tìm kiếm \"" + keyword + "\"...");
        resultScrollPane.setVisible(false);
        btnLoadMore.setVisible(false);
        resultsContainer.setVisible(true);
        revalidate();
        repaint();
        searchListener.accept(keyword, 0);
    }

    public void setResults(String keyword, List<ChatMessage> results, int beforeId, boolean hasMore) {
        if (keyword == null || !keyword.equalsIgnoreCase(activeKeyword)) {
            return;
        }
        if (beforeId <= 0) {
            listModel.clear();
            oldestResultId = 0;
        }
        if (results != null) {
            for (ChatMessage msg : results) {
                listModel.addElement(msg);
                if (oldestResultId == 0 || msg.getId() < oldestResultId) {
                    oldestResultId = msg.getId();
                }
            }
        }
        hasMoreResults = hasMore;
        updateStatusView();
    }

    public void showError(String message) {
        if (!isVisible()) return;
        lblStatus.setText(message != null && !message.isEmpty() ? message : "Tìm kiếm thất bại");
        btnLoadMore.setEnabled(true);
        btnLoadMore.setText("Tải thêm kết quả");
        resultsContainer.setVisible(true);
        revalidate();
        repaint();
    }

    public void removeMessage(int messageId) {
        boolean removed = false;
        for (int i = listModel.size() - 1; i >= 0; i--) {
            if (listModel.get(i).getId() == messageId) {
                listModel.remove(i);
                removed = true;
            }
        }
        if (removed && !activeKeyword.isEmpty()) {
            updateStatusView();
        }
    }

    public void updateMessage(int messageId, String newContent) {
        if (activeKeyword.isEmpty()) return;
        String lowerKeyword = activeKeyword.toLowerCase(Locale.ROOT);
        boolean changed = false;
        for (int i = listModel.size() - 1; i >= 0; i--) {
            ChatMessage msg = listModel.get(i);
            if (msg.getId() == messageId) {
                msg.edit(newContent);
                if (newContent == null || !newContent.toLowerCase(Locale.ROOT).contains(lowerKeyword)) {
                    listModel.remove(i);
                } else {
                    listModel.set(i, msg);
                }
                changed = true;
            }
        }
        if (changed) {
            updateStatusView();
        }
    }

    private void updateStatusView() {
        int count = listModel.size();
        if (count == 0) {
            lblStatus.setText("Không tìm thấy tin nhắn nào cho \"" + activeKeyword + "\"");
            resultScrollPane.setVisible(false);
        } else {
            String suffix = hasMoreResults ? "+" : "";
            lblStatus.setText("Tìm thấy " + count + suffix + " kết quả cho \"" + activeKeyword
                    + "\" (bấm vào tin nhắn để đi tới)");
            int visibleRows = Math.min(count, 4);
            resultScrollPane.setPreferredSize(new Dimension(0, Math.max(58, visibleRows * 48)));
            resultScrollPane.setVisible(true);
        }
        btnLoadMore.setVisible(hasMoreResults && count > 0);
        btnLoadMore.setEnabled(true);
        btnLoadMore.setText("Tải thêm kết quả");
        resultsContainer.setVisible(true);
        revalidate();
        repaint();
    }

    private class ResultCellRenderer extends JPanel implements ListCellRenderer<ChatMessage> {
        private final JLabel lblMeta = new JLabel();
        private final JLabel lblPreview = new JLabel();

        ResultCellRenderer() {
            setLayout(new BorderLayout(0, 2));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(242, 244, 247)),
                    BorderFactory.createEmptyBorder(6, 14, 6, 14)));
            setOpaque(true);

            lblMeta.setFont(new Font("Segoe UI", Font.BOLD, 11));
            lblMeta.setForeground(new Color(80, 90, 105));

            lblPreview.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            lblPreview.setForeground(new Color(28, 30, 33));

            add(lblMeta, BorderLayout.NORTH);
            add(lblPreview, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends ChatMessage> list, ChatMessage msg,
                int index, boolean isSelected, boolean cellHasFocus) {
            setBackground(isSelected ? new Color(232, 243, 255) : Color.WHITE);

            String sender = msg.isMine() ? "Bạn" : msg.getSenderName();
            String date = msg.getFormattedDate();
            String time = msg.getFormattedTime();
            String when = date.isEmpty() ? time : (time.isEmpty() ? date : date + " " + time);
            lblMeta.setText(sender + (when.isEmpty() ? "" : " • " + when));

            String preview = buildPreviewText(msg);
            lblPreview.setText("<html>" + highlightKeyword(preview, activeKeyword) + "</html>");
            return this;
        }
    }

    private static String buildPreviewText(ChatMessage msg) {
        MediaContent media = MediaContent.parse(msg.getContent());
        if (media != null && media.isMedia()) {
            String prefix;
            if (media.isImage()) prefix = "[Hình ảnh] ";
            else if (media.isAudio()) prefix = "[Ghi âm] ";
            else if (media.isVideo()) prefix = "[Video] ";
            else prefix = "[Tệp] ";

            String fileName = media.getFileName() != null ? media.getFileName() : "";
            String caption = media.getCaption() != null ? media.getCaption().trim() : "";
            return caption.isEmpty() ? prefix + fileName : prefix + fileName + " — " + caption;
        }
        String text = msg.getContent() != null ? msg.getContent().replace('\n', ' ') : "";
        return text.length() > 120 ? text.substring(0, 117) + "..." : text;
    }

    private static String highlightKeyword(String text, String keyword) {
        if (text == null || text.isEmpty()) return "";
        if (keyword == null || keyword.isEmpty()) return escapeHtml(text);

        String lowerText = text.toLowerCase(Locale.ROOT);
        String lowerKey = keyword.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        int from = 0;
        int keyLen = lowerKey.length();
        while (from < text.length()) {
            int idx = lowerText.indexOf(lowerKey, from);
            if (idx < 0) {
                sb.append(escapeHtml(text.substring(from)));
                break;
            }
            sb.append(escapeHtml(text.substring(from, idx)));
            int end = Math.min(text.length(), idx + keyLen);
            sb.append("<span style='background:#FFF3A3;color:#111;'><b>")
                    .append(escapeHtml(text.substring(idx, end)))
                    .append("</b></span>");
            from = end;
        }
        return sb.toString();
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}

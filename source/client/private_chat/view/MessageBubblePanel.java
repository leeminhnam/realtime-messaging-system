package private_chat.view;

import file_notification.audio.AudioPlayer;
import file_notification.controller.FileClientManager;
import file_notification.model.MediaContent;
import file_notification.view.ImageViewerDialog;
import private_chat.model.ChatMessage;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.function.Consumer;

public class MessageBubblePanel extends JPanel {

    private static final int MAX_TEXT_WIDTH = 340;

    // Có hiện tên người gửi phía trên tin nhắn của người khác không (chat nhóm)
    private final boolean showSender;
    private final ChatMessage message;
    private final Consumer<ChatMessage> recallListener;
    private final Consumer<ChatMessage> editListener;
    private final Consumer<ChatMessage> replyListener;
    private final Consumer<Integer> replyClickListener;
    private JLabel lblSender;
    private JLabel lblReplySender;
    private boolean playingAudio;
    private boolean highlighted;
    private ImageViewerDialog imageViewer;

    public MessageBubblePanel(ChatMessage msg) {
        this(msg, false);
    }

    public MessageBubblePanel(ChatMessage msg, boolean showSender) {
        this(msg, showSender, ignored -> {}, ignored -> {}, ignored -> {}, ignored -> {});
    }

    public MessageBubblePanel(ChatMessage msg, boolean showSender, Consumer<ChatMessage> recallListener) {
        this(msg, showSender, recallListener, ignored -> {}, ignored -> {}, ignored -> {});
    }

    public MessageBubblePanel(ChatMessage msg, boolean showSender,
            Consumer<ChatMessage> recallListener, Consumer<ChatMessage> editListener) {
        this(msg, showSender, recallListener, editListener, ignored -> {}, ignored -> {});
    }

    public MessageBubblePanel(ChatMessage msg, boolean showSender,
            Consumer<ChatMessage> recallListener, Consumer<ChatMessage> editListener,
            Consumer<ChatMessage> replyListener, Consumer<Integer> replyClickListener) {
        this.showSender = showSender;
        this.message = msg;
        this.recallListener = recallListener != null ? recallListener : ignored -> {};
        this.editListener = editListener != null ? editListener : ignored -> {};
        this.replyListener = replyListener != null ? replyListener : ignored -> {};
        this.replyClickListener = replyClickListener != null ? replyClickListener : ignored -> {};
        setOpaque(false);
        setLayout(new FlowLayout(msg.isMine() ? FlowLayout.RIGHT : FlowLayout.LEFT, 14, 4));
        render();
    }

    public int getMessageId() {
        return message.getId();
    }

    public int getReplyToMessageId() {
        return message.getReplyToMessageId();
    }

    public void setHighlighted(boolean highlighted) {
        if (this.highlighted != highlighted) {
            this.highlighted = highlighted;
            repaint();
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        if (highlighted) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.HIGHLIGHT_BG);
            g2.fillRoundRect(4, 0, Math.max(0, getWidth() - 8), getHeight(), 14, 14);
            g2.dispose();
        }
        super.paintComponent(g);
    }

    public void recall() {
        message.recall();
        if (playingAudio) AudioPlayer.getInstance().stop();
        if (imageViewer != null) imageViewer.dispose();
        removeAll();
        setComponentPopupMenu(null);
        render();
        revalidate();
        repaint();
    }

    public void edit(String newContent) {
        if (message.isRecalled()) return;
        message.edit(newContent);
        removeAll();
        setComponentPopupMenu(null);
        render();
        revalidate();
        repaint();
    }

    public void updateSenderName(String username, String fullName) {
        if (username == null) return;
        boolean updated = false;
        if (username.equalsIgnoreCase(message.getSender())) {
            message.setSenderName(fullName);
            if (lblSender != null) {
                lblSender.setText(message.getSenderName());
                updated = true;
            }
        }
        if (message.hasReply() && !message.isReplyToMine()
                && username.equalsIgnoreCase(message.getReplyToSender())) {
            message.setReplyToSenderName(fullName);
            if (lblReplySender != null) {
                lblReplySender.setText("↩ " + message.getReplyToDisplaySender());
                updated = true;
            }
        }
        if (updated) {
            revalidate();
            repaint();
        }
    }

    public void markReplyTargetRecalled() {
        if (message.isRecalled() || !message.hasReply()) return;
        message.markReplyTargetRecalled();
        removeAll();
        setComponentPopupMenu(null);
        render();
        revalidate();
        repaint();
    }

    public void updateReplyTargetContent(String newContent) {
        if (message.isRecalled() || !message.hasReply() || message.isReplyToRecalled()) return;
        message.updateReplyTargetContent(newContent);
        removeAll();
        setComponentPopupMenu(null);
        render();
        revalidate();
        repaint();
    }

    private void render() {
        lblSender = null;
        lblReplySender = null;
        if (message.isRecalled()) {
            add(createTextBubble(message, message.isMine()));
            return;
        }
        MediaContent media = MediaContent.parse(message.getContent());
        boolean isMedia = media != null && media.isMedia();
        add(isMedia
                ? createMediaBubble(message, media, message.isMine())
                : createTextBubble(message, message.isMine()));
        if (message.getId() > 0) {
            JPopupMenu menu = new JPopupMenu();
            JMenuItem replyItem = new JMenuItem("Trả lời");
            replyItem.setFont(Theme.font(13));
            replyItem.addActionListener(e -> replyListener.accept(message));
            menu.add(replyItem);
            if (message.isMine()) {
                if (!isMedia) {
                    JMenuItem editItem = new JMenuItem("Chỉnh sửa");
                    editItem.setFont(Theme.font(13));
                    editItem.addActionListener(e -> editListener.accept(message));
                    menu.add(editItem);
                }
                JMenuItem recallItem = new JMenuItem("Thu hồi");
                recallItem.setFont(Theme.font(13));
                recallItem.setForeground(Theme.DANGER);
                recallItem.addActionListener(e -> recallListener.accept(message));
                menu.add(recallItem);
            }
            installPopupMenu(this, menu);
        }
    }

    private void installPopupMenu(JComponent component, JPopupMenu menu) {
        component.setComponentPopupMenu(menu);
        for (Component child : component.getComponents()) {
            if (child instanceof JComponent) installPopupMenu((JComponent) child, menu);
        }
    }

    /** Tạo hình bo góc bất đối xứng kiểu bong bóng chat hiện đại (góc đuôi nhọn nhẹ hơn). */
    private static Shape createBubbleShape(int w, int h, boolean isMine) {
        int r = 16;
        int tail = 5;
        int tl = r;
        int tr = r;
        int br = isMine ? tail : r;
        int bl = isMine ? r : tail;

        Path2D p = new Path2D.Double();
        p.moveTo(tl, 0);
        p.lineTo(w - tr, 0);
        p.quadTo(w, 0, w, tr);
        p.lineTo(w, h - br);
        p.quadTo(w, h, w - br, h);
        p.lineTo(bl, h);
        p.quadTo(0, h, 0, h - bl);
        p.lineTo(0, tl);
        p.quadTo(0, 0, tl, 0);
        p.closePath();
        return p;
    }

    // Bong bóng cho tin nhắn chữ
    private JPanel createTextBubble(ChatMessage msg, boolean isMine) {
        boolean recalled = msg.isRecalled();
        Color timeColor = recalled
                ? Theme.TEXT_MUTED
                : (isMine ? new Color(224, 231, 255) : Theme.TEXT_MUTED);

        JPanel bubbleBox = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Shape shape = createBubbleShape(getWidth() - 1, getHeight() - 1, isMine);
                if (recalled) {
                    g2.setColor(Theme.BG_SUBTLE);
                    g2.fill(shape);
                    g2.setColor(Theme.BORDER_STRONG);
                    g2.draw(shape);
                } else if (isMine) {
                    GradientPaint gp = new GradientPaint(
                            0, 0, Theme.PRIMARY, getWidth(), getHeight(), Theme.PRIMARY_BLUE);
                    g2.setPaint(gp);
                    g2.fill(shape);
                } else {
                    g2.setColor(Theme.BG_SURFACE);
                    g2.fill(shape);
                    g2.setColor(Theme.BORDER);
                    g2.draw(shape);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        bubbleBox.setOpaque(false);
        bubbleBox.setLayout(new BoxLayout(bubbleBox, BoxLayout.Y_AXIS));
        bubbleBox.setBorder(BorderFactory.createEmptyBorder(9, 14, 7, 14));

        // Tính chiều rộng tự nhiên để tin nhắn ngắn ôm gọn chữ, chỉ xuống dòng khi dài quá MAX_TEXT_WIDTH
        String rawText = recalled ? "Tin nhắn đã được thu hồi" : (msg.getContent() != null ? msg.getContent() : "");
        Font contentFont = recalled ? Theme.fontItalic(13) : Theme.font(13);
        boolean wrapNeeded = exceedsMaxWidth(rawText, contentFont, MAX_TEXT_WIDTH);

        String safeContent = recalled
                ? "<i>Tin nhắn đã được thu hồi</i>"
                : escapeHtml(rawText).replace("\n", "<br/>");
        String textColorHex = recalled ? "#64748B" : (isMine ? "#FFFFFF" : "#0F172A");
        String widthRule = wrapNeeded ? ("width: " + MAX_TEXT_WIDTH + "px; ") : "";
        String htmlText = "<html><body style='" + widthRule
                + "font-family: Segoe UI, sans-serif; font-size: 10.5pt; color: " + textColorHex + ";'>"
                + safeContent + "</body></html>";

        JLabel lblContent = new JLabel(htmlText);
        lblContent.setFont(contentFont);
        lblContent.setAlignmentX(Component.LEFT_ALIGNMENT);

        String timeStr = msg.getFormattedTime();
        String metaStr = !recalled && msg.isEdited()
                ? (timeStr.isEmpty() ? "đã chỉnh sửa" : timeStr + " • đã chỉnh sửa")
                : timeStr;

        // Chat nhóm: hiện tên người gửi phía trên tin nhắn của người khác
        if (showSender && !isMine) {
            lblSender = new JLabel(msg.getSenderName());
            lblSender.setFont(Theme.fontBold(11));
            lblSender.setForeground(Theme.avatarColor(msg.getSender()));
            lblSender.setAlignmentX(Component.LEFT_ALIGNMENT);
            bubbleBox.add(lblSender);
            bubbleBox.add(Box.createVerticalStrut(3));
        }

        // Khối trích dẫn tin nhắn gốc nếu đang trả lời
        if (!recalled && msg.hasReply()) {
            bubbleBox.add(createReplyQuotePanel(msg, isMine, false));
            bubbleBox.add(Box.createVerticalStrut(6));
        }

        bubbleBox.add(lblContent);

        if (!metaStr.isEmpty()) {
            JPanel metaRow = new JPanel(new BorderLayout());
            metaRow.setOpaque(false);
            metaRow.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel lblTime = new JLabel(metaStr);
            lblTime.setFont(Theme.font(11));
            lblTime.setForeground(timeColor);
            lblTime.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 2));
            metaRow.add(lblTime, isMine ? BorderLayout.EAST : BorderLayout.WEST);

            bubbleBox.add(Box.createVerticalStrut(4));
            bubbleBox.add(metaRow);
        }

        return bubbleBox;
    }

    private boolean exceedsMaxWidth(String text, Font font, int maxWidth) {
        if (text == null || text.isEmpty()) return false;
        FontMetrics fm = getFontMetrics(font);
        if (fm == null) return text.length() > 46;
        for (String line : text.split("\n", -1)) {
            if (fm.stringWidth(line) > maxWidth) {
                return true;
            }
        }
        return false;
    }

    // Khối trích dẫn tin nhắn gốc, bấm chuột trái để cuộn tới tin nhắn được trả lời
    private JPanel createReplyQuotePanel(ChatMessage msg, boolean isMine, boolean isMediaCard) {
        boolean darkSurface = isMine && !isMediaCard;
        Color bgColor = darkSurface
                ? new Color(255, 255, 255, 42)
                : (isMine ? Theme.BG_PRIMARY_TINT : Theme.BG_SUBTLE);
        Color barColor = darkSurface ? new Color(255, 255, 255, 230) : Theme.PRIMARY;
        Color titleColor = darkSurface ? Color.WHITE : Theme.PRIMARY;
        Color previewColor = darkSurface ? new Color(238, 242, 255) : Theme.TEXT_SECONDARY;

        JPanel quotePanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bgColor);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(barColor);
                g2.fillRoundRect(0, 0, 3, getHeight(), 3, 3);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        quotePanel.setOpaque(false);
        quotePanel.setLayout(new BoxLayout(quotePanel, BoxLayout.Y_AXIS));
        quotePanel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        quotePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        quotePanel.setCursor(new Cursor(Cursor.HAND_CURSOR));
        quotePanel.setToolTipText("Bấm để đi tới tin nhắn gốc");

        lblReplySender = new JLabel("↩ " + msg.getReplyToDisplaySender());
        lblReplySender.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        lblReplySender.setForeground(titleColor);
        lblReplySender.setAlignmentX(Component.LEFT_ALIGNMENT);

        String previewText = msg.getReplyPreviewText(60);
        JLabel lblReplyPreview = new JLabel(msg.isReplyToRecalled()
                ? "<html><i>" + escapeHtml(previewText) + "</i></html>"
                : previewText);
        lblReplyPreview.setFont(msg.isReplyToRecalled() ? Theme.fontItalic(11) : Theme.font(11));
        lblReplyPreview.setForeground(previewColor);
        lblReplyPreview.setAlignmentX(Component.LEFT_ALIGNMENT);

        quotePanel.add(lblReplySender);
        quotePanel.add(Box.createVerticalStrut(2));
        quotePanel.add(lblReplyPreview);

        MouseAdapter jumpAdapter = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && msg.getReplyToMessageId() > 0) {
                    replyClickListener.accept(msg.getReplyToMessageId());
                }
            }
        };
        quotePanel.addMouseListener(jumpAdapter);
        lblReplySender.addMouseListener(jumpAdapter);
        lblReplyPreview.addMouseListener(jumpAdapter);

        return quotePanel;
    }

    // Bong bóng cho tệp: ảnh, ghi âm, video hoặc tài liệu
    private JPanel createMediaBubble(ChatMessage msg, MediaContent media, boolean isMine) {
        Color bubbleBg = isMine ? Theme.BG_SELECTED : Theme.BG_SURFACE;
        Color borderColor = isMine ? Theme.BG_PRIMARY_TINT : Theme.BORDER;

        JPanel card = new JPanel(new BorderLayout(8, 8)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Shape shape = createBubbleShape(getWidth() - 1, getHeight() - 1, isMine);
                g2.setColor(bubbleBg);
                g2.fill(shape);
                g2.setColor(borderColor);
                g2.draw(shape);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        card.setOpaque(false);
        card.setBorder(BorderFactory.createEmptyBorder(11, 13, 9, 13));

        boolean hasHeaderSender = showSender && !isMine;
        boolean hasReplyQuote = !msg.isRecalled() && msg.hasReply();
        if (hasHeaderSender || hasReplyQuote) {
            JPanel topBox = new JPanel();
            topBox.setLayout(new BoxLayout(topBox, BoxLayout.Y_AXIS));
            topBox.setOpaque(false);
            if (hasHeaderSender) {
                lblSender = new JLabel(msg.getSenderName());
                lblSender.setFont(Theme.fontBold(11));
                lblSender.setForeground(Theme.avatarColor(msg.getSender()));
                lblSender.setAlignmentX(Component.LEFT_ALIGNMENT);
                topBox.add(lblSender);
                if (hasReplyQuote) {
                    topBox.add(Box.createVerticalStrut(4));
                }
            }
            if (hasReplyQuote) {
                topBox.add(createReplyQuotePanel(msg, isMine, true));
            }
            card.add(topBox, BorderLayout.NORTH);
        }

        if (media.isImage()) {
            buildImageCard(card, media);
        } else if (media.isAudio()) {
            buildAudioCard(card, media);
        } else if (media.isVideo()) {
            buildVideoCard(card, media);
        } else {
            buildFileCard(card, media);
        }

        // Giờ gửi
        String timeStr = msg.getFormattedTime();
        if (!timeStr.isEmpty()) {
            JLabel lblTime = new JLabel(timeStr);
            lblTime.setFont(Theme.font(11));
            lblTime.setForeground(Theme.TEXT_MUTED);
            lblTime.setHorizontalAlignment(isMine ? SwingConstants.RIGHT : SwingConstants.LEFT);
            card.add(lblTime, BorderLayout.SOUTH);
        }

        return card;
    }

    // Ảnh
    private void buildImageCard(JPanel card, MediaContent media) {
        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setOpaque(false);

        JLabel lblThumb = new JLabel("Đang tải ảnh...", Icons.image(20, Theme.TEXT_MUTED), SwingConstants.CENTER);
        lblThumb.setFont(Theme.fontItalic(12));
        lblThumb.setForeground(Theme.TEXT_SECONDARY);
        lblThumb.setPreferredSize(new Dimension(240, 148));
        lblThumb.setAlignmentX(Component.CENTER_ALIGNMENT);
        lblThumb.setOpaque(true);
        lblThumb.setBackground(Theme.BG_SUBTLE);
        lblThumb.setBorder(BorderFactory.createLineBorder(Theme.BORDER, 1));
        lblThumb.setCursor(new Cursor(Cursor.HAND_CURSOR));

        centerPanel.add(lblThumb);

        // Tên tệp và nút lưu
        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        JLabel lblName = new JLabel(media.getFileName() + " • " + media.getFormattedFileSize(),
                Icons.image(14, Theme.PRIMARY), SwingConstants.LEFT);
        lblName.setFont(Theme.font(11));
        lblName.setForeground(Theme.TEXT_SECONDARY);

        JButton btnSave = UiComponents.createSecondaryButton("Lưu");
        btnSave.setIcon(Icons.download(13, Theme.PRIMARY));
        btnSave.setFont(Theme.fontBold(11));
        btnSave.setMargin(new Insets(4, 9, 4, 10));

        footer.add(lblName, BorderLayout.CENTER);
        footer.add(btnSave, BorderLayout.EAST);

        centerPanel.add(Box.createVerticalStrut(7));
        centerPanel.add(footer);

        card.add(centerPanel, BorderLayout.CENTER);

        // Ảnh được tải sau, có dữ liệu rồi mới vẽ
        FileClientManager.getInstance().getFileData(media.getFileId(), imageBytes -> {
            if (message.isRecalled()) return;
            try {
                BufferedImage original = ImageIO.read(new ByteArrayInputStream(imageBytes));
                if (original != null) {
                    int maxW = 260, maxH = 180;
                    double scale = Math.min((double) maxW / original.getWidth(), (double) maxH / original.getHeight());
                    int w = Math.max(1, (int) (original.getWidth() * Math.min(1.0, scale)));
                    int h = Math.max(1, (int) (original.getHeight() * Math.min(1.0, scale)));

                    Image scaled = original.getScaledInstance(w, h, Image.SCALE_SMOOTH);
                    lblThumb.setText("");
                    lblThumb.setOpaque(false);
                    lblThumb.setPreferredSize(new Dimension(w, h));
                    lblThumb.setIcon(new ImageIcon(scaled));
                    lblThumb.revalidate();
                    lblThumb.repaint();

                    lblThumb.addMouseListener(new MouseAdapter() {
                        @Override
                        public void mouseClicked(MouseEvent e) {
                            if (!SwingUtilities.isLeftMouseButton(e) || message.isRecalled()) return;
                            Frame topFrame = (Frame) SwingUtilities.getWindowAncestor(card);
                            imageViewer = new ImageViewerDialog(topFrame, media.getFileId(), imageBytes, media.getFileName());
                            imageViewer.setVisible(true);
                        }
                    });

                    btnSave.addActionListener(e -> {
                        if (message.isRecalled()) return;
                        FileClientManager.getInstance().saveFileToDisk(card, media.getFileId(), media.getFileName(), imageBytes);
                    });
                }
            } catch (Exception ex) {
                lblThumb.setText("Lỗi nạp ảnh");
            }
        });
    }

    // Ghi âm
    private void buildAudioCard(JPanel card, MediaContent media) {
        JPanel center = new JPanel(new BorderLayout(10, 4));
        center.setOpaque(false);
        center.setPreferredSize(new Dimension(285, 50));

        JButton btnPlay = UiComponents.createPrimaryButton("Phát");
        btnPlay.setIcon(Icons.play(12, Color.WHITE));
        btnPlay.setIconTextGap(6);
        btnPlay.setFont(Theme.fontBold(12));
        btnPlay.setMargin(new Insets(6, 11, 6, 12));

        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);

        JLabel lblTitle = new JLabel("Tin nhắn thoại (" + media.getFormattedDuration() + ")",
                Icons.microphone(14, Theme.PRIMARY), SwingConstants.LEFT);
        lblTitle.setFont(Theme.fontBold(12));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Dung lượng: " + media.getFormattedFileSize());
        lblSub.setFont(Theme.font(11));
        lblSub.setForeground(Theme.TEXT_SECONDARY);

        infoPanel.add(Box.createVerticalGlue());
        infoPanel.add(lblTitle);
        infoPanel.add(Box.createVerticalStrut(2));
        infoPanel.add(lblSub);
        infoPanel.add(Box.createVerticalGlue());

        JButton btnSave = UiComponents.createIconButton(Icons.download(16, Theme.TEXT_SECONDARY), "Lưu tệp âm thanh", 34);

        center.add(btnPlay, BorderLayout.WEST);
        center.add(infoPanel, BorderLayout.CENTER);
        center.add(btnSave, BorderLayout.EAST);

        card.add(center, BorderLayout.CENTER);

        btnPlay.addActionListener(e -> {
            if (AudioPlayer.getInstance().isPlaying()) {
                AudioPlayer.getInstance().stop();
                btnPlay.setIcon(Icons.play(12, Color.WHITE));
                btnPlay.setText("Phát");
            } else {
                btnPlay.setIcon(null);
                btnPlay.setText("Đang tải...");
                FileClientManager.getInstance().getFileData(media.getFileId(), wavBytes -> {
                    if (message.isRecalled()) return;
                    btnPlay.setIcon(Icons.pause(12, Color.WHITE));
                    btnPlay.setText("Dừng");
                    AudioPlayer.getInstance().playFile(media.getFileId(), wavBytes, () -> {
                        playingAudio = false;
                        SwingUtilities.invokeLater(() -> {
                            btnPlay.setIcon(Icons.play(12, Color.WHITE));
                            btnPlay.setText("Phát");
                        });
                    });
                    playingAudio = AudioPlayer.getInstance().isPlaying();
                });
            }
        });

        btnSave.addActionListener(e -> {
            FileClientManager.getInstance().getFileData(media.getFileId(), wavBytes -> {
                if (message.isRecalled()) return;
                FileClientManager.getInstance().saveFileToDisk(card, media.getFileId(), media.getFileName(), wavBytes);
            });
        });
    }

    // Video
    private void buildVideoCard(JPanel card, MediaContent media) {
        JPanel center = new JPanel(new BorderLayout(10, 4));
        center.setOpaque(false);
        center.setPreferredSize(new Dimension(300, 52));

        JPanel iconBadge = createMediaIconBadge(Icons.video(20, Theme.PRIMARY));

        JPanel info = new JPanel();
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setOpaque(false);

        String shortName = media.getFileName();
        if (shortName.length() > 22) {
            shortName = shortName.substring(0, 19) + "...";
        }
        JLabel lblTitle = new JLabel(shortName);
        lblTitle.setFont(Theme.fontBold(13));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Video • " + media.getFormattedFileSize());
        lblSub.setFont(Theme.font(11));
        lblSub.setForeground(Theme.TEXT_SECONDARY);

        info.add(Box.createVerticalGlue());
        info.add(lblTitle);
        info.add(Box.createVerticalStrut(2));
        info.add(lblSub);
        info.add(Box.createVerticalGlue());

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 6));
        btnPanel.setOpaque(false);

        JButton btnOpen = UiComponents.createPrimaryButton("Xem");
        btnOpen.setIcon(Icons.play(11, Color.WHITE));
        btnOpen.setIconTextGap(5);
        btnOpen.setFont(Theme.fontBold(11));
        btnOpen.setMargin(new Insets(5, 10, 5, 11));

        JButton btnSave = UiComponents.createIconButton(Icons.download(16, Theme.TEXT_SECONDARY), "Lưu video về máy", 32);

        btnPanel.add(btnOpen);
        btnPanel.add(btnSave);

        center.add(iconBadge, BorderLayout.WEST);
        center.add(info, BorderLayout.CENTER);
        center.add(btnPanel, BorderLayout.EAST);

        card.add(center, BorderLayout.CENTER);

        btnOpen.addActionListener(e -> {
            btnOpen.setIcon(null);
            btnOpen.setText("...");
            FileClientManager.getInstance().getFileData(media.getFileId(), videoBytes -> {
                if (message.isRecalled()) return;
                btnOpen.setIcon(Icons.play(11, Color.WHITE));
                btnOpen.setText("Xem");
                FileClientManager.getInstance().openVideo(card, media.getFileName(), videoBytes);
            });
        });

        btnSave.addActionListener(e -> {
            FileClientManager.getInstance().getFileData(media.getFileId(), videoBytes -> {
                if (message.isRecalled()) return;
                FileClientManager.getInstance().saveFileToDisk(card, media.getFileId(), media.getFileName(), videoBytes);
            });
        });
    }

    // Tài liệu và các tệp khác
    private void buildFileCard(JPanel card, MediaContent media) {
        JPanel center = new JPanel(new BorderLayout(10, 4));
        center.setOpaque(false);
        center.setPreferredSize(new Dimension(295, 50));

        JPanel iconBadge = createMediaIconBadge(Icons.fileDoc(20, Theme.PRIMARY));

        JPanel info = new JPanel();
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        info.setOpaque(false);

        String shortName = media.getFileName();
        if (shortName.length() > 22) {
            shortName = shortName.substring(0, 19) + "...";
        }
        JLabel lblTitle = new JLabel(shortName);
        lblTitle.setFont(Theme.fontBold(13));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Tệp tin • " + media.getFormattedFileSize());
        lblSub.setFont(Theme.font(11));
        lblSub.setForeground(Theme.TEXT_SECONDARY);

        info.add(Box.createVerticalGlue());
        info.add(lblTitle);
        info.add(Box.createVerticalStrut(2));
        info.add(lblSub);
        info.add(Box.createVerticalGlue());

        JButton btnDownload = UiComponents.createSecondaryButton("Tải về");
        btnDownload.setIcon(Icons.download(13, Theme.PRIMARY));
        btnDownload.setIconTextGap(5);
        btnDownload.setFont(Theme.fontBold(11));
        btnDownload.setMargin(new Insets(5, 10, 5, 11));

        JPanel rightBox = new JPanel(new GridBagLayout());
        rightBox.setOpaque(false);
        rightBox.add(btnDownload);

        center.add(iconBadge, BorderLayout.WEST);
        center.add(info, BorderLayout.CENTER);
        center.add(rightBox, BorderLayout.EAST);

        card.add(center, BorderLayout.CENTER);

        btnDownload.addActionListener(e -> {
            btnDownload.setIcon(null);
            btnDownload.setText("Đang tải...");
            FileClientManager.getInstance().getFileData(media.getFileId(), fileBytes -> {
                if (message.isRecalled()) return;
                btnDownload.setIcon(Icons.download(13, Theme.PRIMARY));
                btnDownload.setText("Tải về");
                FileClientManager.getInstance().saveFileToDisk(card, media.getFileId(), media.getFileName(), fileBytes);
            });
        });
    }

    private JPanel createMediaIconBadge(Icon icon) {
        JPanel badge = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_PRIMARY_TINT);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
            }
        };
        badge.setOpaque(false);
        badge.setPreferredSize(new Dimension(42, 42));
        badge.add(new JLabel(icon));
        return badge;
    }

    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}

package private_chat.view;

import private_chat.model.ChatPartner;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;

public class PrivateChatPanel extends JPanel {
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardsPanel = new JPanel(cardLayout);

    private final ChatHeaderPanel headerPanel = new ChatHeaderPanel();
    private final MessageListPanel messageListPanel = new MessageListPanel();
    private final ChatInputPanel inputPanel = new ChatInputPanel();

    private static final String CARD_PLACEHOLDER = "PLACEHOLDER";
    private static final String CARD_CHAT = "CHAT";

    public PrivateChatPanel() {
        setLayout(new BorderLayout());
        setBackground(Theme.BG_CHAT);

        // Màn hình chờ tinh tế khi chưa chọn ai để chat
        JPanel placeholderPanel = UiComponents.createEmptyStatePanel(
                "Bắt đầu cuộc trò chuyện",
                "Chọn một người dùng ở danh sách bên trái để nhắn tin ngay",
                false);

        // Khung chat: header, danh sách tin và ô nhập
        JPanel activeChatPanel = new JPanel(new BorderLayout());
        activeChatPanel.setBackground(Theme.BG_CHAT);
        activeChatPanel.add(headerPanel, BorderLayout.NORTH);
        activeChatPanel.add(messageListPanel, BorderLayout.CENTER);
        activeChatPanel.add(inputPanel, BorderLayout.SOUTH);

        cardsPanel.add(placeholderPanel, CARD_PLACEHOLDER);
        cardsPanel.add(activeChatPanel, CARD_CHAT);

        add(cardsPanel, BorderLayout.CENTER);

        showPlaceholder();
    }

    public void showPlaceholder() {
        inputPanel.cancelEdit();
        inputPanel.cancelReply();
        cardLayout.show(cardsPanel, CARD_PLACEHOLDER);
    }

    public void showChat(ChatPartner partner) {
        headerPanel.setPartner(partner);
        cardLayout.show(cardsPanel, CARD_CHAT);
        inputPanel.focusInput();
    }

    public ChatHeaderPanel getHeaderPanel() {
        return headerPanel;
    }

    public MessageListPanel getMessageListPanel() {
        return messageListPanel;
    }

    public ChatInputPanel getInputPanel() {
        return inputPanel;
    }

    public String getCurrentPartnerUsername() {
        ChatPartner partner = headerPanel.getCurrentPartner();
        return partner != null ? partner.getUsername() : null;
    }
}

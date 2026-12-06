package group_chat.view;

import group_chat.model.GroupItem;
import private_chat.view.ChatInputPanel;
import private_chat.view.MessageListPanel;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;

public class GroupChatPanel extends JPanel {
    private static final String CARD_PLACEHOLDER = "PLACEHOLDER";
    private static final String CARD_CHAT = "CHAT";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cardsPanel = new JPanel(cardLayout);

    private final UiComponents.AvatarBadge avatar = new UiComponents.AvatarBadge(42);
    private final JLabel lblName = new JLabel();
    private final JLabel lblInfo = new JLabel();
    private final JButton btnMembers;
    private final MessageListPanel messageListPanel = new MessageListPanel();
    private final ChatInputPanel inputPanel = new ChatInputPanel();

    private GroupItem currentGroup;

    public GroupChatPanel() {
        setLayout(new BorderLayout());
        setBackground(Theme.BG_CHAT);

        JPanel placeholderPanel = UiComponents.createEmptyStatePanel(
                "Trò chuyện nhóm",
                "Chọn một nhóm ở danh sách bên trái hoặc tạo nhóm mới để bắt đầu",
                true);

        JPanel headerPanel = new JPanel(new BorderLayout(12, 0));
        headerPanel.setBackground(Theme.BG_SURFACE);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(11, 20, 11, 20)));

        lblName.setFont(Theme.fontBold(15));
        lblName.setForeground(Theme.TEXT_PRIMARY);
        lblName.setAlignmentX(Component.LEFT_ALIGNMENT);

        lblInfo.setFont(Theme.font(12));
        lblInfo.setForeground(Theme.TEXT_SECONDARY);
        lblInfo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);
        infoPanel.add(Box.createVerticalGlue());
        infoPanel.add(lblName);
        infoPanel.add(Box.createVerticalStrut(2));
        infoPanel.add(lblInfo);
        infoPanel.add(Box.createVerticalGlue());

        btnMembers = UiComponents.createSecondaryButton("Thành viên");
        btnMembers.setIcon(Icons.users(15, Theme.PRIMARY));
        btnMembers.setIconTextGap(7);
        btnMembers.setFont(Theme.fontBold(12));
        btnMembers.setMargin(new Insets(7, 13, 7, 14));

        JPanel rightBox = new JPanel(new GridBagLayout());
        rightBox.setOpaque(false);
        rightBox.add(btnMembers);

        headerPanel.add(avatar, BorderLayout.WEST);
        headerPanel.add(infoPanel, BorderLayout.CENTER);
        headerPanel.add(rightBox, BorderLayout.EAST);

        messageListPanel.setShowSenderName(true);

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
        currentGroup = null;
        inputPanel.cancelEdit();
        inputPanel.cancelReply();
        cardLayout.show(cardsPanel, CARD_PLACEHOLDER);
    }

    public void showGroup(GroupItem group) {
        updateGroup(group);
        cardLayout.show(cardsPanel, CARD_CHAT);
        inputPanel.focusInput();
    }

    public void updateGroup(GroupItem group) {
        this.currentGroup = group;
        avatar.setGroup(group.getName());
        lblName.setText(group.getName());
        lblInfo.setText(group.getMemberCount() + " thành viên • Trưởng nhóm: @" + group.getLeader());
    }

    public void setMembersListener(Runnable listener) {
        btnMembers.addActionListener(e -> listener.run());
    }

    public GroupItem getCurrentGroup() {
        return currentGroup;
    }

    public int getCurrentGroupId() {
        return currentGroup != null ? currentGroup.getId() : 0;
    }

    public MessageListPanel getMessageListPanel() {
        return messageListPanel;
    }

    public ChatInputPanel getInputPanel() {
        return inputPanel;
    }
}

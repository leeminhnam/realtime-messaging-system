package private_chat.view;

import private_chat.model.ChatPartner;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;

public class ChatHeaderPanel extends JPanel {
    private final JLabel lblFullName = new JLabel();
    private final JLabel lblStatus = new JLabel();
    private final UiComponents.AvatarBadge avatar = new UiComponents.AvatarBadge(42);
    private ChatPartner currentPartner;

    public ChatHeaderPanel() {
        setLayout(new BorderLayout(12, 0));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(11, 20, 11, 20)));
        setBackground(Theme.BG_SURFACE);

        // Thông tin người nhận
        JPanel infoPanel = new JPanel();
        infoPanel.setLayout(new BoxLayout(infoPanel, BoxLayout.Y_AXIS));
        infoPanel.setOpaque(false);

        lblFullName.setFont(Theme.fontBold(15));
        lblFullName.setForeground(Theme.TEXT_PRIMARY);
        lblFullName.setAlignmentX(Component.LEFT_ALIGNMENT);

        lblStatus.setFont(Theme.font(12));
        lblStatus.setIconTextGap(6);
        lblStatus.setAlignmentX(Component.LEFT_ALIGNMENT);

        infoPanel.add(Box.createVerticalGlue());
        infoPanel.add(lblFullName);
        infoPanel.add(Box.createVerticalStrut(2));
        infoPanel.add(lblStatus);
        infoPanel.add(Box.createVerticalGlue());

        add(avatar, BorderLayout.WEST);
        add(infoPanel, BorderLayout.CENTER);
    }

    // Cập nhật thông tin người đang chat khi chọn từ danh sách
    public void setPartner(ChatPartner partner) {
        this.currentPartner = partner;
        if (partner == null) {
            lblFullName.setText("");
            lblStatus.setText("");
            lblStatus.setIcon(null);
            return;
        }

        String displayName = partner.getDisplayName();
        lblFullName.setText(displayName);
        updateStatus(partner.getStatus());
    }

    // Cập nhật trạng thái online/offline
    public void updateStatus(String status) {
        if (currentPartner != null) {
            currentPartner.setStatus(status);
        }

        boolean isOnline = "ONLINE".equalsIgnoreCase(status);
        if (currentPartner != null) {
            avatar.setUser(currentPartner.getUsername(), currentPartner.getDisplayName(), true, isOnline);
        }

        if (isOnline) {
            lblStatus.setIcon(Icons.statusDot(8, Theme.ONLINE));
            lblStatus.setText("Đang hoạt động");
            lblStatus.setForeground(Theme.ONLINE);
        } else {
            lblStatus.setIcon(Icons.statusDot(8, Theme.OFFLINE));
            lblStatus.setText("Không hoạt động");
            lblStatus.setForeground(Theme.TEXT_SECONDARY);
        }
    }

    public ChatPartner getCurrentPartner() {
        return currentPartner;
    }
}

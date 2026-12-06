package account.view;

import account.controller.AccountController;
import com.google.gson.JsonObject;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;
import java.io.PrintWriter;

public class ProfileDialog extends JDialog {
    private final PrintWriter writer;
    private final JsonObject currentUser;

    private JTextField txtUsername;
    private JTextField txtFullName;

    public ProfileDialog(Frame parent, PrintWriter writer, JsonObject currentUser) {
        super(parent, "Hồ sơ cá nhân", true);
        this.writer = writer;
        this.currentUser = currentUser;

        setSize(410, 360);
        setLocationRelativeTo(parent);
        setResizable(false);

        initUI();
    }

    private void initUI() {
        String username = currentUser.has("username") ? currentUser.get("username").getAsString() : "";
        String fullName = currentUser.has("fullName") ? currentUser.get("fullName").getAsString() : "";

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG_SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));

        // Avatar & tiêu đề
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setOpaque(false);

        UiComponents.AvatarBadge avatar = new UiComponents.AvatarBadge(60);
        avatar.setUser(username, fullName.isEmpty() ? username : fullName, true, true);
        avatar.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblTitle = new JLabel("Hồ sơ cá nhân");
        lblTitle.setFont(Theme.fontBold(18));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblSub = new JLabel("Cập nhật tên hiển thị của bạn trong ChatNest");
        lblSub.setFont(Theme.font(12));
        lblSub.setForeground(Theme.TEXT_SECONDARY);
        lblSub.setAlignmentX(Component.CENTER_ALIGNMENT);

        headerPanel.add(avatar);
        headerPanel.add(Box.createVerticalStrut(10));
        headerPanel.add(lblTitle);
        headerPanel.add(Box.createVerticalStrut(3));
        headerPanel.add(lblSub);
        headerPanel.add(Box.createVerticalStrut(18));

        // Form
        JPanel formPanel = new JPanel();
        formPanel.setLayout(new BoxLayout(formPanel, BoxLayout.Y_AXIS));
        formPanel.setOpaque(false);

        txtUsername = new JTextField(username);
        UiComponents.styleTextField(txtUsername, "");
        txtUsername.setEditable(false);
        txtUsername.setBackground(Theme.BG_SUBTLE);
        txtUsername.setForeground(Theme.TEXT_SECONDARY);
        txtUsername.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtUsername.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtFullName = new JTextField(fullName);
        UiComponents.styleTextField(txtFullName, "Nhập họ và tên...");
        txtFullName.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtFullName.setAlignmentX(Component.LEFT_ALIGNMENT);

        formPanel.add(UiComponents.createFieldLabel("Tên đăng nhập"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtUsername);
        formPanel.add(Box.createVerticalStrut(12));
        formPanel.add(UiComponents.createFieldLabel("Họ và tên"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtFullName);

        // Nút hành động
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnPanel.setOpaque(false);
        btnPanel.setBorder(BorderFactory.createEmptyBorder(18, 0, 0, 0));

        JButton btnCancel = UiComponents.createSecondaryButton("Hủy");
        btnCancel.setPreferredSize(new Dimension(92, 36));
        btnCancel.addActionListener(e -> dispose());

        JButton btnSave = UiComponents.createPrimaryButton("Lưu thay đổi");
        btnSave.setPreferredSize(new Dimension(126, 36));
        btnSave.addActionListener(e -> handleSaveProfile());

        btnPanel.add(btnCancel);
        btnPanel.add(btnSave);

        root.add(headerPanel, BorderLayout.NORTH);
        root.add(formPanel, BorderLayout.CENTER);
        root.add(btnPanel, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(btnSave);
        setContentPane(root);
    }

    private void handleSaveProfile() {
        String newFullName = txtFullName.getText().trim();

        if (newFullName.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Họ và tên không được để trống!", "Cảnh báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Controller đóng gói yêu cầu UPDATE_PROFILE và gửi qua Socket hiện tại.
        AccountController.sendUpdateProfile(writer, newFullName);

        dispose();
    }
}

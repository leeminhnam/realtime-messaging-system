package account.view;

import account.controller.AccountController;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;
import java.io.PrintWriter;

public class ChangePasswordDialog extends JDialog {
    private final PrintWriter writer;

    private JPasswordField txtOldPassword;
    private JPasswordField txtNewPassword;
    private JPasswordField txtConfirmPassword;

    public ChangePasswordDialog(Frame parent, PrintWriter writer) {
        super(parent, "Đổi mật khẩu", true);
        this.writer = writer;

        setSize(420, 410);
        setLocationRelativeTo(parent);
        setResizable(false);

        initUI();
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG_SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));

        // Header với biểu tượng khóa tròn dịu
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setOpaque(false);

        JPanel iconCircle = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_SELECTED);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        iconCircle.setOpaque(false);
        iconCircle.setPreferredSize(new Dimension(50, 50));
        iconCircle.setMaximumSize(new Dimension(50, 50));
        iconCircle.setAlignmentX(Component.CENTER_ALIGNMENT);
        iconCircle.add(new JLabel(Icons.key(24, Theme.PRIMARY)));

        JLabel lblTitle = new JLabel("Đổi mật khẩu");
        lblTitle.setFont(Theme.fontBold(18));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblSub = new JLabel("Đặt mật khẩu mạnh để bảo vệ tài khoản của bạn");
        lblSub.setFont(Theme.font(12));
        lblSub.setForeground(Theme.TEXT_SECONDARY);
        lblSub.setAlignmentX(Component.CENTER_ALIGNMENT);

        headerPanel.add(iconCircle);
        headerPanel.add(Box.createVerticalStrut(10));
        headerPanel.add(lblTitle);
        headerPanel.add(Box.createVerticalStrut(3));
        headerPanel.add(lblSub);
        headerPanel.add(Box.createVerticalStrut(18));

        // Form
        JPanel formPanel = new JPanel();
        formPanel.setLayout(new BoxLayout(formPanel, BoxLayout.Y_AXIS));
        formPanel.setOpaque(false);

        txtOldPassword = new JPasswordField();
        UiComponents.styleTextField(txtOldPassword, "Nhập mật khẩu hiện tại...");
        txtOldPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtOldPassword.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtNewPassword = new JPasswordField();
        UiComponents.styleTextField(txtNewPassword, "Nhập mật khẩu mới...");
        txtNewPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtNewPassword.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtConfirmPassword = new JPasswordField();
        UiComponents.styleTextField(txtConfirmPassword, "Nhập lại mật khẩu mới...");
        txtConfirmPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtConfirmPassword.setAlignmentX(Component.LEFT_ALIGNMENT);

        formPanel.add(UiComponents.createFieldLabel("Mật khẩu hiện tại"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtOldPassword);
        formPanel.add(Box.createVerticalStrut(12));

        formPanel.add(UiComponents.createFieldLabel("Mật khẩu mới"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtNewPassword);
        formPanel.add(Box.createVerticalStrut(12));

        formPanel.add(UiComponents.createFieldLabel("Xác nhận mật khẩu mới"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtConfirmPassword);

        // Nút hành động
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnPanel.setOpaque(false);
        btnPanel.setBorder(BorderFactory.createEmptyBorder(18, 0, 0, 0));

        JButton btnCancel = UiComponents.createSecondaryButton("Hủy");
        btnCancel.setPreferredSize(new Dimension(92, 36));
        btnCancel.addActionListener(e -> dispose());

        JButton btnSave = UiComponents.createPrimaryButton("Xác nhận");
        btnSave.setPreferredSize(new Dimension(112, 36));
        btnSave.addActionListener(e -> handleChangePassword());

        btnPanel.add(btnCancel);
        btnPanel.add(btnSave);

        root.add(headerPanel, BorderLayout.NORTH);
        root.add(formPanel, BorderLayout.CENTER);
        root.add(btnPanel, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(btnSave);
        setContentPane(root);
    }

    private void handleChangePassword() {
        String oldPassword = new String(txtOldPassword.getPassword());
        String newPassword = new String(txtNewPassword.getPassword());
        String confirmPassword = new String(txtConfirmPassword.getPassword());

        if (oldPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập đầy đủ các trường mật khẩu!", "Cảnh báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            JOptionPane.showMessageDialog(this, "Mật khẩu xác nhận không khớp với mật khẩu mới!", "Cảnh báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (oldPassword.equals(newPassword)) {
            JOptionPane.showMessageDialog(this, "Mật khẩu mới phải khác mật khẩu hiện tại!", "Cảnh báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Gửi yêu cầu CHANGE_PASSWORD sang Server; MainFrame sẽ nhận phản hồi và đóng
        // dialog nếu thành công
        AccountController.sendChangePassword(writer, oldPassword, newPassword);
    }
}

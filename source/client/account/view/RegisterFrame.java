package account.view;

import account.controller.AccountController;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;

public class RegisterFrame extends JFrame {
    private final String host;
    private final int port;

    private JTextField txtUsername;
    private JTextField txtFullName;
    private JPasswordField txtPassword;
    private JPasswordField txtConfirmPassword;

    public RegisterFrame(String host, int port) {
        this.host = host;
        this.port = port;

        setTitle("ChatNest - Đăng ký tài khoản");
        setSize(440, 560);
        setLocationRelativeTo(null);
        setResizable(false);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        initUI();
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG_SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(26, 36, 24, 36));

        // Header
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setOpaque(false);

        JLabel lblLogo = new JLabel(Icons.brandLogo(46));
        lblLogo.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblTitle = new JLabel("Tạo tài khoản mới");
        lblTitle.setFont(Theme.fontBold(21));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblSubtitle = new JLabel("Kết nối nhanh chóng với bạn bè và đội nhóm");
        lblSubtitle.setFont(Theme.font(13));
        lblSubtitle.setForeground(Theme.TEXT_SECONDARY);
        lblSubtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        headerPanel.add(lblLogo);
        headerPanel.add(Box.createVerticalStrut(12));
        headerPanel.add(lblTitle);
        headerPanel.add(Box.createVerticalStrut(4));
        headerPanel.add(lblSubtitle);
        headerPanel.add(Box.createVerticalStrut(20));

        // Form nhập liệu xếp dọc
        JPanel formPanel = new JPanel();
        formPanel.setLayout(new BoxLayout(formPanel, BoxLayout.Y_AXIS));
        formPanel.setOpaque(false);

        txtFullName = new JTextField();
        UiComponents.styleTextField(txtFullName, "Ví dụ: Nguyễn Văn A");
        txtFullName.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtFullName.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtUsername = new JTextField();
        UiComponents.styleTextField(txtUsername, "Ví dụ: nguyenvana");
        txtUsername.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtUsername.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtPassword = new JPasswordField();
        UiComponents.styleTextField(txtPassword, "Nhập mật khẩu...");
        txtPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtPassword.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtConfirmPassword = new JPasswordField();
        UiComponents.styleTextField(txtConfirmPassword, "Nhập lại mật khẩu...");
        txtConfirmPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        txtConfirmPassword.setAlignmentX(Component.LEFT_ALIGNMENT);

        formPanel.add(UiComponents.createFieldLabel("Họ và tên"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtFullName);
        formPanel.add(Box.createVerticalStrut(12));

        formPanel.add(UiComponents.createFieldLabel("Tên đăng nhập"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtUsername);
        formPanel.add(Box.createVerticalStrut(12));

        formPanel.add(UiComponents.createFieldLabel("Mật khẩu"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtPassword);
        formPanel.add(Box.createVerticalStrut(12));

        formPanel.add(UiComponents.createFieldLabel("Xác nhận mật khẩu"));
        formPanel.add(Box.createVerticalStrut(5));
        formPanel.add(txtConfirmPassword);

        // Nút hành động
        JPanel btnPanel = new JPanel(new GridLayout(1, 2, 12, 0));
        btnPanel.setOpaque(false);
        btnPanel.setBorder(BorderFactory.createEmptyBorder(20, 0, 0, 0));

        JButton btnCancel = UiComponents.createSecondaryButton("Hủy");
        btnCancel.setPreferredSize(new Dimension(0, 40));
        btnCancel.addActionListener(e -> dispose());

        JButton btnRegister = UiComponents.createPrimaryButton("Đăng ký");
        btnRegister.setPreferredSize(new Dimension(0, 40));
        btnRegister.addActionListener(e -> handleRegister());

        btnPanel.add(btnCancel);
        btnPanel.add(btnRegister);

        root.add(headerPanel, BorderLayout.NORTH);
        root.add(formPanel, BorderLayout.CENTER);
        root.add(btnPanel, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(btnRegister);
        setContentPane(root);
    }

    private void handleRegister() {
        String fullName = txtFullName.getText().trim();
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());
        String confirmPw = new String(txtConfirmPassword.getPassword());

        if (fullName.isEmpty() || username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập đầy đủ thông tin!", "Cảnh báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        if (!password.equals(confirmPw)) {
            JOptionPane.showMessageDialog(this, "Mật khẩu xác nhận không khớp!", "Lỗi", JOptionPane.ERROR_MESSAGE);
            return;
        }

        AccountController.registerAsync(host, port, username, password, fullName,
                (status, message) -> {
                    if ("SUCCESS".equalsIgnoreCase(status)) {
                        JOptionPane.showMessageDialog(this, message, "Thành công", JOptionPane.INFORMATION_MESSAGE);
                        dispose();
                    } else {
                        JOptionPane.showMessageDialog(this, message, "Lỗi đăng ký", JOptionPane.ERROR_MESSAGE);
                    }
                },
                ex -> JOptionPane.showMessageDialog(this, "Không thể kết nối tới Server: " + ex.getMessage(),
                        "Lỗi kết nối", JOptionPane.ERROR_MESSAGE));
    }
}

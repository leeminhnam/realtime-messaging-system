package account.view;

import account.controller.AccountController;
import com.google.gson.JsonObject;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;
import java.io.BufferedReader;
import java.io.PrintWriter;
import java.net.Socket;

public class LoginFrame extends JFrame {

    @FunctionalInterface
    public interface LoginSuccessCallback {
        void onLoginSuccess(Socket socket, BufferedReader reader, PrintWriter writer, JsonObject userData);
    }

    // Địa chỉ Server cố định; có thể ghi đè khi chạy bằng -Dchat.host=... -Dchat.port=...
    private static final String SERVER_HOST = System.getProperty("chat.host", "localhost");
    private static final int SERVER_PORT = Integer.getInteger("chat.port", 8888);

    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JButton btnLogin;

    private final LoginSuccessCallback loginSuccessCallback;

    public LoginFrame(LoginSuccessCallback loginSuccessCallback) {
        this.loginSuccessCallback = loginSuccessCallback;

        setTitle("ChatNest - Đăng nhập");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        initUI();
        pack();
        setSize(Math.max(430, getWidth()), getHeight());
        setLocationRelativeTo(null);
    }

    private void initUI() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG_SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(30, 36, 26, 36));

        // Phần thương hiệu trên cùng
        JPanel headerPanel = new JPanel();
        headerPanel.setLayout(new BoxLayout(headerPanel, BoxLayout.Y_AXIS));
        headerPanel.setOpaque(false);

        JLabel lblLogo = new JLabel(Icons.brandLogo(54));
        lblLogo.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblTitle = new JLabel("Chào mừng trở lại");
        lblTitle.setFont(Theme.fontBold(22));
        lblTitle.setForeground(Theme.TEXT_PRIMARY);
        lblTitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblSubtitle = new JLabel("Đăng nhập vào ChatNest để tiếp tục trò chuyện");
        lblSubtitle.setFont(Theme.font(13));
        lblSubtitle.setForeground(Theme.TEXT_SECONDARY);
        lblSubtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

        headerPanel.add(lblLogo);
        headerPanel.add(Box.createVerticalStrut(14));
        headerPanel.add(lblTitle);
        headerPanel.add(Box.createVerticalStrut(4));
        headerPanel.add(lblSubtitle);
        headerPanel.add(Box.createVerticalStrut(24));

        // Form nhập liệu xếp dọc hiện đại
        JPanel formPanel = new JPanel();
        formPanel.setLayout(new BoxLayout(formPanel, BoxLayout.Y_AXIS));
        formPanel.setOpaque(false);

        txtUsername = new JTextField();
        UiComponents.styleTextField(txtUsername, "Nhập tên đăng nhập...");
        txtUsername.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        txtUsername.setAlignmentX(Component.LEFT_ALIGNMENT);

        txtPassword = new JPasswordField();
        UiComponents.styleTextField(txtPassword, "Nhập mật khẩu...");
        txtPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        txtPassword.setAlignmentX(Component.LEFT_ALIGNMENT);

        formPanel.add(UiComponents.createFieldLabel("Tên đăng nhập"));
        formPanel.add(Box.createVerticalStrut(6));
        formPanel.add(txtUsername);
        formPanel.add(Box.createVerticalStrut(14));
        formPanel.add(UiComponents.createFieldLabel("Mật khẩu"));
        formPanel.add(Box.createVerticalStrut(6));
        formPanel.add(txtPassword);
        formPanel.add(Box.createVerticalStrut(22));

        btnLogin = UiComponents.createPrimaryButton("Đăng nhập");
        btnLogin.setMinimumSize(new Dimension(120, 42));
        btnLogin.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        btnLogin.setPreferredSize(new Dimension(340, 42));
        btnLogin.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnLogin.addActionListener(e -> handleLogin());
        formPanel.add(btnLogin);

        // Chân trang: chuyển sang đăng ký
        JPanel footerPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        footerPanel.setOpaque(false);
        footerPanel.setBorder(BorderFactory.createEmptyBorder(14, 0, 0, 0));

        JLabel lblNoAccount = new JLabel("Chưa có tài khoản?");
        lblNoAccount.setFont(Theme.font(13));
        lblNoAccount.setForeground(Theme.TEXT_SECONDARY);

        JButton btnRegister = UiComponents.createTintedButton("Đăng ký ngay");
        btnRegister.setFont(Theme.fontBold(12));
        btnRegister.setMargin(new Insets(5, 12, 5, 12));
        btnRegister.addActionListener(e -> handleOpenRegister());

        footerPanel.add(lblNoAccount);
        footerPanel.add(btnRegister);

        root.add(headerPanel, BorderLayout.NORTH);
        root.add(formPanel, BorderLayout.CENTER);
        root.add(footerPanel, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(btnLogin);
        setContentPane(root);
    }

    private void handleOpenRegister() {
        new RegisterFrame(SERVER_HOST, SERVER_PORT).setVisible(true);
    }

    private void handleLogin() {
        String username = txtUsername.getText().trim();
        String password = new String(txtPassword.getPassword());

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập tên đăng nhập và mật khẩu!", "Cảnh báo",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        AccountController.loginAsync(SERVER_HOST, SERVER_PORT, username, password,
                session -> {
                    dispose(); // đóng màn hình đăng nhập
                    if (loginSuccessCallback != null) {
                        loginSuccessCallback.onLoginSuccess(session.getSocket(), session.getReader(),
                                session.getWriter(), session.getUserData());
                    }
                },
                message -> JOptionPane.showMessageDialog(this, message, "Đăng nhập thất bại",
                        JOptionPane.ERROR_MESSAGE),
                ex -> JOptionPane.showMessageDialog(this, "Lỗi kết nối Server: " + ex.getMessage(), "Lỗi",
                        JOptionPane.ERROR_MESSAGE));
    }
}

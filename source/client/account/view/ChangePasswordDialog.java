package account.view;

import account.controller.AccountController;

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

        setSize(400, 270);
        setLocationRelativeTo(parent);
        setResizable(false);

        initUI();
    }

    private void initUI() {
        JPanel mainPanel = new JPanel(new BorderLayout(10, 12));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel lblTitle = new JLabel("ĐỔI MẬT KHẨU", SwingConstants.CENTER);
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblTitle.setForeground(new Color(33, 150, 243));
        mainPanel.add(lblTitle, BorderLayout.NORTH);

        JPanel formPanel = new JPanel(new GridLayout(3, 2, 10, 12));

        txtOldPassword = new JPasswordField();
        txtNewPassword = new JPasswordField();
        txtConfirmPassword = new JPasswordField();

        formPanel.add(new JLabel("Mật khẩu hiện tại:"));
        formPanel.add(txtOldPassword);
        formPanel.add(new JLabel("Mật khẩu mới:"));
        formPanel.add(txtNewPassword);
        formPanel.add(new JLabel("Xác nhận mật khẩu:"));
        formPanel.add(txtConfirmPassword);

        mainPanel.add(formPanel, BorderLayout.CENTER);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        JButton btnSave = new JButton("Xác nhận");
        JButton btnCancel = new JButton("Hủy");

        btnSave.setPreferredSize(new Dimension(100, 32));
        btnCancel.setPreferredSize(new Dimension(100, 32));

        btnSave.addActionListener(e -> handleChangePassword());
        btnCancel.addActionListener(e -> dispose());

        btnPanel.add(btnSave);
        btnPanel.add(btnCancel);
        mainPanel.add(btnPanel, BorderLayout.SOUTH);

        setContentPane(mainPanel);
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
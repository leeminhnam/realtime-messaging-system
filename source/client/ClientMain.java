import account.view.LoginFrame;
import ui.Theme;

import javax.swing.*;

public class ClientMain {
    public static void main(String[] args) {
        Theme.setup();

        SwingUtilities.invokeLater(ClientMain::showLoginFrame);
    }

    /** Mở màn hình đăng nhập, dùng lại cả khi người dùng đăng xuất khỏi MainFrame. */
    public static void showLoginFrame() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(ClientMain::showLoginFrame);
            return;
        }
        new LoginFrame((socket, reader, writer, userData) -> {
            new MainFrame(socket, reader, writer, userData).setVisible(true);
        }).setVisible(true);
    }
}
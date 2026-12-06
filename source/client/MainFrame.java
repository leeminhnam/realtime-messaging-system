import account.view.ChangePasswordDialog;
import account.view.ProfileDialog;
import account.view.UserListPanel;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import file_notification.audio.AudioPlayer;
import file_notification.controller.FileClientManager;
import file_notification.notification.NotificationToast;
import group_chat.controller.GroupChatController;
import group_chat.view.GroupChatPanel;
import group_chat.view.GroupListPanel;
import private_chat.controller.PrivateChatController;
import private_chat.model.ChatPartner;
import private_chat.view.PrivateChatPanel;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;
import java.io.BufferedReader;
import java.io.PrintWriter;
import java.net.Socket;

public class MainFrame extends JFrame {
    private final Socket socket;
    private final BufferedReader reader;
    private final PrintWriter writer;
    private final JsonObject currentUser;
    private volatile boolean loggingOut = false;

    private UiComponents.AvatarBadge selfAvatar;
    private JLabel lblUserInfo;
    private JLabel lblUsernameTag;
    private ChangePasswordDialog activeChangePasswordDialog;
    private UserListPanel userListPanel;
    private JTabbedPane sidebarTabs;
    private PrivateChatPanel privateChatPanel;
    private PrivateChatController privateChatController;
    private GroupListPanel groupListPanel;
    private GroupChatPanel groupChatPanel;
    private GroupChatController groupChatController;

    public MainFrame(Socket socket, BufferedReader reader, PrintWriter writer, JsonObject currentUser) {
        this.socket = socket;
        this.reader = reader;
        this.writer = writer;
        this.currentUser = currentUser;

        // FileClientManager dùng chung luồng ghi của socket
        FileClientManager.getInstance().setWriter(writer);

        updateWindowTitle();
        setSize(1080, 720);
        setMinimumSize(new Dimension(860, 580));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        initUI();
        startListeningServer();
    }

    private void updateWindowTitle() {
        String fullName = currentUser.has("fullName") ? currentUser.get("fullName").getAsString() : "";
        String username = currentUser.has("username") ? currentUser.get("username").getAsString() : "";
        setTitle("ChatNest — " + fullName + " (@" + username + ")");
    }

    private void initUI() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(Theme.BG_APP);

        // Thanh tiêu đề phía trên
        JPanel headerPanel = new JPanel(new BorderLayout(16, 0));
        headerPanel.setBackground(Theme.BG_SURFACE);
        headerPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 18, 10, 18)));

        String fullName = currentUser.get("fullName").getAsString();
        String username = currentUser.get("username").getAsString();

        // Bên trái header: Logo thương hiệu + thông tin tài khoản hiện tại
        JPanel leftHeader = new JPanel();
        leftHeader.setLayout(new BoxLayout(leftHeader, BoxLayout.X_AXIS));
        leftHeader.setOpaque(false);

        JLabel lblLogo = new JLabel(Icons.brandLogo(34));
        JLabel lblBrand = new JLabel("ChatNest");
        lblBrand.setFont(Theme.fontBold(17));
        lblBrand.setForeground(Theme.TEXT_PRIMARY);

        JSeparator vSep = new JSeparator(SwingConstants.VERTICAL);
        vSep.setForeground(Theme.BORDER);
        vSep.setMaximumSize(new Dimension(1, 26));
        vSep.setPreferredSize(new Dimension(1, 26));

        selfAvatar = new UiComponents.AvatarBadge(34);
        selfAvatar.setUser(username, fullName, true, true);

        JPanel userTextBox = new JPanel();
        userTextBox.setLayout(new BoxLayout(userTextBox, BoxLayout.Y_AXIS));
        userTextBox.setOpaque(false);

        lblUserInfo = new JLabel(fullName);
        lblUserInfo.setFont(Theme.fontBold(13));
        lblUserInfo.setForeground(Theme.TEXT_PRIMARY);

        lblUsernameTag = new JLabel("@" + username + " • Trực tuyến");
        lblUsernameTag.setFont(Theme.font(11));
        lblUsernameTag.setForeground(Theme.TEXT_SECONDARY);

        userTextBox.add(lblUserInfo);
        userTextBox.add(lblUsernameTag);

        leftHeader.add(lblLogo);
        leftHeader.add(Box.createHorizontalStrut(10));
        leftHeader.add(lblBrand);
        leftHeader.add(Box.createHorizontalStrut(16));
        leftHeader.add(vSep);
        leftHeader.add(Box.createHorizontalStrut(16));
        leftHeader.add(selfAvatar);
        leftHeader.add(Box.createHorizontalStrut(10));
        leftHeader.add(userTextBox);

        // Bên phải header: các nút thao tác tài khoản
        JPanel rightHeaderPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightHeaderPanel.setOpaque(false);

        JButton btnProfile = UiComponents.createSecondaryButton("Hồ sơ");
        btnProfile.setIcon(Icons.user(15, Theme.TEXT_SECONDARY));
        btnProfile.setIconTextGap(7);
        btnProfile.setFont(Theme.fontBold(12));
        btnProfile.setMargin(new Insets(7, 12, 7, 13));

        JButton btnChangePassword = UiComponents.createSecondaryButton("Đổi mật khẩu");
        btnChangePassword.setIcon(Icons.key(15, Theme.TEXT_SECONDARY));
        btnChangePassword.setIconTextGap(7);
        btnChangePassword.setFont(Theme.fontBold(12));
        btnChangePassword.setMargin(new Insets(7, 12, 7, 13));

        JButton btnLogout = UiComponents.createDangerSoftButton("Đăng xuất");
        btnLogout.setIcon(Icons.logout(15, Theme.DANGER));
        btnLogout.setIconTextGap(7);
        btnLogout.setFont(Theme.fontBold(12));
        btnLogout.setMargin(new Insets(7, 12, 7, 13));

        // Mở hộp thoại hồ sơ cá nhân
        btnProfile.addActionListener(e -> {
            new ProfileDialog(this, writer, currentUser).setVisible(true);
        });

        // Mở hộp thoại đổi mật khẩu riêng
        btnChangePassword.addActionListener(e -> {
            activeChangePasswordDialog = new ChangePasswordDialog(this, writer);
            activeChangePasswordDialog.setVisible(true);
            activeChangePasswordDialog = null;
        });

        btnLogout.addActionListener(e -> logoutToLoginFrame());

        rightHeaderPanel.add(btnProfile);
        rightHeaderPanel.add(btnChangePassword);
        rightHeaderPanel.add(btnLogout);

        headerPanel.add(leftHeader, BorderLayout.WEST);
        headerPanel.add(rightHeaderPanel, BorderLayout.EAST);
        mainPanel.add(headerPanel, BorderLayout.NORTH);

        // Sidebar bên trái
        userListPanel = new UserListPanel(username);
        if (currentUser.has("allUsers")) {
            JsonArray usersArray = currentUser.getAsJsonArray("allUsers");
            userListPanel.loadUserList(usersArray);
        }

        groupListPanel = new GroupListPanel(username);

        // Sidebar có 2 tab: người dùng (chat riêng) và nhóm (chat nhóm)
        sidebarTabs = new JTabbedPane();
        sidebarTabs.setFont(Theme.fontBold(13));
        sidebarTabs.putClientProperty("JTabbedPane.tabWidthMode", "equal");
        sidebarTabs.putClientProperty("JTabbedPane.hasFullBorder", false);
        sidebarTabs.addTab("Người dùng", Icons.user(15, Theme.PRIMARY), userListPanel);
        sidebarTabs.addTab("Nhóm", Icons.users(15, Theme.TEXT_SECONDARY), groupListPanel);

        JPanel sidebarWrapper = new JPanel(new BorderLayout());
        sidebarWrapper.setBackground(Theme.BG_SURFACE);
        sidebarWrapper.setPreferredSize(new Dimension(300, 0));
        sidebarWrapper.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER));
        sidebarWrapper.add(sidebarTabs, BorderLayout.CENTER);
        mainPanel.add(sidebarWrapper, BorderLayout.WEST);

        // Vùng giữa: đổi qua lại giữa khung chat riêng và chat nhóm
        privateChatPanel = new PrivateChatPanel();
        privateChatController = new PrivateChatController(privateChatPanel, writer, username);
        privateChatController.setUnreadListener(userListPanel::addUnread);
        privateChatController.setChatReadListener(userListPanel::clearUnread);
        privateChatController.setWindowActiveSupplier(this::isActive);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowActivated(java.awt.event.WindowEvent e) {
                privateChatController.onWindowActivated();
            }
        });

        groupChatPanel = new GroupChatPanel();
        groupChatController = new GroupChatController(this, groupListPanel, groupChatPanel, userListPanel, writer, username);

        CardLayout centerLayout = new CardLayout();
        JPanel centerPanel = new JPanel(centerLayout);
        centerPanel.setBackground(Theme.BG_CHAT);
        centerPanel.add(privateChatPanel, "PRIVATE");
        centerPanel.add(groupChatPanel, "GROUP");
        mainPanel.add(centerPanel, BorderLayout.CENTER);

        // Đổi tab thì đổi khung chat tương ứng & đồng bộ màu icon tab
        sidebarTabs.addChangeListener(e -> {
            boolean privateSelected = sidebarTabs.getSelectedIndex() == 0;
            sidebarTabs.setIconAt(0, Icons.user(15, privateSelected ? Theme.PRIMARY : Theme.TEXT_SECONDARY));
            sidebarTabs.setIconAt(1, Icons.users(15, privateSelected ? Theme.TEXT_SECONDARY : Theme.PRIMARY));
            centerLayout.show(centerPanel, privateSelected ? "PRIVATE" : "GROUP");
            privateChatController.setChatVisible(privateSelected);
        });
        groupChatController.setShowGroupTab(() -> sidebarTabs.setSelectedIndex(1));

        // Chọn một người trong danh bạ thì mở chat với người đó
        userListPanel.setUserSelectListener(userItem -> {
            ChatPartner partner = new ChatPartner(userItem.getUsername(), userItem.getFullName(), userItem.getStatus());
            privateChatController.openChatWith(partner);
        });

        setContentPane(mainPanel);
    }

    /** Đăng xuất chỉ kết thúc phiên TCP hiện tại; ứng dụng vẫn mở để đăng nhập tài khoản khác. */
    private void logoutToLoginFrame() {
        if (loggingOut) return;
        loggingOut = true;

        // Xóa dữ liệu tệp đang cache/chờ tải để không dùng nhầm giữa hai tài khoản.
        FileClientManager.getInstance().resetSession();
        // Đóng popup và dừng âm thanh của phiên cũ trước khi mở màn hình đăng nhập.
        NotificationToast.dismissActive();
        AudioPlayer.getInstance().stop();

        try {
            // ServerMain.ClientHandler.finally sẽ cập nhật người dùng về OFFLINE.
            socket.close();
        } catch (Exception ignored) {
        }
        dispose();
        ClientMain.showLoginFrame();
    }

    private void updateUserInfoDisplay() {
        String fullName = currentUser.get("fullName").getAsString();
        String username = currentUser.get("username").getAsString();
        lblUserInfo.setText(fullName);
        lblUsernameTag.setText("@" + username + " • Trực tuyến");
        selfAvatar.setUser(username, fullName, true, true);
        updateWindowTitle();
    }

    private void startListeningServer() {
        new Thread(() -> {
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    JsonObject msg = JsonParser.parseString(line).getAsJsonObject();
                    String action = msg.has("action") ? msg.get("action").getAsString() : "";

                    // Có người vừa online/offline
                    if ("USER_STATUS_CHANGE".equalsIgnoreCase(action)) {
                        JsonObject data = msg.getAsJsonObject("data");
                        String user = data.get("username").getAsString();
                        String status = data.get("status").getAsString();
                        String userFullName = data.has("fullName") ? data.get("fullName").getAsString() : null;

                        SwingUtilities.invokeLater(() -> {
                            userListPanel.updateUserStatus(user, status, userFullName);
                            privateChatController.onPartnerStatusChanged(user, status);
                            if (userFullName != null && !userFullName.isEmpty()) {
                                privateChatController.onPartnerProfileChanged(user, userFullName);
                                groupChatController.onUserProfileChanged(user, userFullName);
                            }
                        });
                    }
                    // Đồng bộ hồ sơ của người dùng khác theo sự kiện từ server.
                    else if ("USER_PROFILE_CHANGE".equalsIgnoreCase(action)) {
                        JsonObject data = msg.getAsJsonObject("data");
                        String username = data.get("username").getAsString();
                        String fullName = data.get("fullName").getAsString();
                        SwingUtilities.invokeLater(() -> {
                            userListPanel.updateUserProfile(username, fullName);
                            privateChatController.onPartnerProfileChanged(username, fullName);
                            groupChatController.onUserProfileChanged(username, fullName);
                        });
                    }
                    // Tin nhắn riêng gửi tới (tin chữ hoặc tệp)
                    else if ("RECEIVE_PRIVATE_MESSAGE".equalsIgnoreCase(action)) {
                        if (msg.has("data")) {
                            JsonObject data = msg.getAsJsonObject("data");
                            privateChatController.onMessageReceived(data);
                        }
                    }
                    else if ("RECALL_PRIVATE_MESSAGE_RESPONSE".equalsIgnoreCase(action)
                            || "PRIVATE_MESSAGE_RECALLED".equalsIgnoreCase(action)) {
                        boolean success = msg.has("status") && "SUCCESS".equalsIgnoreCase(msg.get("status").getAsString());
                        if (success && msg.has("data")) {
                            privateChatController.onMessageRecalled(msg.getAsJsonObject("data"));
                        } else {
                            String message = msg.has("message") ? msg.get("message").getAsString() : "Không thể thu hồi tin nhắn";
                            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, message, "Lỗi", JOptionPane.ERROR_MESSAGE));
                        }
                    }
                    else if ("EDIT_PRIVATE_MESSAGE_RESPONSE".equalsIgnoreCase(action)
                            || "PRIVATE_MESSAGE_EDITED".equalsIgnoreCase(action)) {
                        boolean success = msg.has("status") && "SUCCESS".equalsIgnoreCase(msg.get("status").getAsString());
                        if (success && msg.has("data")) {
                            privateChatController.onMessageEdited(msg.getAsJsonObject("data"));
                        } else {
                            String message = msg.has("message") ? msg.get("message").getAsString() : "Không thể sửa tin nhắn";
                            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, message, "Lỗi", JOptionPane.ERROR_MESSAGE));
                        }
                    }
                    // Phản hồi khi gửi tin chữ
                    else if ("SEND_PRIVATE_MESSAGE_RESPONSE".equalsIgnoreCase(action)) {
                        String status = msg.has("status") ? msg.get("status").getAsString() : "";
                        if ("SUCCESS".equalsIgnoreCase(status) && msg.has("data")) {
                            JsonObject data = msg.getAsJsonObject("data");
                            privateChatController.onSendMessageSuccess(data);
                        } else {
                            String message = msg.has("message") ? msg.get("message").getAsString() : "Lỗi gửi tin nhắn";
                            SwingUtilities.invokeLater(() -> {
                                JOptionPane.showMessageDialog(this, message, "Lỗi", JOptionPane.ERROR_MESSAGE);
                            });
                        }
                    }
                    // Phản hồi khi gửi tệp
                    else if ("SEND_FILE_RESPONSE".equalsIgnoreCase(action)) {
                        String status = msg.has("status") ? msg.get("status").getAsString() : "";
                        if ("SUCCESS".equalsIgnoreCase(status) && msg.has("data")) {
                            JsonObject data = msg.getAsJsonObject("data");
                            privateChatController.onSendMessageSuccess(data);
                        } else {
                            String message = msg.has("message") ? msg.get("message").getAsString() : "Lỗi gửi tệp";
                            SwingUtilities.invokeLater(() -> {
                                JOptionPane.showMessageDialog(this, message, "Lỗi", JOptionPane.ERROR_MESSAGE);
                            });
                        }
                    }
                    // Dữ liệu tệp vừa tải về
                    else if ("DOWNLOAD_FILE_RESPONSE".equalsIgnoreCase(action)) {
                        String status = msg.has("status") ? msg.get("status").getAsString() : "";
                        if ("SUCCESS".equalsIgnoreCase(status) && msg.has("data")) {
                            JsonObject data = msg.getAsJsonObject("data");
                            SwingUtilities.invokeLater(() -> FileClientManager.getInstance().onDownloadResponse(data));
                        } else {
                            JsonObject data = msg.has("data") ? msg.getAsJsonObject("data") : null;
                            String message = msg.has("message") ? msg.get("message").getAsString() : "Không thể tải tệp";
                            SwingUtilities.invokeLater(() -> {
                                FileClientManager.getInstance().onDownloadFailed(data);
                                JOptionPane.showMessageDialog(this, message, "Lỗi", JOptionPane.ERROR_MESSAGE);
                            });
                        }
                    }
                    // Thông báo nổi khi có tin nhắn hoặc tệp mới
                    else if ("RECEIVE_NOTIFICATION".equalsIgnoreCase(action)) {
                        if (msg.has("data")) {
                            JsonObject data = msg.getAsJsonObject("data");
                            String notifType = data.has("fileType") ? data.get("fileType").getAsString() : (data.has("type") ? data.get("type").getAsString() : "TEXT");
                            String senderUser = data.get("sender").getAsString();
                            String senderFullName = data.has("senderFullName") ? data.get("senderFullName").getAsString() : senderUser;
                            String notifMessage = data.get("message").getAsString();

                            SwingUtilities.invokeLater(() -> {
                                NotificationToast.showNotification(this, notifType, senderUser, senderFullName, notifMessage, targetSender -> {
                                            // Bấm vào thông báo thì mở luôn hội thoại đó
                                            sidebarTabs.setSelectedIndex(0);
                                            userListPanel.selectUser(targetSender);
                                        });
                            });
                        }
                    }
                    // Lịch sử chat riêng
                    else if ("GET_CHAT_HISTORY_RESPONSE".equalsIgnoreCase(action)) {
                        if (msg.has("data")) {
                            JsonObject data = msg.getAsJsonObject("data");
                            privateChatController.onChatHistoryReceived(data);
                        }
                    }
                    // Gói của chat nhóm thì để GroupChatController xử lý
                    else if (GroupChatController.isGroupAction(action)) {
                        groupChatController.handleServerMessage(msg);
                    }
                    // Phản hồi khi sửa hồ sơ
                    else if ("UPDATE_PROFILE_RESPONSE".equalsIgnoreCase(action)) {
                        String status = msg.get("status").getAsString();
                        String message = msg.get("message").getAsString();
                        SwingUtilities.invokeLater(() -> {
                            if ("SUCCESS".equalsIgnoreCase(status)) {
                                JsonObject data = msg.getAsJsonObject("data");
                                String username = data.get("username").getAsString();
                                String fullName = data.get("fullName").getAsString();
                                currentUser.addProperty("fullName", fullName);
                                if (data.has("avatar")) currentUser.add("avatar", data.get("avatar"));
                                updateUserInfoDisplay();
                                groupChatController.onUserProfileChanged(username, fullName);
                                JOptionPane.showMessageDialog(this, message, "Thành công",
                                        JOptionPane.INFORMATION_MESSAGE);
                            } else {
                                JOptionPane.showMessageDialog(this, message, "Lỗi", JOptionPane.ERROR_MESSAGE);
                            }
                        });
                    }
                    // Phản hồi khi đổi mật khẩu
                    else if ("CHANGE_PASSWORD_RESPONSE".equalsIgnoreCase(action)) {
                        String status = msg.get("status").getAsString();
                        String message = msg.get("message").getAsString();
                        SwingUtilities.invokeLater(() -> {
                            Component dialogParent = activeChangePasswordDialog != null ? activeChangePasswordDialog
                                    : this;
                            if ("SUCCESS".equalsIgnoreCase(status)) {
                                JOptionPane.showMessageDialog(dialogParent, message, "Thành công",
                                        JOptionPane.INFORMATION_MESSAGE);
                                if (activeChangePasswordDialog != null) {
                                    activeChangePasswordDialog.dispose();
                                    activeChangePasswordDialog = null;
                                }
                            } else {
                                JOptionPane.showMessageDialog(dialogParent, message, "Lỗi",
                                        JOptionPane.ERROR_MESSAGE);
                            }
                        });
                    }
                }
            } catch (Exception e) {
                // Đóng Socket khi đăng xuất là chủ động, không phải lỗi mất kết nối.
                if (!loggingOut) {
                    System.out.println("[CLIENT] Đã ngắt kết nối với Server.");
                }
            }
        }).start();
    }
}

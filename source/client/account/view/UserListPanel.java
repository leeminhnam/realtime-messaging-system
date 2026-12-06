package account.view;

import account.model.UserItem;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UserListPanel extends JPanel {
    private final String currentUsername;
    private final DefaultListModel<UserItem> listModel;
    private final JList<UserItem> userJList;
    private final List<UserItem> allUsers = new ArrayList<>();
    private final Map<String, UserItem> userMap = new HashMap<>();
    // Số tin chưa xem trong phiên hiện tại, theo username người gửi
    private final Map<String, Integer> unreadMap = new HashMap<>();
    private final JTextField txtSearch = new JTextField();
    private boolean filtering = false;

    public UserListPanel(String currentUsername) {
        this.currentUsername = currentUsername;
        this.listModel = new DefaultListModel<>();
        this.userJList = new JList<UserItem>(listModel) {
            @Override
            public boolean getScrollableTracksViewportWidth() {
                return true;
            }
        };

        setLayout(new BorderLayout());
        setBackground(Theme.BG_SURFACE);

        userJList.setCellRenderer(new UserCellRenderer());
        userJList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        userJList.setBackground(Theme.BG_SURFACE);
        userJList.setFixedCellHeight(62);

        JScrollPane scrollPane = new JScrollPane(userJList);
        scrollPane.setBorder(BorderFactory.createEmptyBorder(4, 0, 6, 0));
        scrollPane.getViewport().setBackground(Theme.BG_SURFACE);

        // Giữ JScrollPane ở vị trí component(0) để tương thích với các bài kiểm thử danh bạ.
        add(scrollPane, BorderLayout.CENTER);

        // Thanh tìm kiếm nhanh người dùng
        JPanel searchContainer = new JPanel(new BorderLayout());
        searchContainer.setBackground(Theme.BG_SURFACE);
        searchContainer.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));

        JPanel searchBox = new JPanel(new BorderLayout(8, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_SUBTLE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
            }
        };
        searchBox.setOpaque(false);
        searchBox.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        JLabel lblSearchIcon = new JLabel(Icons.search(14, Theme.TEXT_MUTED));
        txtSearch.setFont(Theme.font(12));
        txtSearch.setForeground(Theme.TEXT_PRIMARY);
        txtSearch.setOpaque(false);
        txtSearch.setBorder(null);
        txtSearch.putClientProperty("JTextField.placeholderText", "Tìm kiếm người dùng...");
        txtSearch.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });

        searchBox.add(lblSearchIcon, BorderLayout.WEST);
        searchBox.add(txtSearch, BorderLayout.CENTER);
        searchContainer.add(searchBox, BorderLayout.CENTER);

        add(searchContainer, BorderLayout.NORTH);
    }

    private void applyFilter() {
        String query = txtSearch.getText().trim().toLowerCase();
        UserItem currentSelection = userJList.getSelectedValue();
        filtering = true;
        listModel.clear();
        for (UserItem item : allUsers) {
            if (query.isEmpty()
                    || item.getFullName().toLowerCase().contains(query)
                    || item.getUsername().toLowerCase().contains(query)) {
                listModel.addElement(item);
            }
        }
        if (currentSelection != null && listModel.contains(currentSelection)) {
            userJList.setSelectedValue(currentSelection, false);
        }
        filtering = false;
    }

    @FunctionalInterface
    public interface UserSelectListener {
        void onUserSelected(UserItem user);
    }

    public void setUserSelectListener(UserSelectListener listener) {
        userJList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !filtering) {
                UserItem selected = userJList.getSelectedValue();
                if (selected != null && listener != null) {
                    listener.onUserSelected(selected);
                }
            }
        });
    }

    public void loadUserList(JsonArray usersArray) {
        allUsers.clear();
        listModel.clear();
        userMap.clear();

        for (JsonElement elem : usersArray) {
            JsonObject obj = elem.getAsJsonObject();
            String username = obj.get("username").getAsString();
            String fullName = obj.get("fullName").getAsString();
            String status = obj.get("status").getAsString();

            // Không hiển thị chính tài khoản đang đăng nhập trong danh sách
            if (!username.equalsIgnoreCase(currentUsername)) {
                UserItem item = new UserItem(username, fullName, status);
                userMap.put(username.toLowerCase(), item);
                allUsers.add(item);
                listModel.addElement(item);
            }
        }
        if (!txtSearch.getText().trim().isEmpty()) {
            applyFilter();
        }
    }

    // Đổi chấm trạng thái khi nhận USER_STATUS_CHANGE
    public void updateUserStatus(String username, String status, String fullName) {
        UserItem item = userMap.get(username.toLowerCase());
        if (item != null) {
            item.setStatus(status);
            if (fullName != null && !fullName.isEmpty()) {
                item.setFullName(fullName);
            }
            int index = listModel.indexOf(item);
            if (index != -1) {
                listModel.set(index, item);
            }
            userJList.repaint();
        } else if ("ONLINE".equalsIgnoreCase(status) && !username.equalsIgnoreCase(currentUsername)) {
            // Người mới đăng ký chưa có trong danh bạ thì thêm vào
            String displayName = (fullName != null && !fullName.isEmpty()) ? fullName : username;
            UserItem newItem = new UserItem(username, displayName, status);
            userMap.put(username.toLowerCase(), newItem);
            allUsers.add(newItem);
            String query = txtSearch.getText().trim().toLowerCase();
            if (query.isEmpty()
                    || newItem.getFullName().toLowerCase().contains(query)
                    || newItem.getUsername().toLowerCase().contains(query)) {
                listModel.addElement(newItem);
            }
        }
    }

    public void updateUserStatus(String username, String status) {
        updateUserStatus(username, status, null);
    }

    public void updateUserProfile(String username, String fullName) {
        UserItem item = userMap.get(username.toLowerCase());
        if (item == null) return;
        item.setFullName(fullName);
        int index = listModel.indexOf(item);
        if (index != -1) listModel.set(index, item);
        userJList.repaint();
    }

    public void addUnread(String username) {
        unreadMap.merge(username.toLowerCase(), 1, Integer::sum);
        userJList.repaint();
    }

    public void clearUnread(String username) {
        unreadMap.remove(username.toLowerCase());
        userJList.repaint();
    }

    // Chọn người dùng theo username, dùng khi bấm vào thông báo
    public void selectUser(String username) {
        if (username == null) return;
        UserItem item = userMap.get(username.toLowerCase());
        if (item != null) {
            if (!listModel.contains(item)) {
                txtSearch.setText("");
            }
            userJList.setSelectedValue(item, true);
        }
    }

    // Danh bạ hiện tại, dùng khi tạo nhóm hoặc thêm thành viên
    public List<UserItem> getUsers() {
        return new ArrayList<>(allUsers);
    }

    /** Vẽ từng mục danh bạ với avatar tròn, chấm trạng thái và badge chưa đọc dạng pill. */
    private class UserCellRenderer extends JPanel implements ListCellRenderer<UserItem> {
        private final UiComponents.AvatarBadge avatar = new UiComponents.AvatarBadge(38);
        private final JLabel lblName = new JLabel();
        private final JLabel lblMeta = new JLabel();
        private final JLabel lblUnread;
        private boolean selected;

        public UserCellRenderer() {
            setLayout(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            setOpaque(false);

            JPanel centerText = new JPanel();
            centerText.setLayout(new BoxLayout(centerText, BoxLayout.Y_AXIS));
            centerText.setOpaque(false);

            lblName.setFont(Theme.fontBold(13));
            lblName.setForeground(Theme.TEXT_PRIMARY);

            lblMeta.setFont(Theme.font(11));
            lblMeta.setForeground(Theme.TEXT_SECONDARY);

            centerText.add(Box.createVerticalGlue());
            centerText.add(lblName);
            centerText.add(Box.createVerticalStrut(2));
            centerText.add(lblMeta);
            centerText.add(Box.createVerticalGlue());

            // Nhãn chưa đọc vẽ dạng pill căn giữa theo chiều dọc, là con trực tiếp ở EAST
            lblUnread = new JLabel() {
                @Override
                protected void paintComponent(Graphics g) {
                    if (getText() != null && !getText().isEmpty()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        int pillH = 22;
                        int pillY = (getHeight() - pillH) / 2;
                        g2.setColor(Theme.PRIMARY);
                        g2.fillRoundRect(0, pillY, getWidth(), pillH, pillH, pillH);
                        g2.dispose();
                    }
                    super.paintComponent(g);
                }
            };
            lblUnread.setFont(Theme.fontBold(11));
            lblUnread.setForeground(Color.WHITE);
            lblUnread.setHorizontalAlignment(SwingConstants.CENTER);
            lblUnread.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));

            add(avatar, BorderLayout.WEST);
            add(centerText, BorderLayout.CENTER);
            add(lblUnread, BorderLayout.EAST);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.BG_SURFACE);
            g2.fillRect(0, 0, getWidth(), getHeight());
            if (selected) {
                g2.setColor(Theme.BG_SELECTED);
                g2.fillRoundRect(8, 3, getWidth() - 16, getHeight() - 6, 12, 12);
                g2.setColor(Theme.PRIMARY);
                g2.fillRoundRect(8, 12, 3, getHeight() - 24, 3, 3);
            }
            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends UserItem> list, UserItem value, int index,
                boolean isSelected, boolean cellHasFocus) {
            this.selected = isSelected;
            boolean isOnline = "ONLINE".equalsIgnoreCase(value.getStatus());
            int unread = unreadMap.getOrDefault(value.getUsername().toLowerCase(), 0);

            avatar.setUser(value.getUsername(), value.getFullName(), true, isOnline);
            lblName.setText(value.getFullName());
            lblName.setForeground(isSelected ? Theme.PRIMARY : Theme.TEXT_PRIMARY);
            lblMeta.setText("@" + value.getUsername() + (isOnline ? " • Đang hoạt động" : ""));
            lblMeta.setForeground(isOnline ? Theme.ONLINE : Theme.TEXT_MUTED);

            lblUnread.setText(unread > 0 ? "(" + unread + " mới)" : "");
            lblUnread.setVisible(unread > 0);
            setToolTipText(value.getFullName() + " (@" + value.getUsername() + ")");

            return this;
        }
    }
}

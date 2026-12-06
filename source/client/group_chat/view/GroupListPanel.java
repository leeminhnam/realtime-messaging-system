package group_chat.view;

import group_chat.model.GroupItem;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GroupListPanel extends JPanel {
    private final String currentUsername;
    private final DefaultListModel<GroupItem> listModel = new DefaultListModel<>();
    private final JList<GroupItem> groupJList = new JList<GroupItem>(listModel) {
        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }
    };
    private final JButton btnCreate;

    private final Map<Integer, Integer> unreadMap = new HashMap<>();

    // Cờ tránh kích hoạt sự kiện chọn nhóm khi mình tự cập nhật danh sách
    private boolean updating = false;
    private GroupSelectListener selectListener;

    @FunctionalInterface
    public interface GroupSelectListener {
        void onGroupSelected(GroupItem group);
    }

    public GroupListPanel(String currentUsername) {
        this.currentUsername = currentUsername;

        setLayout(new BorderLayout());
        setBackground(Theme.BG_SURFACE);

        btnCreate = UiComponents.createTintedButton("Tạo nhóm mới");
        btnCreate.setIcon(Icons.plus(14, Theme.PRIMARY));
        btnCreate.setIconTextGap(8);
        btnCreate.setPreferredSize(new Dimension(0, 38));

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(Theme.BG_SURFACE);
        topBar.setBorder(BorderFactory.createEmptyBorder(10, 12, 6, 12));
        topBar.add(btnCreate, BorderLayout.CENTER);

        groupJList.setCellRenderer(new GroupCellRenderer());
        groupJList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        groupJList.setBackground(Theme.BG_SURFACE);
        groupJList.setFixedCellHeight(62);
        groupJList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updating) {
                GroupItem selected = groupJList.getSelectedValue();
                if (selected != null && selectListener != null) {
                    unreadMap.remove(selected.getId());
                    groupJList.repaint();
                    selectListener.onGroupSelected(selected);
                }
            }
        });

        JScrollPane scrollPane = new JScrollPane(groupJList);
        scrollPane.setBorder(BorderFactory.createEmptyBorder(4, 0, 6, 0));
        scrollPane.getViewport().setBackground(Theme.BG_SURFACE);

        add(topBar, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
    }

    public void setGroupSelectListener(GroupSelectListener listener) {
        this.selectListener = listener;
    }

    public void setCreateListener(Runnable listener) {
        btnCreate.addActionListener(e -> listener.run());
    }

    // Nạp lại danh sách nhưng vẫn giữ nhóm đang chọn
    public void setGroups(List<GroupItem> groups, int selectedId) {
        updating = true;
        listModel.clear();
        for (GroupItem g : groups) {
            listModel.addElement(g);
            if (g.getId() == selectedId) {
                groupJList.setSelectedValue(g, true);
            }
        }
        updating = false;
    }

    public String getGroupName(int groupId) {
        for (int i = 0; i < listModel.size(); i++) {
            if (listModel.get(i).getId() == groupId) {
                return listModel.get(i).getName();
            }
        }
        return null;
    }

    // Chọn nhóm theo id, kích hoạt sự kiện mở nhóm như khi người dùng tự bấm
    public void selectGroup(int groupId) {
        for (int i = 0; i < listModel.size(); i++) {
            GroupItem g = listModel.get(i);
            if (g.getId() == groupId) {
                groupJList.clearSelection();
                groupJList.setSelectedValue(g, true);
                return;
            }
        }
    }

    // Có tin mới ở nhóm đang không mở
    public void addUnread(int groupId) {
        unreadMap.merge(groupId, 1, Integer::sum);
        groupJList.repaint();
    }

    private class GroupCellRenderer extends JPanel implements ListCellRenderer<GroupItem> {
        private final UiComponents.AvatarBadge avatar = new UiComponents.AvatarBadge(38);
        private final JLabel lblName = new JLabel();
        private final JLabel lblLeaderIcon = new JLabel(Icons.star(12, Theme.WARNING_TEXT));
        private final JLabel lblInfo = new JLabel();
        private final JLabel lblUnread;
        private boolean selected;

        public GroupCellRenderer() {
            setLayout(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
            setOpaque(false);

            JPanel titleRow = new JPanel(new BorderLayout(5, 0));
            titleRow.setOpaque(false);
            titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

            lblName.setFont(Theme.fontBold(13));
            lblName.setForeground(Theme.TEXT_PRIMARY);
            lblLeaderIcon.setToolTipText("Bạn là trưởng nhóm");

            titleRow.add(lblLeaderIcon, BorderLayout.WEST);
            titleRow.add(lblName, BorderLayout.CENTER);

            lblInfo.setFont(Theme.font(11));
            lblInfo.setForeground(Theme.TEXT_SECONDARY);
            lblInfo.setAlignmentX(Component.LEFT_ALIGNMENT);

            JPanel centerPanel = new JPanel();
            centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
            centerPanel.setOpaque(false);
            centerPanel.add(Box.createVerticalGlue());
            centerPanel.add(titleRow);
            centerPanel.add(Box.createVerticalStrut(2));
            centerPanel.add(lblInfo);
            centerPanel.add(Box.createVerticalGlue());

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
            add(centerPanel, BorderLayout.CENTER);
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
        public Component getListCellRendererComponent(JList<? extends GroupItem> list, GroupItem value, int index,
                boolean isSelected, boolean cellHasFocus) {
            this.selected = isSelected;
            boolean isLeader = value.getLeader().equalsIgnoreCase(currentUsername);
            int unread = unreadMap.getOrDefault(value.getId(), 0);

            avatar.setGroup(value.getName());
            lblLeaderIcon.setVisible(isLeader);
            lblName.setText(value.getName());
            lblName.setForeground(isSelected ? Theme.PRIMARY : Theme.TEXT_PRIMARY);
            lblInfo.setText(value.getMemberCount() + " thành viên" + (isLeader ? " • Trưởng nhóm" : ""));

            lblUnread.setText(unread > 0 ? "(" + unread + " mới)" : "");
            lblUnread.setVisible(unread > 0);
            setToolTipText(value.getName() + " (" + value.getMemberCount() + " thành viên)");

            return this;
        }
    }
}

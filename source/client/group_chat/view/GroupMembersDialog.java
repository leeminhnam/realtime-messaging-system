package group_chat.view;

import group_chat.model.MemberItem;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class GroupMembersDialog extends JDialog {
    public interface Actions {
        void onAddMember();

        void onRemoveMember(String username);

        void onTransferLeader(String username);

        void onLeaveGroup();

        void onDeleteGroup();
    }

    private final String currentUsername;
    private final DefaultListModel<MemberItem> listModel = new DefaultListModel<>();
    private final JList<MemberItem> memberJList = new JList<MemberItem>(listModel) {
        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }
    };
    private final List<MemberItem> members = new ArrayList<>();

    private final JLabel lblGroupTitle = new JLabel("Thành viên nhóm");
    private final JLabel lblMemberCount = new JLabel("0 thành viên");
    private final JButton btnAdd;
    private final JButton btnRemove;
    private final JButton btnTransfer;
    private final JButton btnLeave;
    private final JButton btnDelete;

    public GroupMembersDialog(Frame parent, String currentUsername, Actions actions) {
        super(parent, "Thành viên nhóm", false);
        this.currentUsername = currentUsername;

        setSize(470, 530);
        setLocationRelativeTo(parent);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.BG_SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        // Header
        JPanel headerPanel = new JPanel(new BorderLayout(10, 0));
        headerPanel.setOpaque(false);

        JPanel titleBox = new JPanel();
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));
        titleBox.setOpaque(false);
        lblGroupTitle.setFont(Theme.fontBold(16));
        lblGroupTitle.setForeground(Theme.TEXT_PRIMARY);
        lblMemberCount.setFont(Theme.font(12));
        lblMemberCount.setForeground(Theme.TEXT_SECONDARY);
        titleBox.add(lblGroupTitle);
        titleBox.add(Box.createVerticalStrut(2));
        titleBox.add(lblMemberCount);

        btnAdd = UiComponents.createTintedButton("Thêm thành viên");
        btnAdd.setIcon(Icons.plus(13, Theme.PRIMARY));
        btnAdd.setIconTextGap(6);
        btnAdd.setFont(Theme.fontBold(12));
        btnAdd.setMargin(new Insets(7, 12, 7, 13));

        JPanel addWrap = new JPanel(new GridBagLayout());
        addWrap.setOpaque(false);
        addWrap.add(btnAdd);

        headerPanel.add(titleBox, BorderLayout.CENTER);
        headerPanel.add(addWrap, BorderLayout.EAST);

        // Danh sách thành viên
        memberJList.setCellRenderer(new MemberCellRenderer());
        memberJList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        memberJList.setBackground(Theme.BG_SURFACE);
        memberJList.setFixedCellHeight(56);
        memberJList.addListSelectionListener(e -> updateButtons());

        JScrollPane scroll = new JScrollPane(memberJList);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER, 1, true));
        scroll.getViewport().setBackground(Theme.BG_SURFACE);

        // Khu vực nút quản lý (đủ rộng để không bao giờ bị cắt chữ)
        btnRemove = UiComponents.createSecondaryButton("Xóa khỏi nhóm");
        btnTransfer = UiComponents.createSecondaryButton("Chuyển quyền trưởng nhóm");
        btnLeave = UiComponents.createSecondaryButton("Rời nhóm");
        btnDelete = UiComponents.createDangerSoftButton("Giải tán & Xóa nhóm");

        btnRemove.setFont(Theme.fontBold(12));
        btnTransfer.setFont(Theme.fontBold(12));
        btnLeave.setFont(Theme.fontBold(12));
        btnDelete.setFont(Theme.fontBold(12));

        btnRemove.setPreferredSize(new Dimension(0, 36));
        btnTransfer.setPreferredSize(new Dimension(0, 36));
        btnLeave.setPreferredSize(new Dimension(0, 36));
        btnDelete.setPreferredSize(new Dimension(0, 36));

        JPanel gridPanel = new JPanel(new GridLayout(1, 2, 8, 0));
        gridPanel.setOpaque(false);
        gridPanel.add(btnTransfer);
        gridPanel.add(btnRemove);

        JPanel bottomRow = new JPanel(new GridLayout(1, 2, 8, 0));
        bottomRow.setOpaque(false);
        bottomRow.add(btnLeave);
        bottomRow.add(btnDelete);

        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new BoxLayout(buttonPanel, BoxLayout.Y_AXIS));
        buttonPanel.setOpaque(false);
        buttonPanel.add(gridPanel);
        buttonPanel.add(Box.createVerticalStrut(8));
        buttonPanel.add(bottomRow);

        btnAdd.addActionListener(e -> actions.onAddMember());
        btnRemove.addActionListener(e -> {
            MemberItem sel = memberJList.getSelectedValue();
            if (sel != null) actions.onRemoveMember(sel.getUsername());
        });
        btnTransfer.addActionListener(e -> {
            MemberItem sel = memberJList.getSelectedValue();
            if (sel != null) actions.onTransferLeader(sel.getUsername());
        });
        btnLeave.addActionListener(e -> actions.onLeaveGroup());
        btnDelete.addActionListener(e -> actions.onDeleteGroup());

        root.add(headerPanel, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(buttonPanel, BorderLayout.SOUTH);

        setContentPane(root);
        updateButtons();
    }

    // Nạp lại danh sách thành viên Server gửi về
    public void setMembers(String groupName, List<MemberItem> newMembers) {
        setTitle("Thành viên nhóm: " + groupName);
        lblGroupTitle.setText(groupName);
        lblMemberCount.setText(newMembers.size() + " thành viên");
        members.clear();
        members.addAll(newMembers);

        listModel.clear();
        for (MemberItem m : newMembers) {
            listModel.addElement(m);
        }
        updateButtons();
    }

    public List<MemberItem> getMembers() {
        return members;
    }

    private boolean isCurrentUserLeader() {
        for (MemberItem m : members) {
            if (m.isLeader() && m.getUsername().equalsIgnoreCase(currentUsername)) {
                return true;
            }
        }
        return false;
    }

    private void updateButtons() {
        boolean leader = isCurrentUserLeader();
        MemberItem selected = memberJList.getSelectedValue();
        boolean canManage = leader && selected != null && !selected.getUsername().equalsIgnoreCase(currentUsername);

        btnAdd.setEnabled(leader);
        btnRemove.setEnabled(canManage);
        btnTransfer.setEnabled(canManage);
        btnLeave.setEnabled(!members.isEmpty());
        btnDelete.setVisible(leader);
    }

    private static class MemberCellRenderer extends JPanel implements ListCellRenderer<MemberItem> {
        private final UiComponents.AvatarBadge avatar = new UiComponents.AvatarBadge(36);
        private final JLabel lblName = new JLabel();
        private final JLabel lblUsername = new JLabel();
        private final JLabel lblRole;
        private boolean selected;

        public MemberCellRenderer() {
            setLayout(new BorderLayout(10, 0));
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            setOpaque(false);

            JPanel center = new JPanel();
            center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
            center.setOpaque(false);

            lblName.setFont(Theme.fontBold(13));
            lblName.setForeground(Theme.TEXT_PRIMARY);
            lblUsername.setFont(Theme.font(11));
            lblUsername.setForeground(Theme.TEXT_SECONDARY);

            center.add(Box.createVerticalGlue());
            center.add(lblName);
            center.add(Box.createVerticalStrut(1));
            center.add(lblUsername);
            center.add(Box.createVerticalGlue());

            lblRole = new JLabel() {
                @Override
                protected void paintComponent(Graphics g) {
                    if (getText() != null && !getText().isEmpty()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        int h = 22;
                        int y = (getHeight() - h) / 2;
                        g2.setColor(Theme.WARNING_SOFT);
                        g2.fillRoundRect(0, y, getWidth(), h, h, h);
                        g2.dispose();
                    }
                    super.paintComponent(g);
                }
            };
            lblRole.setFont(Theme.fontBold(11));
            lblRole.setForeground(Theme.WARNING_TEXT);
            lblRole.setHorizontalAlignment(SwingConstants.CENTER);
            lblRole.setBorder(BorderFactory.createEmptyBorder(0, 9, 0, 9));

            add(avatar, BorderLayout.WEST);
            add(center, BorderLayout.CENTER);
            add(lblRole, BorderLayout.EAST);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Theme.BG_SURFACE);
            g2.fillRect(0, 0, getWidth(), getHeight());
            if (selected) {
                g2.setColor(Theme.BG_SELECTED);
                g2.fillRoundRect(6, 3, getWidth() - 12, getHeight() - 6, 10, 10);
            }
            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends MemberItem> list, MemberItem value, int index,
                boolean isSelected, boolean cellHasFocus) {
            this.selected = isSelected;
            boolean isOnline = "ONLINE".equalsIgnoreCase(value.getStatus());
            avatar.setUser(value.getUsername(), value.getFullName(), true, isOnline);
            lblName.setText(value.getFullName());
            lblName.setForeground(isSelected ? Theme.PRIMARY : Theme.TEXT_PRIMARY);
            lblUsername.setText("@" + value.getUsername() + (isOnline ? " • Đang hoạt động" : " • Ngoại tuyến"));
            lblUsername.setForeground(isOnline ? Theme.ONLINE : Theme.TEXT_MUTED);
            lblRole.setText(value.isLeader() ? "Trưởng nhóm" : "");
            lblRole.setVisible(value.isLeader());
            return this;
        }
    }
}

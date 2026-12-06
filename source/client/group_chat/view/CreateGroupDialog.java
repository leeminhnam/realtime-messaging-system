package group_chat.view;

import account.model.UserItem;
import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class CreateGroupDialog extends JDialog {

    @FunctionalInterface
    public interface CreateListener {
        void onCreate(String groupName, List<String> members);
    }

    private final JTextField txtName = new JTextField();
    private final List<JCheckBox> checkBoxes = new ArrayList<>();
    private final JLabel lblCount = new JLabel("Đã chọn: 0 thành viên (tối thiểu 2)");

    public CreateGroupDialog(Frame parent, List<UserItem> users, CreateListener listener) {
        super(parent, "Tạo nhóm mới", true);
        setSize(430, 520);
        setLocationRelativeTo(parent);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.BG_SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(22, 24, 20, 24));

        // Header + tên nhóm
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setOpaque(false);

        JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        titleRow.setOpaque(false);
        titleRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel badge = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.BG_SELECTED);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
            }
        };
        badge.setOpaque(false);
        badge.setPreferredSize(new Dimension(38, 38));
        badge.add(new JLabel(Icons.users(19, Theme.PRIMARY)));

        JPanel titleText = new JPanel();
        titleText.setLayout(new BoxLayout(titleText, BoxLayout.Y_AXIS));
        titleText.setOpaque(false);
        JLabel lblHeading = new JLabel("Tạo nhóm trò chuyện");
        lblHeading.setFont(Theme.fontBold(16));
        lblHeading.setForeground(Theme.TEXT_PRIMARY);
        JLabel lblSub = new JLabel("Đặt tên nhóm và chọn ít nhất 2 thành viên");
        lblSub.setFont(Theme.font(12));
        lblSub.setForeground(Theme.TEXT_SECONDARY);
        titleText.add(lblHeading);
        titleText.add(lblSub);

        titleRow.add(badge);
        titleRow.add(titleText);

        UiComponents.styleTextField(txtName, "Ví dụ: Nhóm 07 - Lập trình mạng");
        txtName.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        txtName.setAlignmentX(Component.LEFT_ALIGNMENT);

        topPanel.add(titleRow);
        topPanel.add(Box.createVerticalStrut(16));
        topPanel.add(UiComponents.createFieldLabel("Tên nhóm"));
        topPanel.add(Box.createVerticalStrut(6));
        topPanel.add(txtName);

        // Danh sách thành viên
        JPanel memberHeader = new JPanel(new BorderLayout());
        memberHeader.setOpaque(false);
        memberHeader.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        memberHeader.add(UiComponents.createFieldLabel("Chọn thành viên"), BorderLayout.WEST);
        lblCount.setFont(Theme.font(11));
        lblCount.setForeground(Theme.TEXT_SECONDARY);
        memberHeader.add(lblCount, BorderLayout.EAST);

        JPanel checkPanel = new JPanel();
        checkPanel.setLayout(new BoxLayout(checkPanel, BoxLayout.Y_AXIS));
        checkPanel.setBackground(Theme.BG_APP);
        checkPanel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        for (UserItem user : users) {
            JCheckBox cb = new JCheckBox(user.getFullName() + " (@" + user.getUsername() + ")");
            cb.setActionCommand(user.getUsername());
            cb.setFont(Theme.font(13));
            cb.setForeground(Theme.TEXT_PRIMARY);
            cb.setOpaque(false);
            cb.setBorder(BorderFactory.createEmptyBorder(7, 6, 7, 6));
            cb.setCursor(new Cursor(Cursor.HAND_CURSOR));
            cb.addActionListener(e -> updateSelectedCount());
            checkBoxes.add(cb);
            checkPanel.add(cb);
        }

        JScrollPane scroll = new JScrollPane(checkPanel);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER, 1, true));
        scroll.getViewport().setBackground(Theme.BG_APP);
        scroll.getVerticalScrollBar().setUnitIncrement(14);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setOpaque(false);
        centerPanel.add(memberHeader, BorderLayout.NORTH);
        centerPanel.add(scroll, BorderLayout.CENTER);

        // Nút dưới
        JButton btnCancel = UiComponents.createSecondaryButton("Hủy");
        btnCancel.setPreferredSize(new Dimension(92, 38));
        JButton btnCreate = UiComponents.createPrimaryButton("Tạo nhóm");
        btnCreate.setPreferredSize(new Dimension(118, 38));

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        buttonPanel.setOpaque(false);
        buttonPanel.add(btnCancel);
        buttonPanel.add(btnCreate);

        btnCancel.addActionListener(e -> dispose());
        btnCreate.addActionListener(e -> {
            String name = txtName.getText().trim();
            List<String> selected = getSelectedUsernames();

            if (name.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng nhập tên nhóm!", "Lỗi", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (selected.size() < 2) {
                JOptionPane.showMessageDialog(this, "Nhóm cần tối thiểu 3 người, vui lòng chọn ít nhất 2 thành viên!", "Lỗi", JOptionPane.ERROR_MESSAGE);
                return;
            }
            listener.onCreate(name, selected);
            dispose();
        });

        root.add(topPanel, BorderLayout.NORTH);
        root.add(centerPanel, BorderLayout.CENTER);
        root.add(buttonPanel, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(btnCreate);
        setContentPane(root);
    }

    private void updateSelectedCount() {
        int count = getSelectedUsernames().size();
        lblCount.setText("Đã chọn: " + count + " thành viên (tối thiểu 2)");
        lblCount.setForeground(count >= 2 ? Theme.ONLINE : Theme.TEXT_SECONDARY);
    }

    private List<String> getSelectedUsernames() {
        List<String> result = new ArrayList<>();
        for (JCheckBox cb : checkBoxes) {
            if (cb.isSelected()) {
                result.add(cb.getActionCommand());
            }
        }
        return result;
    }
}

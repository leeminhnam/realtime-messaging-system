package ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

/**
 * Hệ thống màu sắc, phông chữ và cấu hình FlatLaf dùng chung cho toàn bộ ứng dụng ChatNest.
 * Phong cách Light Mode sáng tinh tế, nền trắng sạch kết hợp nhấn xanh Indigo/Blue hiện đại.
 */
public final class Theme {
    private Theme() {
    }

    // Màu nền
    public static final Color BG_APP = new Color(248, 250, 252);        // #F8FAFC
    public static final Color BG_SURFACE = Color.WHITE;                  // #FFFFFF
    public static final Color BG_CHAT = new Color(244, 246, 250);        // #F4F6FA
    public static final Color BG_SUBTLE = new Color(241, 245, 249);      // #F1F5F9
    public static final Color BG_HOVER = new Color(238, 242, 246);       // #EEF2F6
    public static final Color BG_SELECTED = new Color(238, 242, 255);    // #EEF2FF
    public static final Color BG_PRIMARY_TINT = new Color(224, 231, 255);// #E0E7FF

    // Màu nhấn chính (Indigo / Blue hiện đại)
    public static final Color PRIMARY = new Color(79, 70, 229);          // #4F46E5
    public static final Color PRIMARY_HOVER = new Color(67, 56, 202);    // #4338CA
    public static final Color PRIMARY_PRESSED = new Color(55, 48, 163);  // #3730A3
    public static final Color PRIMARY_BLUE = new Color(59, 130, 246);    // #3B82F6

    // Màu chữ
    public static final Color TEXT_PRIMARY = new Color(15, 23, 42);      // #0F172A
    public static final Color TEXT_SECONDARY = new Color(100, 116, 139); // #64748B
    public static final Color TEXT_MUTED = new Color(148, 163, 184);     // #94A3B8

    // Đường viền
    public static final Color BORDER = new Color(226, 232, 240);         // #E2E8F0
    public static final Color BORDER_STRONG = new Color(203, 213, 225);  // #CBD5E1

    // Trạng thái
    public static final Color ONLINE = new Color(16, 185, 129);          // #10B981
    public static final Color OFFLINE = new Color(148, 163, 184);        // #94A3B8
    public static final Color DANGER = new Color(220, 38, 38);           // #DC2626
    public static final Color DANGER_HOVER = new Color(185, 28, 28);     // #B91C1C
    public static final Color DANGER_SOFT = new Color(254, 242, 242);    // #FEF2F2
    public static final Color DANGER_BORDER = new Color(254, 202, 202);  // #FECACA
    public static final Color WARNING_TEXT = new Color(180, 83, 9);      // #B45309
    public static final Color WARNING_SOFT = new Color(254, 243, 199);   // #FEF3C7
    public static final Color HIGHLIGHT_BG = new Color(254, 243, 199);   // #FEF3C7

    // Bảng màu avatar hài hòa theo hash tên
    private static final Color[] AVATAR_COLORS = {
            new Color(79, 70, 229),  // Indigo
            new Color(37, 99, 235),  // Blue
            new Color(14, 165, 233), // Sky
            new Color(13, 148, 136), // Teal
            new Color(16, 185, 129), // Emerald
            new Color(124, 58, 237), // Violet
            new Color(219, 39, 119), // Pink
            new Color(234, 88, 12)   // Orange
    };

    // Font chữ nhất quán
    public static final String FONT_FAMILY = "Segoe UI";

    public static Font font(int size) {
        return new Font(FONT_FAMILY, Font.PLAIN, size);
    }

    public static Font fontBold(int size) {
        return new Font(FONT_FAMILY, Font.BOLD, size);
    }

    public static Font fontItalic(int size) {
        return new Font(FONT_FAMILY, Font.ITALIC, size);
    }

    public static Color avatarColor(String key) {
        if (key == null || key.isEmpty()) {
            return PRIMARY;
        }
        int hash = Math.abs(key.toLowerCase().hashCode());
        return AVATAR_COLORS[hash % AVATAR_COLORS.length];
    }

    public static String initials(String displayName) {
        if (displayName == null || displayName.trim().isEmpty()) {
            return "?";
        }
        String trimmed = displayName.trim();
        String[] parts = trimmed.split("\\s+");
        if (parts.length >= 2) {
            String first = parts[0];
            String last = parts[parts.length - 1];
            return (first.substring(0, 1) + last.substring(0, 1)).toUpperCase();
        }
        return trimmed.substring(0, 1).toUpperCase();
    }

    /** Thiết lập FlatLightLaf cùng các mặc định bo góc, màu nhấn và thanh cuộn tinh tế. */
    public static void setup() {
        try {
            FlatLightLaf.setup();
        } catch (Exception e) {
            System.err.println("Không thể thiết lập FlatLaf: " + e.getMessage());
        }

        UIManager.put("defaultFont", font(13));
        UIManager.put("LabelUI", CrispLabelUI.class.getName());
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("CheckBox.arc", 5);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.focusColor", new Color(79, 70, 229, 75));
        UIManager.put("Component.focusedBorderColor", PRIMARY);
        UIManager.put("Component.borderColor", BORDER_STRONG);

        UIManager.put("Panel.background", BG_SURFACE);
        UIManager.put("OptionPane.background", BG_SURFACE);
        UIManager.put("OptionPane.messageForeground", TEXT_PRIMARY);

        // Thanh cuộn mảnh và mượt
        UIManager.put("ScrollBar.width", 8);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("ScrollBar.track", new Color(0, 0, 0, 0));
        UIManager.put("ScrollBar.thumb", new Color(203, 213, 225));
        UIManager.put("ScrollBar.hoverThumbColor", new Color(148, 163, 184));
        UIManager.put("ScrollBar.pressedThumbColor", new Color(100, 116, 139));
        UIManager.put("ScrollBar.showButtons", false);

        // Tab hiện đại trong sidebar
        UIManager.put("TabbedPane.selectedBackground", BG_SURFACE);
        UIManager.put("TabbedPane.background", BG_SURFACE);
        UIManager.put("TabbedPane.hoverColor", BG_SUBTLE);
        UIManager.put("TabbedPane.underlineColor", PRIMARY);
        UIManager.put("TabbedPane.inactiveUnderlineColor", PRIMARY);
        UIManager.put("TabbedPane.selectedForeground", PRIMARY);
        UIManager.put("TabbedPane.foreground", TEXT_SECONDARY);
        UIManager.put("TabbedPane.tabHeight", 42);
        UIManager.put("TabbedPane.tabSelectionHeight", 3);
        UIManager.put("TabbedPane.contentSeparatorHeight", 1);
        UIManager.put("TabbedPane.contentAreaColor", BORDER);
        UIManager.put("TabbedPane.showTabSeparators", false);

        // Popup menu & tooltip
        UIManager.put("PopupMenu.borderInsets", new Insets(6, 6, 6, 6));
        UIManager.put("MenuItem.selectionBackground", BG_SELECTED);
        UIManager.put("MenuItem.selectionForeground", PRIMARY);
        UIManager.put("MenuItem.margin", new Insets(6, 10, 6, 12));
        UIManager.put("ToolTip.background", TEXT_PRIMARY);
        UIManager.put("ToolTip.foreground", Color.WHITE);
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(5, 9, 5, 9));
    }
}

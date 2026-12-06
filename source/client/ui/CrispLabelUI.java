package ui;

import com.formdev.flatlaf.ui.FlatLabelUI;

import javax.swing.*;
import javax.swing.plaf.ComponentUI;
import java.awt.*;

/**
 * Mở rộng FlatLabelUI để bù sai số đo chiều rộng phông Segoe UI trên Windows HiDPI (JDK 17-22),
 * giúp loại bỏ hoàn toàn hiện tượng cắt mất 1–2 ký tự cuối ở nhãn tiếng Việt và bong bóng tin nhắn.
 */
public class CrispLabelUI extends FlatLabelUI {

    protected CrispLabelUI(boolean shared) {
        super(shared);
    }

    public static ComponentUI createUI(JComponent c) {
        return new CrispLabelUI(false);
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        Dimension d = super.getPreferredSize(c);
        if (d == null || d.width <= 0) {
            return d;
        }
        if (c instanceof JLabel) {
            String text = ((JLabel) c).getText();
            if (text != null && !text.isEmpty()) {
                int extraW = Math.min(28, Math.max(4, (int) Math.ceil(d.width * 0.07)));
                return new Dimension(d.width + extraW, d.height + 1);
            }
        }
        return d;
    }
}

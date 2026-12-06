package file_notification.view;

import ui.Icons;
import ui.Theme;
import ui.UiComponents;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;

public class ImageViewerDialog extends JDialog {
    private final byte[] imageBytes;
    private final int fileId;
    private final String fileName;
    private BufferedImage originalImage;
    private double zoomFactor = 1.0;
    private JLabel lblImage;
    private JLabel lblZoom;
    private JScrollPane scrollPane;

    public ImageViewerDialog(Frame parent, int fileId, byte[] imageBytes, String fileName) {
        super(parent, "Xem ảnh — " + fileName, true);
        this.fileId = fileId;
        this.imageBytes = imageBytes;
        this.fileName = fileName;

        setSize(860, 640);
        setLocationRelativeTo(parent);

        loadImage();
        initUI();
    }

    private void loadImage() {
        try {
            originalImage = ImageIO.read(new ByteArrayInputStream(imageBytes));
        } catch (Exception e) {
            System.err.println("[IMAGE VIEWER] Lỗi đọc ảnh: " + e.getMessage());
        }
    }

    private void initUI() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(Theme.BG_SURFACE);

        // Thanh công cụ sáng sạch
        JPanel toolBar = new JPanel(new BorderLayout(12, 0));
        toolBar.setBackground(Theme.BG_SURFACE);
        toolBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 16, 10, 16)));

        JPanel leftTools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftTools.setOpaque(false);

        JButton btnZoomOut = UiComponents.createSecondaryButton("Thu nhỏ");
        btnZoomOut.setIcon(Icons.zoomOut(14, Theme.TEXT_SECONDARY));
        btnZoomOut.setFont(Theme.fontBold(12));
        btnZoomOut.setMargin(new Insets(6, 11, 6, 12));

        lblZoom = new UiComponents.PillLabel("100%", Theme.BG_SUBTLE, Theme.TEXT_PRIMARY);
        lblZoom.setFont(Theme.fontBold(12));
        lblZoom.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        JButton btnZoomIn = UiComponents.createSecondaryButton("Phóng to");
        btnZoomIn.setIcon(Icons.zoomIn(14, Theme.TEXT_SECONDARY));
        btnZoomIn.setFont(Theme.fontBold(12));
        btnZoomIn.setMargin(new Insets(6, 11, 6, 12));

        JButton btnReset = UiComponents.createSecondaryButton("Kích thước gốc");
        btnReset.setFont(Theme.fontBold(12));
        btnReset.setMargin(new Insets(6, 11, 6, 11));

        JButton btnSave = UiComponents.createPrimaryButton("Lưu về máy");
        btnSave.setIcon(Icons.download(14, Color.WHITE));
        btnSave.setIconTextGap(6);
        btnSave.setFont(Theme.fontBold(12));
        btnSave.setMargin(new Insets(6, 14, 6, 14));

        btnZoomIn.addActionListener(e -> {
            zoomFactor = Math.min(4.0, zoomFactor * 1.25);
            updateImageDisplay();
        });

        btnZoomOut.addActionListener(e -> {
            zoomFactor = Math.max(0.2, zoomFactor / 1.25);
            updateImageDisplay();
        });

        btnReset.addActionListener(e -> {
            zoomFactor = 1.0;
            updateImageDisplay();
        });

        btnSave.addActionListener(e -> saveImageToDisk());

        leftTools.add(btnZoomOut);
        leftTools.add(lblZoom);
        leftTools.add(btnZoomIn);
        leftTools.add(btnReset);

        toolBar.add(leftTools, BorderLayout.WEST);
        toolBar.add(btnSave, BorderLayout.EAST);

        mainPanel.add(toolBar, BorderLayout.NORTH);

        // Vùng hiện ảnh nền xám đậm nhẹ để ảnh nổi bật rõ ràng
        lblImage = new JLabel();
        lblImage.setHorizontalAlignment(SwingConstants.CENTER);
        lblImage.setVerticalAlignment(SwingConstants.CENTER);

        scrollPane = new JScrollPane(lblImage);
        scrollPane.setBorder(null);
        scrollPane.getViewport().setBackground(new Color(15, 23, 42));
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        updateImageDisplay();
        setContentPane(mainPanel);
    }

    private void updateImageDisplay() {
        lblZoom.setText(Math.round(zoomFactor * 100) + "%");
        if (originalImage == null) {
            lblImage.setText("Không thể hiển thị định dạng ảnh này.");
            lblImage.setFont(Theme.font(14));
            lblImage.setForeground(Color.WHITE);
            return;
        }

        int targetWidth = (int) (originalImage.getWidth() * zoomFactor);
        int targetHeight = (int) (originalImage.getHeight() * zoomFactor);

        if (targetWidth > 0 && targetHeight > 0) {
            Image scaled = originalImage.getScaledInstance(targetWidth, targetHeight, Image.SCALE_SMOOTH);
            lblImage.setIcon(new ImageIcon(scaled));
        }
    }

    private void saveImageToDisk() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setSelectedFile(new File(fileName));
        int res = fileChooser.showSaveDialog(this);
        if (res == JFileChooser.APPROVE_OPTION
                && !file_notification.controller.FileClientManager.getInstance().isFileRecalled(fileId)) {
            File target = fileChooser.getSelectedFile();
            try (FileOutputStream fos = new FileOutputStream(target)) {
                fos.write(imageBytes);
                JOptionPane.showMessageDialog(this, "Đã lưu ảnh thành công vào:\n" + target.getAbsolutePath(),
                        "Thành công", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Lỗi khi lưu ảnh: " + ex.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}

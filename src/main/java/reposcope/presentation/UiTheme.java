package reposcope.presentation;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Central palette and reusable styling helpers for the Swing UI. */
public final class UiTheme {

    public static final Color NAVY = new Color(16, 42, 67);
    public static final Color BLUE = new Color(47, 111, 237);
    public static final Color TEAL = new Color(15, 157, 143);
    public static final Color AMBER = new Color(242, 169, 59);
    public static final Color PURPLE = new Color(126, 87, 194);
    public static final Color GREEN = new Color(32, 145, 105);
    public static final Color RED = new Color(211, 79, 79);

    public static final Color BACKGROUND = new Color(242, 246, 251);
    public static final Color SURFACE = Color.WHITE;
    public static final Color SURFACE_ALT = new Color(248, 251, 255);
    public static final Color TEXT = new Color(31, 42, 68);
    public static final Color MUTED = new Color(91, 107, 132);
    public static final Color BORDER = new Color(218, 228, 240);
    public static final Color SELECTION = new Color(214, 241, 237);

    private static final Color[] TAB_COLORS = {BLUE, GREEN, AMBER, PURPLE, TEAL, RED};

    private UiTheme() {
    }

    /** Installs the application look and feel and the shared palette. */
    public static void install() {
        try {
            UIManager.setLookAndFeel(new NimbusLookAndFeel());
        } catch (Exception ignored) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception alsoIgnored) {
                // Keep the JVM default look and feel.
            }
        }

        UIManager.put("defaultFont", new Font("Segoe UI", Font.PLAIN, 13));

        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.background", SURFACE);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("Label.disabledForeground", MUTED);

        UIManager.put("Button.background", SURFACE);
        UIManager.put("Button.foreground", TEXT);
        UIManager.put("Button.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        UIManager.put("Button.focusable", false);

        UIManager.put("TextField.background", SURFACE);
        UIManager.put("TextField.foreground", TEXT);
        UIManager.put("TextField.border", BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));
        UIManager.put("TextArea.background", SURFACE);
        UIManager.put("TextArea.foreground", TEXT);
        UIManager.put("TextArea.border", BorderFactory.createEmptyBorder(6, 8, 6, 8));
        UIManager.put("PasswordField.background", SURFACE);

        UIManager.put("ComboBox.background", SURFACE);
        UIManager.put("ComboBox.foreground", TEXT);
        UIManager.put("ComboBox.selectionBackground", SELECTION);
        UIManager.put("ComboBox.selectionForeground", TEXT);

        UIManager.put("Table.background", SURFACE);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.selectionBackground", SELECTION);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.gridColor", BORDER);
        UIManager.put("TableHeader.background", NAVY);
        UIManager.put("TableHeader.foreground", Color.WHITE);
        UIManager.put("TableHeader.cellBorder", BorderFactory.createEmptyBorder(6, 8, 6, 8));

        UIManager.put("TabbedPane.background", BACKGROUND);
        UIManager.put("TabbedPane.foreground", MUTED);
        UIManager.put("TabbedPane.contentAreaColor", SURFACE);
        UIManager.put("TabbedPane.tabAreaBackground", BACKGROUND);
        UIManager.put("TabbedPane.selected", TEAL);
        UIManager.put("TabbedPane.selectHighlight", TEAL);
        UIManager.put("TabbedPane.unselectedBackground", BACKGROUND);

        UIManager.put("ScrollPane.background", SURFACE);
        UIManager.put("Viewport.background", SURFACE);
        UIManager.put("SplitPane.background", BACKGROUND);
        UIManager.put("SplitPane.dividerSize", 8);

        UIManager.put("ToolBar.background", NAVY);
        UIManager.put("MenuBar.background", NAVY);
        UIManager.put("MenuBar.foreground", Color.WHITE);
        UIManager.put("Menu.background", SURFACE);
        UIManager.put("Menu.foreground", TEXT);
        UIManager.put("MenuItem.background", SURFACE);
        UIManager.put("MenuItem.foreground", TEXT);
        UIManager.put("MenuItem.selectionBackground", SELECTION);
        UIManager.put("MenuItem.selectionForeground", TEXT);
    }

    /** Applies coloured dots and active-tab colours to a tabbed pane. */
    public static void styleTabs(JTabbedPane tabs) {
        tabs.setOpaque(true);
        tabs.setBackground(BACKGROUND);
        for (int i = 0; i < tabs.getTabCount(); i++) {
            tabs.setIconAt(i, dot(TAB_COLORS[i % TAB_COLORS.length]));
        }
        tabs.addChangeListener(event -> {
            for (int i = 0; i < tabs.getTabCount(); i++) {
                boolean selected = i == tabs.getSelectedIndex();
                tabs.setBackgroundAt(i, selected ? TEAL : BACKGROUND);
                tabs.setForegroundAt(i, selected ? Color.WHITE : MUTED);
            }
        });
        for (int i = 0; i < tabs.getTabCount(); i++) {
            boolean selected = i == tabs.getSelectedIndex();
            tabs.setBackgroundAt(i, selected ? TEAL : BACKGROUND);
            tabs.setForegroundAt(i, selected ? Color.WHITE : MUTED);
        }
    }

    /** Gives a button the primary accent treatment. */
    public static void primary(JButton button) {
        button.setBackground(TEAL);
        button.setForeground(Color.WHITE);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(11, 125, 114)),
                BorderFactory.createEmptyBorder(6, 14, 6, 14)));
        button.setOpaque(true);
        button.setFocusPainted(false);
    }

    /** Gives a button the quiet secondary treatment. */
    public static void secondary(JButton button) {
        button.setBackground(SURFACE);
        button.setForeground(TEXT);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        button.setOpaque(true);
        button.setFocusPainted(false);
    }

    /** Border used by grouped card panels. */
    public static Border cardBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(8, 10, 8, 10));
    }

    /** Styled title border for grouped panels. */
    public static Border titledBorder(String title) {
        return BorderFactory.createTitledBorder(
                cardBorder(),
                title,
                TitledBorder.LEFT,
                TitledBorder.TOP,
                new Font("Segoe UI", Font.BOLD, 12),
                NAVY);
    }

    /** Small coloured indicator icon for tabs and legends. */
    public static Icon dot(Color color) {
        BufferedImage image = new BufferedImage(12, 12, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(color);
        g.fillOval(2, 2, 8, 8);
        g.dispose();
        return new ImageIcon(image);
    }

    /** Dark gradient header with a teal underline. */
    public static final class GradientPanel extends JPanel {

        public GradientPanel() {
            super(new BorderLayout());
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setPaint(new java.awt.GradientPaint(
                    0, 0, NAVY, getWidth(), 0, BLUE));
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setColor(TEAL);
            g2.setStroke(new BasicStroke(3f));
            g2.drawLine(0, getHeight() - 2, getWidth(), getHeight() - 2);
            g2.dispose();
        }
    }
}

package reposcope.presentation;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;

/** Small shared helpers for styled Swing panels and tables. */
final class Models {

    private Models() {
    }

    static DefaultTableModel readOnly(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    static JPanel borderedTable(String title, JTable table) {
        styleTable(table);
        return card(title, new JScrollPane(table));
    }

    static JPanel borderedTableArea(String title, Component component) {
        return card(title, new JScrollPane(component));
    }

    static void styleTable(JTable table) {
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setGridColor(UiTheme.BORDER);
        table.setIntercellSpacing(new Dimension(1, 1));
        table.setSelectionBackground(UiTheme.SELECTION);
        table.setSelectionForeground(UiTheme.TEXT);
        table.setBackground(UiTheme.SURFACE);
        table.setForeground(UiTheme.TEXT);
    }

    private static JPanel card(String title, JScrollPane content) {
        content.setBorder(BorderFactory.createEmptyBorder());
        content.setBackground(UiTheme.SURFACE);
        content.getViewport().setBackground(UiTheme.SURFACE);

        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(UiTheme.SURFACE);
        TitledBorder border = BorderFactory.createTitledBorder(
                UiTheme.cardBorder(),
                title,
                TitledBorder.LEFT,
                TitledBorder.TOP,
                new Font("Segoe UI", Font.BOLD, 12),
                UiTheme.NAVY);
        panel.setBorder(border);
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }
}

package reposcope.presentation;

import reposcope.domain.CoChangeResult;
import reposcope.domain.FileRelation;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;

/** Radial file-relationship graph for co-change analysis results. */
final class CoChangeNetworkPanel extends JPanel {

    private CoChangeResult result;

    CoChangeNetworkPanel() {
        setOpaque(true);
        setBackground(UiTheme.SURFACE);
        setPreferredSize(new Dimension(460, 250));
    }

    void setResult(CoChangeResult result) {
        this.result = result;
        repaint();
    }

    void clear() {
        result = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());

        if (result == null) {
            drawCentered(g, "Select a file and click Analyze co-change",
                    UiTheme.MUTED, getWidth() / 2, getHeight() / 2);
            g.dispose();
            return;
        }

        g.setFont(getFont().deriveFont(Font.BOLD, 11f));
        g.setColor(UiTheme.NAVY);
        g.drawString("Selected file: " + shorten(result.selectedFile(), 58), 14, 20);

        List<FileRelation> related = result.relatedFiles();
        if (related.isEmpty()) {
            drawCentered(g, "No related files found", UiTheme.MUTED,
                    getWidth() / 2, getHeight() / 2);
            g.dispose();
            return;
        }

        int centerX = getWidth() / 2;
        int centerY = getHeight() / 2 + 12;
        int radius = Math.max(50, Math.min(getWidth(), getHeight()) / 2 - 66);
        int maxCount = related.stream().mapToInt(FileRelation::coChangeCount).max().orElse(1);

        for (int i = 0; i < related.size(); i++) {
            double angle = -Math.PI / 2 + (2 * Math.PI * i / related.size());
            int x = centerX + (int) Math.round(radius * Math.cos(angle));
            int y = centerY + (int) Math.round(radius * Math.sin(angle));
            FileRelation relation = related.get(i);

            float width = 1f + 4f * relation.coChangeCount() / Math.max(1, maxCount);
            g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(UiTheme.BLUE.getRed(), UiTheme.BLUE.getGreen(),
                    UiTheme.BLUE.getBlue(), 75));
            g.drawLine(centerX, centerY, x, y);
        }

        for (int i = 0; i < related.size(); i++) {
            double angle = -Math.PI / 2 + (2 * Math.PI * i / related.size());
            int x = centerX + (int) Math.round(radius * Math.cos(angle));
            int y = centerY + (int) Math.round(radius * Math.sin(angle));
            FileRelation relation = related.get(i);

            g.setColor(i % 2 == 0 ? UiTheme.BLUE : UiTheme.PURPLE);
            g.fillOval(x - 8, y - 8, 16, 16);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2f));
            g.drawOval(x - 8, y - 8, 16, 16);

            String label = shorten(relation.file(), 26)
                    + " (" + relation.coChangeCount() + ")";
            drawNodeLabel(g, label, x, y, centerX);
        }

        g.setColor(UiTheme.TEAL);
        g.fillOval(centerX - 14, centerY - 14, 28, 28);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(2f));
        g.drawOval(centerX - 14, centerY - 14, 28, 28);
        g.dispose();
    }

    private void drawNodeLabel(Graphics2D g, String label, int nodeX, int nodeY, int centerX) {
        g.setFont(getFont().deriveFont(Font.PLAIN, 10f));
        FontMetrics metrics = g.getFontMetrics();
        int textX = nodeX >= centerX ? nodeX + 12 : nodeX - 12 - metrics.stringWidth(label);
        textX = Math.max(4, Math.min(textX, getWidth() - metrics.stringWidth(label) - 4));
        int textY = Math.max(14, Math.min(nodeY + 4, getHeight() - 6));
        g.setColor(UiTheme.TEXT);
        g.drawString(label, textX, textY);
    }

    private void drawCentered(Graphics2D g, String text, Color color, int centerX, int baselineY) {
        g.setFont(getFont().deriveFont(Font.PLAIN, 12f));
        FontMetrics metrics = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, centerX - metrics.stringWidth(text) / 2, baselineY);
    }

    private static String shorten(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() <= maxLength ? text : "..." + text.substring(text.length() - maxLength + 3);
    }
}

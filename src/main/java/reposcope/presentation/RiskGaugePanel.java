package reposcope.presentation;

import reposcope.domain.RiskLevel;
import reposcope.domain.RiskReport;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** Semi-circular LOW / MEDIUM / HIGH gauge for a pre-merge risk report. */
final class RiskGaugePanel extends JPanel {

    private static final int PREFERRED_WIDTH = 390;
    private static final int PREFERRED_HEIGHT = 225;
    private static final int LABEL_GAP = 12;
    private static final int EDGE_MARGIN = 10;

    private RiskReport report;

    RiskGaugePanel() {
        setOpaque(true);
        setBackground(UiTheme.SURFACE);
        setPreferredSize(new Dimension(PREFERRED_WIDTH, PREFERRED_HEIGHT));
    }

    void setReport(RiskReport report) {
        this.report = report;
        repaint();
    }

    void clear() {
        report = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());

        if (report == null) {
            drawCentered(g, "Select two branches and click Assess risk", UiTheme.MUTED,
                    getWidth() / 2, getHeight() / 2);
            g.dispose();
            return;
        }

        int centerX = getWidth() / 2;
        int centerY = getHeight() - 56;
        int radius = Math.max(24, Math.min(getWidth() / 2 - 50, getHeight() - 92));

        g.setStroke(new BasicStroke(16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        drawZone(g, centerX, centerY, radius, 180, UiTheme.GREEN);
        drawZone(g, centerX, centerY, radius, 120, UiTheme.AMBER);
        drawZone(g, centerX, centerY, radius, 60, UiTheme.RED);

        RiskLevel level = report.riskLevel();
        double angle = switch (level) {
            case LOW -> 150;
            case MEDIUM -> 90;
            case HIGH -> 30;
        };
        double radians = Math.toRadians(angle);
        int needleX = centerX + (int) Math.round(radius * 0.72 * Math.cos(radians));
        int needleY = centerY - (int) Math.round(radius * 0.72 * Math.sin(radians));

        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(UiTheme.NAVY);
        g.drawLine(centerX, centerY, needleX, needleY);
        g.fillOval(centerX - 7, centerY - 7, 14, 14);

        g.setFont(getFont().deriveFont(Font.BOLD, 20f));
        drawCentered(g, level.name(), riskColor(level), centerX, centerY - 20);

        drawZoneLabels(g, centerX, centerY, radius);

        String detail = "Overlap: " + report.overlappingFiles().size()
                + "   Potential conflicts: " + report.potentialConflicts().size();
        g.setFont(getFont().deriveFont(Font.PLAIN, 11f));
        g.setColor(UiTheme.MUTED);
        drawCentered(g, detail, UiTheme.MUTED, centerX, centerY + 48);
        g.dispose();
    }

    private void drawZoneLabels(Graphics2D g, int centerX, int centerY, int radius) {
        String[] labels = {"LOW", "MEDIUM", "HIGH"};
        Font labelFont = getFont().deriveFont(Font.PLAIN, getWidth() < 280 ? 10f : 11f);
        g.setFont(labelFont);

        FontMetrics metrics = g.getFontMetrics();
        int[] widths = new int[labels.length];
        int totalWidth = 0;
        for (int i = 0; i < labels.length; i++) {
            widths[i] = metrics.stringWidth(labels[i]);
            totalWidth += widths[i];
        }

        while (totalWidth + LABEL_GAP * 2 > getWidth() - EDGE_MARGIN * 2
                && labelFont.getSize2D() > 8f) {
            labelFont = labelFont.deriveFont(labelFont.getSize2D() - 0.5f);
            g.setFont(labelFont);
            metrics = g.getFontMetrics();
            totalWidth = 0;
            for (int i = 0; i < labels.length; i++) {
                widths[i] = metrics.stringWidth(labels[i]);
                totalWidth += widths[i];
            }
        }

        int[] centers = {centerX - radius, centerX, centerX + radius};
        for (int i = 0; i < labels.length; i++) {
            int halfWidth = widths[i] / 2;
            centers[i] = Math.max(halfWidth + EDGE_MARGIN,
                    Math.min(getWidth() - halfWidth - EDGE_MARGIN, centers[i]));
        }

        if (labelsOverlap(centers, widths)) {
            int availableWidth = getWidth() - EDGE_MARGIN * 2;
            int gap = Math.max(4, (availableWidth - totalWidth) / 2);
            int rowWidth = totalWidth + gap * 2;
            int cursor = Math.max(EDGE_MARGIN, (getWidth() - rowWidth) / 2);
            for (int i = 0; i < labels.length; i++) {
                centers[i] = cursor + widths[i] / 2;
                cursor += widths[i] + gap;
            }
        }

        int baseline = centerY + 24;
        for (int i = 0; i < labels.length; i++) {
            drawCentered(g, labels[i], UiTheme.MUTED, centers[i], baseline);
        }
    }

    private static boolean labelsOverlap(int[] centers, int[] widths) {
        return centers[0] + widths[0] / 2 + LABEL_GAP > centers[1] - widths[1] / 2
                || centers[1] + widths[1] / 2 + LABEL_GAP > centers[2] - widths[2] / 2;
    }

    private void drawZone(Graphics2D g, int centerX, int centerY, int radius, int startAngle, Color color) {
        g.setColor(color);
        g.drawArc(centerX - radius, centerY - radius, radius * 2, radius * 2, startAngle, -60);
    }

    private void drawCentered(Graphics2D g, String text, Color color, int centerX, int baselineY) {
        FontMetrics metrics = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, centerX - metrics.stringWidth(text) / 2, baselineY);
    }

    private static Color riskColor(RiskLevel level) {
        return switch (level) {
            case LOW -> UiTheme.GREEN;
            case MEDIUM -> UiTheme.AMBER;
            case HIGH -> UiTheme.RED;
        };
    }
}

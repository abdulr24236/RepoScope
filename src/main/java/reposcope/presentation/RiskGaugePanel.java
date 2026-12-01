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

    private RiskReport report;

    RiskGaugePanel() {
        setOpaque(true);
        setBackground(UiTheme.SURFACE);
        setPreferredSize(new Dimension(390, 205));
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
        int centerY = getHeight() - 48;
        int radius = Math.max(24, Math.min(getWidth() / 2 - 42, getHeight() - 78));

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

        g.setFont(getFont().deriveFont(Font.PLAIN, 11f));
        g.setColor(UiTheme.MUTED);
        drawCentered(g, "LOW", UiTheme.MUTED, centerX - radius / 2, centerY + 28);
        drawCentered(g, "MEDIUM", UiTheme.MUTED, centerX, centerY + 28);
        drawCentered(g, "HIGH", UiTheme.MUTED, centerX + radius / 2, centerY + 28);

        String detail = "Overlap: " + report.overlappingFiles().size()
                + "   Potential conflicts: " + report.potentialConflicts().size();
        g.setFont(getFont().deriveFont(Font.PLAIN, 11f));
        g.setColor(UiTheme.MUTED);
        drawCentered(g, detail, UiTheme.MUTED, centerX, centerY + 48);
        g.dispose();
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

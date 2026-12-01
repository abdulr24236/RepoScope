package reposcope.presentation;

import reposcope.domain.Commit;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Compact GitHub-style heatmap of commit activity over the last twelve weeks. */
final class CommitHeatmapPanel extends JPanel {

    private static final int WEEKS = 12;
    private static final int CELL = 18;
    private static final int GRID_LEFT = 46;
    private static final int GRID_TOP = 28;
    private static final DateTimeFormatter TOOLTIP_DATE =
            DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);

    private final Map<LocalDate, Integer> counts = new HashMap<>();
    private LocalDate startDate = startOfCurrentWeek().minusWeeks(WEEKS - 1);
    private int maxCount = 1;

    CommitHeatmapPanel() {
        setOpaque(true);
        setBackground(UiTheme.SURFACE);
        setPreferredSize(new Dimension(430, 196));
        setToolTipText(" ");
    }

    void setCommits(List<Commit> commits) {
        counts.clear();
        for (Commit commit : commits) {
            LocalDate day = commit.committedAt().atZone(ZoneId.systemDefault()).toLocalDate();
            counts.merge(day, 1, Integer::sum);
        }
        startDate = startOfCurrentWeek().minusWeeks(WEEKS - 1);
        maxCount = Math.max(1, counts.values().stream().mapToInt(Integer::intValue).max().orElse(1));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());

        drawMonthLabels(g);
        drawDayLabels(g);
        drawCells(g);
        drawLegend(g);
        g.dispose();
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int x = event.getX() - GRID_LEFT;
        int y = event.getY() - GRID_TOP;
        if (x < 0 || y < 0) {
            return null;
        }
        int week = x / CELL;
        int day = y / CELL;
        if (week < 0 || week >= WEEKS || day < 0 || day >= 7) {
            return null;
        }
        LocalDate date = startDate.plusWeeks(week).plusDays(day);
        int count = counts.getOrDefault(date, 0);
        return "<html><b>" + TOOLTIP_DATE.format(date) + "</b><br>"
                + count + (count == 1 ? " commit" : " commits") + "</html>";
    }

    private void drawMonthLabels(Graphics2D g) {
        g.setFont(getFont().deriveFont(Font.PLAIN, 10f));
        g.setColor(UiTheme.MUTED);
        int lastMonth = -1;
        for (int week = 0; week < WEEKS; week++) {
            LocalDate monday = startDate.plusWeeks(week);
            if (monday.getMonthValue() == lastMonth) {
                continue;
            }
            lastMonth = monday.getMonthValue();
            String label = monday.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            g.drawString(label, GRID_LEFT + week * CELL, 14);
        }
    }

    private void drawDayLabels(Graphics2D g) {
        g.setFont(getFont().deriveFont(Font.PLAIN, 10f));
        g.setColor(UiTheme.MUTED);
        FontMetrics metrics = g.getFontMetrics();
        for (int day = 0; day < 7; day += 2) {
            String label = DayOfWeek.of(day + 1).getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
            int x = GRID_LEFT - metrics.stringWidth(label) - 8;
            int y = GRID_TOP + day * CELL + CELL - 5;
            g.drawString(label, x, y);
        }
    }

    private void drawCells(Graphics2D g) {
        for (int week = 0; week < WEEKS; week++) {
            for (int day = 0; day < 7; day++) {
                LocalDate date = startDate.plusWeeks(week).plusDays(day);
                int count = counts.getOrDefault(date, 0);
                g.setColor(heatColor(count));
                g.fillRoundRect(
                        GRID_LEFT + week * CELL,
                        GRID_TOP + day * CELL,
                        CELL - 3,
                        CELL - 3,
                        4,
                        4);
            }
        }
    }

    private void drawLegend(Graphics2D g) {
        int y = GRID_TOP + 7 * CELL + 18;
        g.setFont(getFont().deriveFont(Font.PLAIN, 10f));
        g.setColor(UiTheme.MUTED);
        g.drawString("Less", GRID_LEFT, y + 10);
        int x = GRID_LEFT + 30;
        for (int level = 0; level < 5; level++) {
            g.setColor(heatColor(level == 0 ? 0 : (int) Math.ceil(maxCount * level / 4.0)));
            g.fillRoundRect(x, y, 14, 14, 3, 3);
            x += 18;
        }
        g.setColor(UiTheme.MUTED);
        g.drawString("More", x + 2, y + 10);
    }

    private Color heatColor(int count) {
        if (count <= 0) {
            return new Color(237, 243, 250);
        }
        double ratio = Math.min(1.0, count / (double) maxCount);
        return blend(new Color(205, 235, 231), UiTheme.TEAL, 0.3 + 0.7 * ratio);
    }

    private static Color blend(Color start, Color end, double amount) {
        double clamped = Math.max(0, Math.min(1, amount));
        int red = (int) Math.round(start.getRed() + (end.getRed() - start.getRed()) * clamped);
        int green = (int) Math.round(start.getGreen() + (end.getGreen() - start.getGreen()) * clamped);
        int blue = (int) Math.round(start.getBlue() + (end.getBlue() - start.getBlue()) * clamped);
        return new Color(red, green, blue);
    }

    private static LocalDate startOfCurrentWeek() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}

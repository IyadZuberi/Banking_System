package bank.ui.chart;

import bank.model.Money;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A line chart of a balance over time, drawn with Java2D. Points are evenly spaced, one per transaction. */
public final class LineChart extends JComponent {

    private final List<LocalDate> dates = new ArrayList<>();
    private final List<BigDecimal> values = new ArrayList<>();
    private final Color colour;

    public LineChart(Color colour) {
        this.colour = colour;
        setPreferredSize(new Dimension(320, 200));
        setOpaque(false);
    }

    public void setPoints(List<LocalDate> newDates, List<BigDecimal> newValues) {
        dates.clear();
        values.clear();
        dates.addAll(newDates);
        values.addAll(newValues);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int width = getWidth();
        int height = getHeight();
        FontMetrics metrics = g.getFontMetrics();
        if (values.size() < 2) {
            g.setColor(Color.GRAY);
            g.drawString(values.isEmpty() ? "Select an account" : "Not enough history yet", 12, height / 2);
            g.dispose();
            return;
        }

        BigDecimal min = values.get(0);
        BigDecimal max = values.get(0);
        for (BigDecimal v : values) {
            min = min.min(v);
            max = max.max(v);
        }
        if (min.signum() > 0) {
            min = BigDecimal.ZERO;                // always show from zero when there is no overdraft
        }
        if (max.compareTo(min) == 0) {
            max = min.add(BigDecimal.ONE);
        }
        int left = 8;
        int right = width - 8;
        int top = metrics.getHeight() + 4;
        int bottom = height - metrics.getHeight() - 10;
        double range = max.subtract(min).doubleValue();

        int n = values.size();
        int[] xs = new int[n];
        int[] ys = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = left + (int) Math.round((right - left) * i / (double) (n - 1));
            ys[i] = bottom - (int) Math.round((bottom - top) * values.get(i).subtract(min).doubleValue() / range);
        }

        // zero line when the chart spans negative values
        if (min.signum() < 0) {
            int zeroY = bottom - (int) Math.round((bottom - top) * BigDecimal.ZERO.subtract(min).doubleValue() / range);
            g.setColor(new Color(0xC9CFDD));
            g.drawLine(left, zeroY, right, zeroY);
        }

        Polygon area = new Polygon();
        area.addPoint(xs[0], bottom);
        for (int i = 0; i < n; i++) {
            area.addPoint(xs[i], ys[i]);
        }
        area.addPoint(xs[n - 1], bottom);
        g.setPaint(new GradientPaint(0, top, new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), 90),
                0, bottom, new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), 5)));
        g.fillPolygon(area);

        g.setColor(colour);
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 1; i < n; i++) {
            g.drawLine(xs[i - 1], ys[i - 1], xs[i], ys[i]);
        }
        for (int i = 0; i < n; i++) {
            g.fillOval(xs[i] - 3, ys[i] - 3, 7, 7);
        }

        g.setColor(new Color(0x6B7385));
        g.drawString(Money.format(max), left, metrics.getAscent());
        String last = Money.format(values.get(n - 1));
        g.drawString(last, right - metrics.stringWidth(last), ys[n - 1] > top + 14 ? ys[n - 1] - 8 : ys[n - 1] + 16);
        g.drawString(dates.get(0).toString(), left, height - 4);
        String end = dates.get(n - 1).toString();
        g.drawString(end, right - metrics.stringWidth(end), height - 4);
        g.dispose();
    }
}

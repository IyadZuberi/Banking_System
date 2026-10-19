package bank.ui.chart;

import bank.model.Money;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** A simple vertical bar chart of money amounts, drawn with Java2D. */
public final class BarChart extends JComponent {

    /** One bar. */
    public record Bar(String label, BigDecimal value, Color colour) {
    }

    private List<Bar> bars = new ArrayList<>();

    public BarChart() {
        setPreferredSize(new Dimension(360, 220));
        setOpaque(false);
    }

    public void setBars(List<Bar> newBars) {
        bars = new ArrayList<>(newBars);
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
        int top = metrics.getHeight() + 6;
        int bottom = height - metrics.getHeight() - 8;
        int base = bottom;

        if (bars.isEmpty()) {
            g.setColor(Color.GRAY);
            g.drawString("No data yet", 10, height / 2);
            g.dispose();
            return;
        }
        BigDecimal max = BigDecimal.ONE;
        for (Bar bar : bars) {
            max = max.max(bar.value().abs());
        }
        int slot = width / bars.size();
        int barWidth = Math.min(80, slot - 24);
        g.setColor(new Color(0xE3E7F0));
        g.drawLine(0, base, width, base);
        for (int i = 0; i < bars.size(); i++) {
            Bar bar = bars.get(i);
            int x = i * slot + (slot - barWidth) / 2;
            int barHeight = (int) Math.round((base - top) * bar.value().abs().doubleValue() / max.doubleValue());
            barHeight = Math.max(barHeight, bar.value().signum() == 0 ? 0 : 3);
            g.setColor(bar.colour());
            g.fillRoundRect(x, base - barHeight, barWidth, barHeight + 6, 10, 10);
            g.setColor(getForeground());
            String amount = Money.format(bar.value());
            g.drawString(amount, x + (barWidth - metrics.stringWidth(amount)) / 2, base - barHeight - 4);
            g.setColor(new Color(0x6B7385));
            g.drawString(bar.label(), x + (barWidth - metrics.stringWidth(bar.label())) / 2, height - 6);
        }
        g.dispose();
    }
}

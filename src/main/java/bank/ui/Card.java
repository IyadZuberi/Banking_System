package bank.ui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/** A white rounded panel, optionally with a title, used to group content on the dashboard. */
public class Card extends JPanel {

    public Card(String title) {
        super(new BorderLayout(0, 8));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        if (title != null) {
            JLabel label = new JLabel(title);
            label.setFont(label.getFont().deriveFont(Font.BOLD, 14f));
            label.setForeground(Theme.MUTED);
            add(label, BorderLayout.NORTH);
        }
    }

    public Card(String title, JComponent content) {
        this(title);
        add(content, BorderLayout.CENTER);
    }

    /** A small card showing one big number with a caption. */
    public static Card figure(String caption, String value, Color valueColour) {
        Card card = new Card(caption);
        JLabel number = new JLabel(value, SwingConstants.LEFT);
        number.setFont(number.getFont().deriveFont(Font.BOLD, 26f));
        number.setForeground(valueColour);
        card.add(number, BorderLayout.CENTER);
        return card;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(Theme.CARD);
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        g2.setColor(Theme.CARD_BORDER);
        g2.setStroke(new BasicStroke(1f));
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
        g2.dispose();
        super.paintComponent(g);
    }
}

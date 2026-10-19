package bank.ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.UIManager;
import java.awt.Color;
import java.awt.Font;

/** Colours and the look-and-feel set-up shared by every screen. */
public final class Theme {

    public static final Color ACCENT = new Color(0x2F5BEA);
    public static final Color ACCENT_DARK = new Color(0x1E3FB0);
    public static final Color POSITIVE = new Color(0x1F8A4C);
    public static final Color NEGATIVE = new Color(0xC0392B);
    public static final Color CARD = Color.WHITE;
    public static final Color CARD_BORDER = new Color(0xDDE3EE);
    public static final Color BACKGROUND = new Color(0xF4F6FB);
    public static final Color MUTED = new Color(0x6B7385);

    private Theme() {
    }

    /** Installs the modern light look-and-feel with rounded controls and an accent colour. */
    public static void install() {
        UIManager.put("Component.arc", 10);
        UIManager.put("Button.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 12);
        UIManager.put("TabbedPane.showTabSeparators", true);
        UIManager.put("TabbedPane.tabHeight", 38);
        UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.intercellSpacing", new java.awt.Dimension(0, 1));
        UIManager.put("Table.rowHeight", 28);
        UIManager.put("TableHeader.height", 32);
        UIManager.put("TableHeader.font", new Font(Font.SANS_SERIF, Font.BOLD, 13));
        UIManager.put("@accentColor", ACCENT);
        FlatLightLaf.setup();
    }
}

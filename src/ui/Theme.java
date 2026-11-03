package ui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.UIManager;

/**
 * Kotahub's single source of look and feel.
 *
 * <p>Before this existed every screen carried its own colours and fonts: an Impact wordmark, three
 * shades of red, hard-coded 280px panels. FlatLaf was installed but almost nothing used it, which is
 * why the terminal looked like several applications stitched together. Everything visual now comes
 * from here - FlatLaf defaults, the brand palette, and the four button styles the till needs.
 */
public final class Theme {
    public static final Color BRAND = new Color(0xE2, 0x62, 0x2B);
    public static final Color BRAND_HOVER = new Color(0xCF, 0x54, 0x1F);
    public static final Color BRAND_PRESSED = new Color(0xB8, 0x4A, 0x1B);
    public static final Color INK = new Color(0x22, 0x1D, 0x1A);
    public static final Color MUTED = new Color(0x76, 0x6C, 0x65);
    public static final Color SURFACE = new Color(0xF7, 0xF5, 0xF2);
    public static final Color CARD = Color.WHITE;
    public static final Color BORDER = new Color(0xE4, 0xDE, 0xD8);
    public static final Color SUCCESS = new Color(0x2E, 0x7D, 0x32);
    public static final Color DANGER = new Color(0xB3, 0x26, 0x1D);
    public static final Color DANGER_SOFT = new Color(0xFB, 0xEC, 0xEA);

    /** First family that is actually installed, so the till looks the same on Windows and Linux. */
    private static final String[] PREFERRED_FAMILIES = {
            "Inter", "Segoe UI", "Ubuntu", "Noto Sans", "Cantarell", "DejaVu Sans", "SansSerif"};

    private static String family = "SansSerif";

    private Theme() {
    }

    /** Installs FlatLaf and the till's defaults. Call once, before any window is built. */
    public static void install() {
        FlatLightLaf.setup();
        family = pickFamily();

        UIManager.put("defaultFont", body(13));
        UIManager.put("Component.arc", 12);
        UIManager.put("Button.arc", 12);
        UIManager.put("TextComponent.arc", 10);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("Component.innerFocusWidth", 0);
        UIManager.put("Component.focusColor", BRAND);
        UIManager.put("Component.accentColor", BRAND);
        UIManager.put("Button.margin", new Insets(9, 18, 9, 18));
        UIManager.put("Panel.background", SURFACE);
        UIManager.put("Table.rowHeight", 32);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.intercellSpacing", new Dimension(0, 1));
        UIManager.put("Table.selectionBackground", new Color(0xFD, 0xEE, 0xE7));
        UIManager.put("Table.selectionForeground", INK);
        UIManager.put("ScrollBar.width", 10);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.trackArc", 999);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("ComboBox.arc", 10);
        UIManager.put("TitlePane.unifiedBackground", true);
        UIManager.put("TitlePane.background", SURFACE);
    }

    private static String pickFamily() {
        Set<String> installed = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String candidate : PREFERRED_FAMILIES) {
            if (installed.contains(candidate)) {
                return candidate;
            }
        }
        return "SansSerif";
    }

    public static Font body(float size) {
        return new Font(family, Font.PLAIN, Math.round(size));
    }

    public static Font strong(float size) {
        return new Font(family, Font.BOLD, Math.round(size));
    }

    public static JLabel title(String text, float size) {
        JLabel label = new JLabel(text);
        label.setFont(strong(size));
        label.setForeground(INK);
        return label;
    }

    public static JLabel muted(String text, float size) {
        JLabel label = new JLabel(text);
        label.setFont(body(size));
        label.setForeground(MUTED);
        return label;
    }

    /** The one call to action on a screen. */
    public static JButton primary(String text) {
        return styled(text, "background:#E2622B; foreground:#FFFFFF; hoverBackground:#CF541F;"
                + " pressedBackground:#B84A1B; focusedBackground:#E2622B; borderWidth:0; focusWidth:0;"
                + " font:bold +1;");
    }

    /** A quiet action that sits beside the primary one. */
    public static JButton secondary(String text) {
        return styled(text, "background:#FFFFFF; foreground:#221D1A; borderColor:#E4DED8;"
                + " hoverBackground:#F3EEE9; pressedBackground:#EDE6E0; focusWidth:0;");
    }

    /** Destructive, and never the default button on a screen. */
    public static JButton danger(String text) {
        return styled(text, "background:#B3261D; foreground:#FFFFFF; hoverBackground:#9C2018;"
                + " pressedBackground:#871B14; borderWidth:0; focusWidth:0; font:bold +1;");
    }

    private static JButton styled(String text, String style) {
        JButton button = new JButton(text);
        button.setFont(strong(13));
        button.putClientProperty(FlatClientProperties.STYLE, style);
        return button;
    }

    /** Rounded white card with a hairline border, used for every panel that holds content. */
    public static JPanel card() {
        JPanel panel = new JPanel();
        panel.putClientProperty(FlatClientProperties.STYLE,
                "background:#FFFFFF; arc:16; border:1,1,1,1,#E4DED8");
        return panel;
    }

    /** A padded section inside a card: small caps heading, then the content. */
    public static JLabel sectionLabel(String text) {
        JLabel label = new JLabel(text.toUpperCase());
        label.setFont(strong(11));
        label.setForeground(MUTED);
        label.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        return label;
    }

    /** FlatLaf-styled text input, used instead of the custom-painted field. */
    public static void styleField(JComponent field) {
        field.putClientProperty(FlatClientProperties.STYLE, "arc:10; margin:7,10,7,10;");
    }

    /** Removes the default scroll pane chrome so the content, not the frame, is what you see. */
    public static void flatten(javax.swing.JScrollPane pane) {
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setViewportBorder(BorderFactory.createEmptyBorder());
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        pane.getVerticalScrollBar().setUnitIncrement(18);
    }
}

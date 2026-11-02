package SwingComponents;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.plaf.basic.BasicScrollBarUI;

public class ModernScrollBarUI extends BasicScrollBarUI {

    private static final int THUMB_SIZE = 8;
    private static final Color THUMB_COLOR = new Color(80, 80, 80);
    private static final Color THUMB_HOVER_COLOR = new Color(60, 60, 60);
    private static final Color TRACK_COLOR = new Color(245, 245, 245);

    @Override
    protected JButton createDecreaseButton(int orientation) {
        return createInvisibleButton();
    }

    @Override
    protected JButton createIncreaseButton(int orientation) {
        return createInvisibleButton();
    }

    private JButton createInvisibleButton() {
        JButton button = new JButton();
        button.setOpaque(false);
        button.setFocusable(false);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setContentAreaFilled(false);
        return button;
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(TRACK_COLOR);
        
        if (scrollbar.getOrientation() == JScrollBar.VERTICAL) {
            g2.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
        } else {
            g2.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
        }
        
        g2.dispose();
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
        if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        Color thumbColor = isThumbRollover() ? THUMB_HOVER_COLOR : THUMB_COLOR;
        g2.setColor(thumbColor);

        int x, y, width, height;
        int cornerRadius = 4;

        if (scrollbar.getOrientation() == JScrollBar.VERTICAL) {
            x = thumbBounds.x + (thumbBounds.width - THUMB_SIZE) / 2;
            y = thumbBounds.y;
            width = THUMB_SIZE;
            height = Math.max(thumbBounds.height, THUMB_SIZE * 2);
        } else {
            x = thumbBounds.x;
            y = thumbBounds.y + (thumbBounds.height - THUMB_SIZE) / 2;
            width = Math.max(thumbBounds.width, THUMB_SIZE * 2);
            height = THUMB_SIZE;
        }

        g2.fillRoundRect(x, y, width, height, cornerRadius, cornerRadius);
        g2.dispose();
    }

    @Override
    protected void configureScrollBarColors() {
        // Remove default colors to prevent conflicts
        thumbHighlightColor = null;
        thumbDarkShadowColor = null;
        thumbLightShadowColor = null;
    }
}
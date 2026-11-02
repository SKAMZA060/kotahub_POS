package Swing;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

public class MyTextField extends JTextField {

    private Icon prefixIcon;
    private Icon suffixIcon;
    private String hint = "";
    private Color hintColor = new Color(200, 200, 200);
    private Color backgroundColor = new Color(230, 245, 241);

    public MyTextField() {
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setOpaque(false); // Make it transparent so our custom painting works
        setForeground(Color.decode("#7A8C8D"));
        setFont(new java.awt.Font("sansserif", 0, 13));
        setSelectionColor(new Color(75, 175, 152));
        
        // Listen for property changes to handle background color changes
        addPropertyChangeListener("background", evt -> {
            repaint();
        });
    }

    public String getHint() {
        return hint;
    }

    public void setHint(String hint) {
        this.hint = hint;
        repaint();
    }

    public Icon getPrefixIcon() {
        return prefixIcon;
    }

    public void setPrefixIcon(Icon prefixIcon) {
        this.prefixIcon = prefixIcon;
        initBorder();
        repaint();
    }

    public Icon getSuffixIcon() {
        return suffixIcon;
    }

    public void setSuffixIcon(Icon suffixIcon) {
        this.suffixIcon = suffixIcon;
        initBorder();
        repaint();
    }

    public Color getHintColor() {
        return hintColor;
    }

    public void setHintColor(Color hintColor) {
        this.hintColor = hintColor;
        repaint();
    }

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public void setBackgroundColor(Color backgroundColor) {
        this.backgroundColor = backgroundColor;
        repaint();
    }

    @Override
    public void setBackground(Color bg) {
        backgroundColor = bg;
        repaint();
    }

    @Override
    public Color getBackground() {
        return backgroundColor;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Paint the background
        g2.setColor(backgroundColor);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 5, 5);
        
        // Paint icons first
        paintIcon(g);
        
        // Paint the component content with proper margins for icons
        Graphics2D g2d = (Graphics2D) g.create();
        try {
            // Set clipping area to avoid painting over icons
            int leftInset = 10;
            int rightInset = 10;
            
            if (prefixIcon != null) {
                leftInset = prefixIcon.getIconWidth() + 20;
            }
            if (suffixIcon != null) {
                rightInset = suffixIcon.getIconWidth() + 20;
            }
            
            g2d.clipRect(leftInset - 5, 0, getWidth() - leftInset - rightInset + 10, getHeight());
            super.paintComponent(g2d);
        } finally {
            g2d.dispose();
        }
    }

    @Override
    public void paint(Graphics g) {
        super.paint(g);
        if (getText().isEmpty() && !hint.isEmpty()) {
            int h = getHeight();
            ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Insets ins = getInsets();
            FontMetrics fm = g.getFontMetrics();
            
            // Adjust hint position based on prefix icon
            int x = ins.left;
            if (prefixIcon != null) {
                x = prefixIcon.getIconWidth() + 15;
            }
            
            g.setColor(hintColor);
            g.drawString(hint, x, h / 2 + fm.getAscent() / 2 - 2);
        }
    }

    private void paintIcon(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        
        // Paint prefix icon
        if (prefixIcon != null) {
            int y = (getHeight() - prefixIcon.getIconHeight()) / 2;
            // Use drawIcon instead of drawing Image directly for better compatibility
            prefixIcon.paintIcon(this, g2, 10, y);
        }
        
        // Paint suffix icon
        if (suffixIcon != null) {
            int y = (getHeight() - suffixIcon.getIconHeight()) / 2;
            int x = getWidth() - suffixIcon.getIconWidth() - 10;
            suffixIcon.paintIcon(this, g2, x, y);
        }
    }

    private void initBorder() {
        int left = 10;
        int right = 10;
        
        if (prefixIcon != null) {
            left = prefixIcon.getIconWidth() + 20; // More space for better appearance
        }
        if (suffixIcon != null) {
            right = suffixIcon.getIconWidth() + 20; // More space for better appearance
        }
        setBorder(new EmptyBorder(10, left, 10, right));
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension dim = super.getPreferredSize();
        if (prefixIcon != null) {
            dim.width += prefixIcon.getIconWidth() + 10;
        }
        if (suffixIcon != null) {
            dim.width += suffixIcon.getIconWidth() + 10;
        }
        return dim;
    }

    @Override
    public Dimension getMinimumSize() {
        Dimension dim = super.getMinimumSize();
        if (prefixIcon != null) {
            dim.width += prefixIcon.getIconWidth() + 10;
        }
        if (suffixIcon != null) {
            dim.width += suffixIcon.getIconWidth() + 10;
        }
        return dim;
    }

    // Ensure proper UI updates when look and feel changes
    @Override
    public void updateUI() {
        super.updateUI();
        setOpaque(false);
        initBorder();
    }
} 
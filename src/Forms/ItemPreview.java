package Forms;

import Models.Product;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.Icon;
import javax.swing.JPanel;
import javax.swing.Timer;
import ui.Theme;

/**
 * The big preview of whichever item was last tapped.
 *
 * <p>A grid tile is 150px wide and shows a name and a price. That is enough to sell from, and not
 * enough to check you are selling the right thing - a photo at tile size cannot answer "is this the
 * large kota or the small one". This panel is the answer: one item, at a size where the photo is
 * actually legible.
 *
 * <p>Everything is drawn rather than laid out with components. Two reasons:
 *
 * <ul>
 *   <li>The panel is animated in on every selection, and moving or resizing real components inside a
 *       running animation forces a layout pass per frame, which is what makes a Swing animation look
 *       choppy even at a high frame rate.</li>
 *   <li>Text and image are drawn with one alpha, so they fade together instead of each component
 *       repainting on a different schedule.</li>
 * </ul>
 *
 * <p>The timer runs at 60fps and repaints this panel only, never its parent.
 */
public final class ItemPreview extends JPanel {

    /** One frame at 60fps. Smooth enough that the eye reads a fade rather than a few steps. */
    private static final int FRAME_MS = 16;

    /** Long enough to be seen as motion, short enough not to keep a cashier waiting. */
    private static final int DURATION_MS = 220;

    private static final int PADDING = 14;

    /** Room reserved under the photo for the name, category, price and the button. */
    private static final int TEXT_BLOCK = 112;

    /** Below this the photo stops being a photo; the text block gives way instead. */
    private static final int MIN_IMAGE_HEIGHT = 84;

    private final transient Timer animator;
    private final Consumer<Product> onAddToOrder;

    private transient Product product;
    private transient BufferedImage scaledImage;
    private transient String scaledImageKey;

    /** 0 at the start of the animation, 1 when settled. */
    private double progress = 1;
    private long startedAt;

    public ItemPreview(Consumer<Product> onAddToOrder) {
        this.onAddToOrder = onAddToOrder;
        setOpaque(false);
        setDoubleBuffered(true);
        // A fixed preferred size keeps the surrounding BorderLayout stable while the animation runs;
        // asking for a new size per frame is the other half of a choppy animation.
        setPreferredSize(new Dimension(300, 268));
        setMinimumSize(new Dimension(240, 220));

        // Built through a local so the listener can stop its own timer; referring to the field from
        // inside the listener does not compile, because the field is not assigned yet.
        Timer timer = new Timer(FRAME_MS, null);
        timer.addActionListener(event -> {
            long elapsed = System.currentTimeMillis() - startedAt;
            progress = Math.min(1.0, elapsed / (double) DURATION_MS);
            repaint();
            if (progress >= 1.0) {
                timer.stop();
            }
        });
        timer.setCoalesce(true);
        this.animator = timer;

        setCursor(java.awt.Cursor.getDefaultCursor());
        addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent event) {
                if (isAddButtonAt(event.getX(), event.getY())) {
                    addShownToOrder();
                }
            }

            @Override
            public void mouseMoved(java.awt.event.MouseEvent event) {
                setCursor(java.awt.Cursor.getPredefinedCursor(
                        isAddButtonAt(event.getX(), event.getY())
                                ? java.awt.Cursor.HAND_CURSOR
                                : java.awt.Cursor.DEFAULT_CURSOR));
            }
        });
    }

    /** Shows an item, starting the animation. Safe to call while a previous one is running. */
    public void showProduct(Product selected) {
        this.product = selected;
        if (selected == null) {
            scaledImage = null;
            scaledImageKey = null;
        }
        // Restart from zero on every selection: the fade is the acknowledgement that the tap landed.
        progress = 0;
        startedAt = System.currentTimeMillis();
        if (!animator.isRunning()) {
            animator.start();
        }
        repaint();
    }

    /** The item currently on show, or null. */
    public Product shownProduct() {
        return product;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            paintCard(g);

            if (product == null) {
                paintPlaceholder(g);
                return;
            }

            double eased = easeOutCubic(progress);
            // The content settles upward by a few pixels as it fades, which reads as "this arrived"
            // without the whole card moving.
            int rise = (int) Math.round((1 - eased) * 8);

            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) eased));
            g.translate(0, -rise);
            paintImage(g);
            paintText(g);
            g.translate(0, rise);
        } finally {
            g.dispose();
        }
    }

    private void paintCard(Graphics2D g) {
        int width = getWidth();
        int height = getHeight();
        g.setColor(Theme.CARD);
        g.fillRoundRect(0, 0, width - 1, height - 1, 16, 16);
        g.setColor(Theme.BORDER);
        g.drawRoundRect(0, 0, width - 1, height - 1, 16, 16);
    }

    private void paintPlaceholder(Graphics2D g) {
        g.setColor(Theme.MUTED);
        g.setFont(Theme.body(12));
        String hint = "Tap an item to see it here";
        FontMetrics metrics = g.getFontMetrics();
        g.drawString(hint,
                (getWidth() - metrics.stringWidth(hint)) / 2,
                getHeight() / 2);
    }

    /**
     * Height the photo may occupy: whatever is left after the text block, never less than a usable
     * strip. Derived rather than fixed, so the same panel fits a short column and a tall one without
     * the picture spilling past the card.
     */
    private int imageHeight() {
        return Math.max(MIN_IMAGE_HEIGHT, getHeight() - TEXT_BLOCK - PADDING);
    }

    private void paintImage(Graphics2D g) {
        int width = getWidth();
        int x = PADDING;
        int y = PADDING;
        int imageWidth = Math.max(1, width - PADDING * 2);
        int imageHeight = imageHeight();

        BufferedImage image = imageFor(product, imageWidth, imageHeight);
        if (image != null) {
            // A rounded clip, so a photo does not square off the card's corners.
            java.awt.Shape clip = new java.awt.geom.RoundRectangle2D.Float(
                    x, y, imageWidth, imageHeight, 12, 12);
            java.awt.Shape previous = g.getClip();
            g.clip(clip);
            g.drawImage(image, x, y, imageWidth, imageHeight, null);
            g.setClip(previous);
        } else {
            g.setColor(Theme.SURFACE);
            g.fillRoundRect(x, y, imageWidth, imageHeight, 12, 12);
            g.setColor(Theme.MUTED);
            g.setFont(Theme.body(11));
            String none = "No photo";
            FontMetrics metrics = g.getFontMetrics();
            g.drawString(none, x + (imageWidth - metrics.stringWidth(none)) / 2,
                    y + imageHeight / 2);
        }
    }

    private void paintText(Graphics2D g) {
        int width = getWidth();
        int x = PADDING;
        int textWidth = Math.max(1, width - PADDING * 2);
        int y = PADDING + imageHeight() + 20;

        g.setColor(Theme.INK);
        g.setFont(Theme.strong(15));
        String name = product.getProductName() == null ? "" : product.getProductName();
        g.drawString(clip(g, name, textWidth), x, y);

        y += 18;
        String category = product.getProductCategory();
        g.setColor(Theme.MUTED);
        g.setFont(Theme.body(11));
        String subtitle = (category == null || category.isBlank()) ? "Uncategorised" : category;
        if (product.isPrepared()) {
            subtitle = subtitle + " · made to order";
        }
        g.drawString(clip(g, subtitle, textWidth), x, y);

        y += 26;
        g.setColor(Theme.BRAND);
        g.setFont(Theme.strong(19));
        g.drawString(money(product.getProductPrice()), x, y);

        int buttonBottom = getHeight() - PADDING;
        paintAddButton(g, x, buttonBottom, textWidth);
    }

    private void paintAddButton(Graphics2D g, int x, int bottom, int width) {
        int height = 30;
        int top = bottom - height;
        boolean enabled = product != null && product.getProductPrice() >= 0;

        g.setColor(enabled ? Theme.BRAND : Theme.BORDER);
        g.fillRoundRect(x, top, width, height, 10, 10);
        g.setColor(Color.WHITE);
        g.setFont(Theme.strong(12));
        FontMetrics metrics = g.getFontMetrics();
        String label = "Add to order";
        g.drawString(label, x + (width - metrics.stringWidth(label)) / 2,
                top + (height + metrics.getAscent() - metrics.getDescent()) / 2);

        if (enabled && addButtonHit == null) {
            // Registered once; repainted rather than re-added so the animation never rebuilds it.
            addButtonHit = new java.awt.Rectangle(x, top, width, height);
        } else if (enabled) {
            addButtonHit.setBounds(x, top, width, height);
        }
    }

    private transient java.awt.Rectangle addButtonHit;

    // ------------------------------------------------------------------ helpers

    private static double easeOutCubic(double t) {
        double clamped = Math.max(0, Math.min(1, t));
        double inverse = 1 - clamped;
        return 1 - inverse * inverse * inverse;
    }

    /** Truncates with an ellipsis so a long name cannot spill past the card. */
    private static String clip(Graphics2D g, String text, int maxWidth) {
        FontMetrics metrics = g.getFontMetrics();
        if (metrics.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        int ellipsisWidth = metrics.stringWidth(ellipsis);
        int end = text.length();
        while (end > 0 && metrics.stringWidth(text.substring(0, end)) + ellipsisWidth > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    private static String money(double amount) {
        return String.format("R%.2f", amount);
    }

    /**
     * The photo scaled to the card, cached per product and per size.
     *
     * <p>Scaling on every frame is the other common cause of a choppy animation: a 1,000px photo
     * resampled sixty times a second cannot keep up. Caching the scaled copy makes each frame a blit.
     */
    private BufferedImage imageFor(Product candidate, int width, int height) {
        Icon icon = candidate.getImage();
        if (icon == null) {
            return null;
        }
        String key = candidate.getProductId() + ":" + width + "x" + height + ":"
                + System.identityHashCode(icon);
        if (scaledImage != null && key.equals(scaledImageKey)) {
            return scaledImage;
        }

        int iconWidth = Math.max(1, icon.getIconWidth());
        int iconHeight = Math.max(1, icon.getIconHeight());
        double scale = Math.max(width / (double) iconWidth, height / (double) iconHeight);
        int drawWidth = Math.max(1, (int) Math.round(iconWidth * scale));
        int drawHeight = Math.max(1, (int) Math.round(iconHeight * scale));

        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            // Centre-crop: cover the area rather than letterbox it, so the photo fills the card.
            g.drawImage(toImage(icon), (width - drawWidth) / 2, (height - drawHeight) / 2,
                    drawWidth, drawHeight, null);
        } finally {
            g.dispose();
        }
        scaledImage = canvas;
        scaledImageKey = key;
        return canvas;
    }

    private static Image toImage(Icon icon) {
        if (icon instanceof javax.swing.ImageIcon imageIcon && imageIcon.getImage() != null) {
            return imageIcon.getImage();
        }
        BufferedImage fallback = new BufferedImage(
                Math.max(1, icon.getIconWidth()), Math.max(1, icon.getIconHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = fallback.createGraphics();
        try {
            icon.paintIcon(null, g, 0, 0);
        } finally {
            g.dispose();
        }
        return fallback;
    }

    /** Whether a click landed on the "Add to order" button, so the panel can behave like a control. */
    public boolean isAddButtonAt(int x, int y) {
        return addButtonHit != null && addButtonHit.contains(x, y);
    }

    /** Adds the shown item to the order, if there is one. */
    public void addShownToOrder() {
        if (product != null && onAddToOrder != null) {
            onAddToOrder.accept(product);
        }
    }

    @Override
    public void removeNotify() {
        // A timer that outlives its panel keeps the whole frame reachable.
        animator.stop();
        super.removeNotify();
    }
}

package SwingComponents;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPanel;

/**
 * The surface behind the POS, and the one thing it paints itself: the item on its way to the cart.
 *
 * <p>Only ever one image. A second "previous image" used to be drawn as well, at the cart's position,
 * and neither was ever cleared - so after the first tap a large copy of that product's photo stayed
 * painted on top of the whole screen, with another one behind it after the next tap. That is what
 * looked like a photo lying over the order list.
 *
 * <p>The flying image is transient by design: {@link MainSystem.POS} clears it when the animation
 * ends, and there is no state here that can outlive that.
 */
public class MainPanel extends JPanel {

    private Icon image;
    private Point imageLocation;
    private Dimension imageSize;
    private Point targetLocation = new Point(5, 10);
    private Dimension targetSize = new Dimension(80, 80);
    private transient BufferedImage scaled;
    private transient Icon scaledFrom;
    private transient int scaledWidth = -1;
    private transient int scaledHeight = -1;

    public MainPanel() {
        setOpaque(false);
    }

    public Icon getImage() {
        return image;
    }

    /** Sets the image being carried to the cart. {@code null} stops painting it entirely. */
    public void setImage(Icon image) {
        this.image = image;
        invalidateScaled();
        repaint();
    }

    public Point getImageLocation() {
        return imageLocation;
    }

    public void setImageLocation(Point imageLocation) {
        this.imageLocation = imageLocation;
        repaint();
    }

    public Dimension getImageSize() {
        return imageSize;
    }

    public void setImageSize(Dimension imageSize) {
        this.imageSize = imageSize;
        invalidateScaled();
        repaint();
    }

    /** Where the carried image lands. Set by the caller before the animation starts. */
    public Point getTargetLocation() {
        return targetLocation;
    }

    public void setTargetLocation(Point targetLocation) {
        this.targetLocation = targetLocation;
    }

    /** How big the carried image is when it lands. */
    public Dimension getTargetSize() {
        return targetSize;
    }

    public void setTargetSize(Dimension targetSize) {
        this.targetSize = targetSize;
        invalidateScaled();
    }

    private void invalidateScaled() {
        scaled = null;
        scaledFrom = null;
    }

    @Override
    public void paint(Graphics graphics) {
        super.paint(graphics);
        if (image == null || imageLocation == null || imageSize == null) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // Never outside this panel, whatever size the animation is passing through.
            Shape previous = g.getClip();
            g.clip(new Rectangle(0, 0, getWidth(), getHeight()));

            int width = Math.max(1, imageSize.width);
            int height = Math.max(1, imageSize.height);
            Image picture = scaledFor(width, height);
            if (picture != null) {
                g.drawImage(picture, imageLocation.x, imageLocation.y, null);
            }
            g.setClip(previous);
        } finally {
            g.dispose();
        }
    }

    /**
     * The carried image resampled to the size the animation is currently at, cached per size.
     *
     * <p>Cover, so the item keeps its shape while it travels instead of being stretched to whatever
     * the tween is between: the start and end sizes have different aspect ratios, and resampling a
     * full-size photo on every frame of a 500ms animation is what makes it stutter.
     */
    private Image scaledFor(int width, int height) {
        if (scaled != null && scaledFrom == image && scaledWidth == width && scaledHeight == height) {
            return scaled;
        }
        int iconWidth = Math.max(1, image.getIconWidth());
        int iconHeight = Math.max(1, image.getIconHeight());
        double scale = Math.max(width / (double) iconWidth, height / (double) iconHeight);
        int drawWidth = Math.max(1, (int) Math.round(iconWidth * scale));
        int drawHeight = Math.max(1, (int) Math.round(iconHeight * scale));

        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(toImage(image), (width - drawWidth) / 2, (height - drawHeight) / 2,
                    drawWidth, drawHeight, null);
        } finally {
            g.dispose();
        }

        scaled = canvas;
        scaledFrom = image;
        scaledWidth = width;
        scaledHeight = height;
        return canvas;
    }

    private static Image toImage(Icon icon) {
        if (icon instanceof ImageIcon imageIcon && imageIcon.getImage() != null) {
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
}

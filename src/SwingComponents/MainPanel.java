package SwingComponents;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import ui.Theme;

/**
 * The item preview that flies from the tapped tile to the left column and stays there.
 *
 * <p>It is a card, not a bare photo. The photo, the name and the price are drawn together on a
 * rounded surface with the same radius and hairline as every other card on the screen, so the thing
 * that lands reads as a preview of the item rather than a picture pasted over the order list.
 *
 * <p>Layout follows the usual rule for a card with a picture: a fixed padding, the photo taking the
 * space that is left after the caption, and the whole thing clipped to one rounded shape. The photo
 * is scaled to cover its area - never stretched - and centred, so a tall photo and a wide photo both
 * fill the same frame without distortion.
 *
 * <p>One image only. A second "previous item" copy used to be drawn here as well and neither was
 * removed, which left a stale photo behind every new one.
 */
public class MainPanel extends JPanel {

    private static final int PADDING = 10;
    private static final int ARC = 16;
    private static final int PHOTO_ARC = 10;
    /** Room under the photo for the name and the price. Below this the card is too small to caption. */
    private static final int CAPTION_HEIGHT = 46;
    private static final int MIN_CAPTION_HEIGHT = 150;

    /**
     * Whether the card draws its own surface. In flight it does, because it passes over the grey
     * background; once it is resting inside the column it must not, because the column is already a
     * card and a second outline inside it reads as a seam through the middle of the panel.
     */
    private boolean framed = true;

    private Icon image;
    private String title;
    private String price;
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

    /** Sets the item being carried. {@code null} stops the card being drawn at all. */
    public void setImage(Icon image) {
        this.image = image;
        invalidateScaled();
        repaint();
    }

    /** Draws the card's own surface and outline. Off once the card rests inside another card. */
    public void setFramed(boolean framed) {
        this.framed = framed;
        repaint();
    }

    public boolean isFramed() {
        return framed;
    }

    /** The caption under the photo, so the landed card says which item it is and what it costs. */
    public void setCaption(String title, String price) {
        this.title = title;
        this.price = price;
        repaint();
    }

    /**
     * The size the landed card should be for {@code photo}, fitted into {@code maxWidth} x
     * {@code maxHeight}.
     *
     * <p>The card takes the photo's own shape rather than a fixed one. A meal photo is usually
     * portrait, so a landscape card had to crop most of its height away to fill the frame - the top
     * of the bun and the bread underneath were both sliced off, which is what "the image is not
     * fitted" looks like. Sizing the frame to the photo means the cover-fit below is an exact fit:
     * the whole item is shown, nothing is cropped, and no letterbox bands appear.
     *
     * <p>Fitted, not stretched, so a wide photo gives a wide card and a tall photo gives a tall one,
     * and both fit the space they are given.
     */
    public Dimension landedSizeFor(Icon photo, int maxWidth, int maxHeight) {
        int frameWidth = Math.max(1, maxWidth - PADDING * 2);
        int frameHeight = Math.max(1, maxHeight - PADDING * 2 - CAPTION_HEIGHT);
        if (photo == null || photo.getIconWidth() <= 0 || photo.getIconHeight() <= 0) {
            return new Dimension(maxWidth, Math.max(MIN_CAPTION_HEIGHT, maxHeight));
        }

        double aspect = photo.getIconWidth() / (double) photo.getIconHeight();
        int photoWidth = frameWidth;
        int photoHeight = (int) Math.round(photoWidth / aspect);
        if (photoHeight > frameHeight) {
            photoHeight = frameHeight;
            photoWidth = (int) Math.round(photoHeight * aspect);
        }

        int width = photoWidth + PADDING * 2;
        // A panorama is wider than any caption needs, so the height floor keeps the caption from
        // being squeezed out of the card. Past about 3:1 the floor wins and the photo is cropped a
        // little instead, which is the right trade: no meal photo is that shape.
        int height = Math.min(maxHeight,
                Math.max(MIN_CAPTION_HEIGHT, photoHeight + PADDING * 2 + CAPTION_HEIGHT));
        return new Dimension(Math.min(width, maxWidth), height);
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

    public Point getTargetLocation() {
        return targetLocation;
    }

    public void setTargetLocation(Point targetLocation) {
        this.targetLocation = targetLocation;
    }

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
        int width = Math.max(1, imageSize.width);
        int height = Math.max(1, imageSize.height);

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            g.translate(imageLocation.x, imageLocation.y);
            // Nothing may be drawn outside this panel, whatever size the flight is passing through.
            Shape previous = g.getClip();
            g.clip(new java.awt.Rectangle(0, 0, getWidth(), getHeight()));

            if (framed) {
                // Half a pixel in, so a 1px stroke sits inside the card's own bounds rather than
                // straddling them - the standard way to keep a hairline border crisp.
                Shape card =
                        new RoundRectangle2D.Float(0.5f, 0.5f, width - 1f, height - 1f, ARC, ARC);
                g.setColor(Theme.CARD);
                g.fill(card);
                g.setColor(Theme.BORDER);
                g.setStroke(new BasicStroke(1f));
                g.draw(card);
            }

            boolean caption = height >= MIN_CAPTION_HEIGHT && title != null;
            int photoWidth = Math.max(1, width - PADDING * 2);
            int photoHeight = Math.max(1,
                    height - PADDING * 2 - (caption ? CAPTION_HEIGHT : 0));
            paintPhoto(g, PADDING, PADDING, photoWidth, photoHeight);
            if (caption) {
                paintCaption(g, PADDING, PADDING + photoHeight, photoWidth);
            }

            g.setClip(previous);
        } finally {
            g.dispose();
        }
    }

    /** The photo, cover-fitted into its frame and clipped to a rounded rectangle. */
    private void paintPhoto(Graphics2D g, int x, int y, int width, int height) {
        Image picture = scaledFor(width, height);
        if (picture == null) {
            return;
        }
        Shape previous = g.getClip();
        g.clip(new RoundRectangle2D.Float(x, y, width, height, PHOTO_ARC, PHOTO_ARC));
        g.drawImage(picture, x, y, null);
        g.setClip(previous);
    }

    private void paintCaption(Graphics2D g, int x, int y, int width) {
        int lineHeight = 18;
        g.setColor(Theme.INK);
        g.setFont(Theme.strong(13));
        g.drawString(clipToWidth(g, title, width), x, y + 16);

        if (price != null && !price.isBlank()) {
            g.setColor(Theme.BRAND);
            g.setFont(Theme.strong(14));
            g.drawString(price, x, y + 16 + lineHeight);
        }
    }

    private static String clipToWidth(Graphics2D g, String text, int maxWidth) {
        FontMetrics metrics = g.getFontMetrics();
        if (metrics.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        int end = text.length();
        while (end > 0
                && metrics.stringWidth(text.substring(0, end)) + metrics.stringWidth(ellipsis) > maxWidth) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }

    /**
     * The photo resampled to exactly fill {@code width} x {@code height}, cached per size.
     *
     * <p>Cover, so the item is never stretched to the frame - the flight changes size continuously
     * and a stretched photo during it is obvious. Cached because resampling a full-size photo on
     * every frame of a 500ms animation is what makes the motion stutter.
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

        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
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

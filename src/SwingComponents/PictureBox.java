package SwingComponents;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLayeredPane;

/**
 * The photo area of a product tile.
 *
 * <p>Fills its bounds with the image, cropping the overflow ("cover"), and clips to a rounded
 * rectangle so the photo cannot spill past the tile. The previous version scaled to cover but never
 * clipped: with a photo whose aspect ratio did not match the tile, the excess was drawn outside the
 * component's own area and overlapped whatever sat beside it - which is why the grid looked like a
 * pile of sandwiches rather than a row of tiles.
 *
 * <p>Scaling is done once into a cached image whenever the size or the icon changes, rather than on
 * every paint. Resampling a full-size photo on each repaint is what makes scrolling a grid of tiles
 * feel rough.
 */
public class PictureBox extends JLayeredPane {

    /** Corner radius of the photo, matched to the tile's own card radius. */
    private static final int ARC = 12;

    private transient Icon image;
    private transient Image scaled;
    private transient int scaledWidth = -1;
    private transient int scaledHeight = -1;
    private transient Icon scaledFrom;

    public Icon getImage() {
        return image;
    }

    public void setImage(Icon image) {
        this.image = image;
        // Invalidate the scaled copy; the size may be unchanged but the picture is different.
        scaled = null;
        scaledFrom = null;
        // Repaint here rather than trusting the caller: images arrive asynchronously, and a tile
        // that never repaints keeps showing the placeholder it was built with.
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (image == null) {
            return;
        }

        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

            Shape clip = new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), ARC, ARC);
            g.clip(clip);

            Image picture = scaledFor(getWidth(), getHeight());
            if (picture != null) {
                g.drawImage(picture, 0, 0, null);
            }
        } finally {
            g.dispose();
        }
    }

    /**
     * The image resampled to exactly fill {@code width} x {@code height}, cached until either changes.
     *
     * <p>Cover, not fit: a letterboxed photo inside a tile leaves bands of dead space and makes every
     * tile a slightly different shape. Cropping the long edge keeps the grid even.
     */
    private Image scaledFor(int width, int height) {
        if (width <= 0 || height <= 0) {
            return null;
        }
        if (scaled != null && scaledWidth == width && scaledHeight == height && scaledFrom == image) {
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
            // A white base, so a photo with transparency cannot show the panel colour through it.
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.setComposite(AlphaComposite.SrcOver);
            g.drawImage(toImage(image), (width - drawWidth) / 2, (height - drawHeight) / 2,
                    drawWidth, drawHeight, null);
        } finally {
            g.dispose();
        }

        scaled = canvas;
        scaledWidth = width;
        scaledHeight = height;
        scaledFrom = image;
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

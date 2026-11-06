package SwingComponents;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The landed preview card must show the whole item.
 *
 * <p>The card used to be a fixed 274x260 whatever the photo was, so a portrait meal photo - which is
 * what a kitchen uploads - had most of its height cropped away to fill the frame. The top of the bun
 * and the bread underneath both disappeared, which is what "the image is not fitted" looks like. The
 * card now takes the photo's own shape, so the cover-fit inside it is an exact fit.
 *
 * <p>The corner test is the honest one: four coloured blocks are painted into the photo's corners,
 * and each must survive into the matching corner of the card's photo frame. Any cropping at all
 * loses at least one of them.
 */
class LandedCardGeometryTest {

    private static final int PADDING = 10;
    private static final int CAPTION = 46;

    @Test
    void aPortraitPhotoGetsACardTallEnoughToShowItAll() throws Exception {
        Dimension card = landed(new BufferedImage(900, 1200, BufferedImage.TYPE_INT_RGB), 274, 460);

        assertEquals(274, card.width, "a portrait photo fills the column's width");
        double frameAspect = (card.width - PADDING * 2)
                / (double) (card.height - PADDING * 2 - CAPTION);
        assertEquals(900 / 1200.0, frameAspect, 0.02,
                "the photo frame must have the photo's aspect ratio, or the cover-fit crops it");
    }

    @Test
    void aLandscapePhotoGetsAWiderThanTallCard() throws Exception {
        Dimension card = landed(new BufferedImage(1200, 900, BufferedImage.TYPE_INT_RGB), 274, 460);

        assertTrue(card.width > card.height, "a landscape photo gives a landscape card");
        double frameAspect = (card.width - PADDING * 2)
                / (double) (card.height - PADDING * 2 - CAPTION);
        assertEquals(1200 / 900.0, frameAspect, 0.02);
    }

    @Test
    void theCardNeverOverflowsTheSpaceItIsGiven() throws Exception {
        for (int[] photo : new int[][] {{900, 1200}, {1200, 900}, {800, 800}, {2000, 400}}) {
            Dimension card = landed(
                    new BufferedImage(photo[0], photo[1], BufferedImage.TYPE_INT_RGB), 274, 460);
            assertTrue(card.width <= 274, photo[0] + "x" + photo[1] + " width " + card.width);
            assertTrue(card.height <= 460, photo[0] + "x" + photo[1] + " height " + card.height);
        }
    }

    @Test
    void aVeryTallPhotoIsLimitedByTheHeightItIsGiven() throws Exception {
        Dimension card = landed(new BufferedImage(400, 2000, BufferedImage.TYPE_INT_RGB), 274, 460);

        assertTrue(card.height <= 460);
        assertTrue(card.width < 274, "a tall photo must give a narrower card, not a cropped one");
    }

    @Test
    void theCaptionAlwaysFitsInsideTheCard() throws Exception {
        // 2000x400 is a panorama: wider than any caption needs, so the height floor is what stops
        // the caption band being squeezed out of the card.
        Dimension card = landed(new BufferedImage(2000, 400, BufferedImage.TYPE_INT_RGB), 274, 460);

        assertTrue(card.height >= 150, "the caption band needs room: " + card.height);
    }

    @Test
    void aShortColumnStillGetsACardThatFits() throws Exception {
        // A tiny window must not produce a card taller than the space, or the preview would push the
        // order list off the bottom of the column.
        for (int maxHeight : new int[] {120, 150, 200}) {
            Dimension card = landed(new BufferedImage(900, 1200, BufferedImage.TYPE_INT_RGB),
                    274, maxHeight);
            assertTrue(card.height <= maxHeight, "height " + card.height + " > " + maxHeight);
        }
    }

    @Test
    void noCornerOfThePhotoIsCroppedAway() throws Exception {
        BufferedImage photo = corneredPhoto(900, 1200);
        Dimension card = landed(photo, 274, 460);
        BufferedImage rendered = render(photo, card);

        int frameX = PADDING;
        int frameY = PADDING;
        int frameW = card.width - PADDING * 2;
        int frameH = card.height - PADDING * 2 - CAPTION;
        int probe = 12;

        assertColourAt(rendered, frameX + probe, frameY + probe, Color.RED, "top-left");
        assertColourAt(rendered, frameX + frameW - probe, frameY + probe, Color.GREEN, "top-right");
        assertColourAt(rendered, frameX + probe, frameY + frameH - probe, Color.BLUE, "bottom-left");
        assertColourAt(rendered, frameX + frameW - probe, frameY + frameH - probe,
                Color.YELLOW, "bottom-right");
    }

    /** A photo whose four corners are unmistakable, so a crop shows up as a missing corner. */
    private static BufferedImage corneredPhoto(int width, int height) {
        BufferedImage photo = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = photo.createGraphics();
        try {
            g.setColor(new Color(0x80, 0x80, 0x80));
            g.fillRect(0, 0, width, height);
            int blockW = width / 5;
            int blockH = height / 5;
            g.setColor(Color.RED);
            g.fillRect(0, 0, blockW, blockH);
            g.setColor(Color.GREEN);
            g.fillRect(width - blockW, 0, blockW, blockH);
            g.setColor(Color.BLUE);
            g.fillRect(0, height - blockH, blockW, blockH);
            g.setColor(Color.YELLOW);
            g.fillRect(width - blockW, height - blockH, blockW, blockH);
        } finally {
            g.dispose();
        }
        return photo;
    }

    private static void assertColourAt(
            BufferedImage rendered, int x, int y, Color expected, String where) {
        Color actual = new Color(rendered.getRGB(x, y));
        double distance = Math.sqrt(
                Math.pow(actual.getRed() - expected.getRed(), 2)
                        + Math.pow(actual.getGreen() - expected.getGreen(), 2)
                        + Math.pow(actual.getBlue() - expected.getBlue(), 2));
        assertTrue(distance < 60,
                where + " of the photo was cropped away: expected " + expected + " but found "
                        + actual + " at " + x + "," + y);
    }

    private static Dimension landed(BufferedImage photo, int maxWidth, int maxHeight)
            throws Exception {
        Dimension[] result = new Dimension[1];
        onEdt(() -> result[0] = new MainPanel()
                .landedSizeFor(new ImageIcon(photo), maxWidth, maxHeight));
        return result[0];
    }

    private static BufferedImage render(BufferedImage photo, Dimension card) throws Exception {
        BufferedImage[] result = new BufferedImage[1];
        onEdt(() -> {
            Icon icon = new ImageIcon(photo);
            MainPanel panel = new MainPanel();
            panel.setSize(card);
            panel.setImageLocation(new Point(0, 0));
            panel.setImageSize(card);
            panel.setImage(icon);
            panel.setCaption("Classic KOTA", "R40.00");

            BufferedImage out =
                    new BufferedImage(card.width, card.height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            try {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, card.width, card.height);
                panel.paint(g);
            } finally {
                g.dispose();
            }
            result[0] = out;
        });
        return result[0];
    }

    private static void onEdt(Runnable work) throws Exception {
        try {
            SwingUtilities.invokeAndWait(work);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception exception) {
                throw exception;
            }
            throw e;
        }
    }
}

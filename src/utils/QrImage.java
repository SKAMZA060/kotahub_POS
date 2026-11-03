package utils;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/**
 * Turns a payload into a scannable code for paper.
 *
 * <p>Rendered here rather than by the printer's own QR command because the receipt is drawn with
 * AWT and sent as a page image; asking the printer to insert a symbol mid-page is not possible
 * through that path. Level M is the same correction the reference uses - enough to survive a
 * smudge without inflating the symbol past the width of 80mm paper.
 */
public final class QrImage {

    /** Four modules of white margin, so the quiet zone never depends on the paper edge. */
    private static final int QUIET_ZONE = 4;

    private QrImage() {
    }

    /**
     * @param payload the text to encode, e.g. a payment link or an order code
     * @param pixels the width and height of the square to produce, in dots
     * @return a black-on-white image, never null
     * @throws IllegalArgumentException when the payload is empty or too large for one symbol
     */
    public static BufferedImage render(String payload, int pixels) {
        if (payload == null || payload.isBlank()) {
            throw new IllegalArgumentException("Nothing to encode");
        }
        int size = Math.max(pixels, 32);

        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, QUIET_ZONE);

        BitMatrix matrix;
        try {
            matrix = new QRCodeWriter().encode(payload.trim(), BarcodeFormat.QR_CODE, size, size, hints);
        } catch (WriterException e) {
            throw new IllegalArgumentException("Could not build a code for this payload", e);
        }

        BufferedImage image = new BufferedImage(matrix.getWidth(), matrix.getHeight(),
                BufferedImage.TYPE_INT_RGB);
        int black = 0x000000;
        int white = 0xFFFFFF;
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                image.setRGB(x, y, matrix.get(x, y) ? black : white);
            }
        }
        return image;
    }
}

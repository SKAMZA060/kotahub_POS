package api;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * How the receipt is laid out on paper.
 *
 * <p>The width used to be a hardcoded 80 mm, which is wrong for the 58 mm printers sold cheaply for
 * small shops: the layout is drawn at a fixed width in points, so the wrong setting either clips the
 * right-hand side or squeezes the text until a cashier cannot read it. Neither shows up on screen.
 *
 * <p>Read in the same order as the Hub URL - system property, environment, config file, default - so a
 * shop sets it once, the same way it sets everything else.
 */
public final class PrintSettings {

    public static final int STANDARD_WIDTH_MM = 80;
    public static final int NARROW_WIDTH_MM = 58;

    /** Below this there is no printable area left once margins are taken. */
    private static final int MIN_WIDTH_MM = 40;

    private static final String PROPERTY = "kotahub.print.widthMm";
    private static final String ENVIRONMENT = "KOTAHUB_PRINT_WIDTH_MM";

    /** Points per millimetre. PDF and Java2D measure in points; paper is sold in millimetres. */
    public static final double POINTS_PER_MM = 72d / 25.4d;

    private PrintSettings() {
    }

    /** The configured roll width in millimetres, always a usable value. */
    public static int paperWidthMm() {
        String configured = System.getProperty(PROPERTY);
        if (isBlank(configured)) {
            configured = System.getenv(ENVIRONMENT);
        }
        if (isBlank(configured)) {
            configured = fromConfigFile();
        }
        return parseWidth(configured);
    }

    /** Width in points, ready for {@code java.awt.print.Paper}. */
    public static double paperWidthPoints() {
        return paperWidthMm() * POINTS_PER_MM;
    }

    /**
     * Parses a configured width, falling back rather than failing.
     *
     * <p>A bad value must not stop the till printing: a receipt that comes out slightly wrong is a
     * thousand times better than a shop that cannot sell anything. Anything not a number in a
     * plausible range becomes the 80 mm default.
     */
    static int parseWidth(String configured) {
        if (isBlank(configured)) {
            return STANDARD_WIDTH_MM;
        }
        try {
            int value = (int) Math.round(Double.parseDouble(configured.trim()));
            if (value < MIN_WIDTH_MM || value > 300) {
                return STANDARD_WIDTH_MM;
            }
            return value;
        } catch (NumberFormatException notANumber) {
            return STANDARD_WIDTH_MM;
        }
    }

    private static String fromConfigFile() {
        Path file = HubConfig.configFile();
        if (!Files.isReadable(file)) {
            return null;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        } catch (IOException e) {
            return null;
        }
        String value = properties.getProperty(PROPERTY);
        return isBlank(value) ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

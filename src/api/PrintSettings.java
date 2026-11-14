package api;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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

    /** The printer to send receipts to, by the name the operating system shows. */
    private static final String PRINTER_PROPERTY = "kotahub.print.printerName";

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

    /**
     * The printer name the shop chose, or null to use the operating system's default.
     *
     * <p>Only the config file is consulted, deliberately: a system property or environment variable
     * is how a developer points a test run somewhere, and it must not look like a saved choice on the
     * Settings screen.
     */
    public static String printerName() {
        String stored = readConfig().getProperty(PRINTER_PROPERTY);
        return isBlank(stored) ? null : stored.trim();
    }

    /**
     * Saves the printer and roll width the shop chose.
     *
     * <p>Writes only these two keys and copies everything else through untouched. The same file holds
     * the Hub URL, and a settings screen that rewrote the file wholesale would silently point the
     * terminal at a different Hub - which then looks like a licensing fault rather than a settings bug.
     *
     * @param printerName the printer to use, or null/blank for the system default
     * @param widthMm the roll width; anything unusable is stored as the 80 mm default
     * @throws IOException when the file cannot be written, so the screen can say so rather than
     *     claiming a save that did not happen
     */
    public static void save(String printerName, int widthMm) throws IOException {
        Path file = HubConfig.configFile();
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Properties properties = readConfig();
        properties.setProperty(PROPERTY, Integer.toString(parseWidth(Integer.toString(widthMm))));
        if (isBlank(printerName)) {
            properties.remove(PRINTER_PROPERTY);
        } else {
            properties.setProperty(PRINTER_PROPERTY, printerName.trim());
        }

        try (OutputStream out = Files.newOutputStream(file)) {
            properties.store(out, "Kotahub terminal settings");
        }
    }

    /** The config file as a mutable copy, empty when it is missing or unreadable. */
    private static Properties readConfig() {
        Properties properties = new Properties();
        Path file = HubConfig.configFile();
        if (!Files.isReadable(file)) {
            return properties;
        }
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        } catch (IOException e) {
            // An unreadable file is treated as settings that were never set. save() then writes a
            // fresh one rather than refusing, so a corrupted file is recoverable from the screen.
        }
        return properties;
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

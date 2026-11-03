package api;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Keeps the order that was on the counter when the till stopped.
 *
 * <p>A licence can lapse mid-shift, a laptop can be closed, and a crash can happen between two
 * sales. The sales themselves are already safe - Hub holds the completed ones and the outbox holds
 * the unsent ones - but a half-rung-up order only existed in memory, so the cashier had to ask the
 * customer to repeat it. This file survives that, and is deleted the moment the order is paid for.
 */
public final class CartDraftStore {

    /** One line of the order as it was left: enough to rebuild it without a catalogue round-trip. */
    public record Line(long productId, String productName, double unitPrice, int quantity, String barcode) {
    }

    /** The draft: the customer's name (if it had been entered) and the lines. */
    public record Draft(String customerName, List<Line> lines) {
        public boolean isEmpty() {
            return lines == null || lines.isEmpty();
        }
    }

    private CartDraftStore() {
    }

    /** Where the draft is kept. Override with {@code -Dkotahub.cart.file=/path}. */
    public static Path file() {
        String override = System.getProperty("kotahub.cart.file");
        if (override != null && !override.isBlank()) {
            return Path.of(override.trim());
        }
        return Path.of(System.getProperty("user.home", "."), ".kotahub", "cart.properties");
    }

    public static Draft load() {
        Path path = file();
        if (!Files.isReadable(path)) {
            return new Draft("", List.of());
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            properties.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return new Draft("", List.of());
        }
        int count = parseInt(properties.getProperty("count"), 0);
        List<Line> lines = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            String prefix = "line." + index + ".";
            String name = properties.getProperty(prefix + "name");
            long productId = parseLong(properties.getProperty(prefix + "productId"), -1);
            if (name == null || productId < 0) {
                continue;
            }
            lines.add(new Line(productId, name,
                    parseDouble(properties.getProperty(prefix + "price"), 0),
                    parseInt(properties.getProperty(prefix + "quantity"), 0),
                    properties.getProperty(prefix + "barcode")));
        }
        return new Draft(properties.getProperty("customer", ""), lines);
    }

    public static void save(String customerName, List<Line> lines) {
        if (lines == null || lines.isEmpty()) {
            clear();
            return;
        }
        Properties properties = new Properties();
        properties.setProperty("customer", customerName == null ? "" : customerName);
        properties.setProperty("count", String.valueOf(lines.size()));
        for (int index = 0; index < lines.size(); index++) {
            Line line = lines.get(index);
            String prefix = "line." + index + ".";
            properties.setProperty(prefix + "productId", String.valueOf(line.productId()));
            properties.setProperty(prefix + "name", line.productName() == null ? "" : line.productName());
            properties.setProperty(prefix + "price", String.valueOf(line.unitPrice()));
            properties.setProperty(prefix + "quantity", String.valueOf(line.quantity()));
            if (line.barcode() != null) {
                properties.setProperty(prefix + "barcode", line.barcode());
            }
        }
        write(properties);
    }

    /** Called once the sale is accepted: the draft must not come back as a duplicate order. */
    public static void clear() {
        try {
            Files.deleteIfExists(file());
        } catch (IOException ignored) {
            // Harmless: the next save overwrites it, and a stale draft is visible in the till.
        }
    }

    private static void write(Properties properties) {
        Path path = file();
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = Files.createTempFile(parent, "cart", ".tmp");
            try (OutputStream out = Files.newOutputStream(temp)) {
                properties.store(out, "Kotahub order in progress");
            }
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            System.err.println("Could not keep the order in progress: " + e.getMessage());
        }
    }

    private static int parseInt(String value, int fallback) {
        try {
            return value == null ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static long parseLong(String value, long fallback) {
        try {
            return value == null ? fallback : Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String value, double fallback) {
        try {
            return value == null ? fallback : Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}

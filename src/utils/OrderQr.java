package utils;

import java.util.Locale;

/**
 * The order code a scanner gun reads to clear a finished order off the till.
 *
 * <p>Deliberately not the payment code. A payment code is a live link to a gateway and is only
 * valid while an intent is open; printing one that also closed the order would mean a customer
 * waving a receipt could clear somebody else's work, and an expired payment code would stop being
 * a valid order code. Keeping the two separate also means the till can hand the order code to a
 * scanner without ever exposing a payment credential.
 *
 * <p>The prefix makes the two unambiguous in both directions: a scanned payment link is rejected
 * here, and a scanned order code can never be mistaken for something to charge.
 */
public final class OrderQr {

    private static final String PREFIX = "KOTAHUB-ORDER:";

    private OrderQr() {
    }

    /** Builds the payload to encode for a recorded sale. */
    public static String encode(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("An order code needs a reference");
        }
        return PREFIX + reference.trim().toUpperCase(Locale.ROOT);
    }

    /** The reference inside a scanned code, or null when this is not an order code. */
    public static String decode(String scanned) {
        if (scanned == null) {
            return null;
        }
        String text = scanned.trim();
        if (!text.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return null;
        }
        String reference = text.substring(PREFIX.length()).trim();
        return reference.isEmpty() ? null : reference.toUpperCase(Locale.ROOT);
    }

    /**
     * True when the payload is a link a phone would open.
     *
     * <p>Used to refuse a payment link that was scanned at the clearing prompt: charging and
     * clearing must never be the same scan.
     */
    public static boolean isPaymentLink(String scanned) {
        if (scanned == null) {
            return false;
        }
        String text = scanned.trim().toLowerCase(Locale.ROOT);
        return text.startsWith("http://") || text.startsWith("https://");
    }
}

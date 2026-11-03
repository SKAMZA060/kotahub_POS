package api;

/**
 * Mirrors the Hub's {@code PaymentDtos.IntentView}: one payment attempt and the code to render.
 *
 * <p>The till never builds payment data itself. It asks the Hub to start a payment and gets back a
 * string to draw, which is why no gateway key exists anywhere in the desktop client.
 */
public class HubPaymentIntent {

    public Long id;
    public String status;
    public String provider;
    public String mode;
    public long amountCents;
    public String currency;

    /** The string to render as a code. Null when this provider is not a code-based flow. */
    public String qrPayload;
    public String checkoutUrl;
    public String expiresAt;
    public String failureReason;

    /**
     * Whether the gateway signed this code.
     *
     * <p>False means the payload was assembled from a static merchant code: nothing vouches for the
     * amount and no callback will arrive, so the cashier has to check the customer's phone. It
     * defaults to true so a server that does not send the field is treated as signed, which is what
     * it would have been.
     */
    public boolean qrSigned = true;

    public boolean isPaid() {
        return "PAID".equalsIgnoreCase(status);
    }

    public boolean isFailed() {
        return "FAILED".equalsIgnoreCase(status);
    }

    public boolean isExpired() {
        return "EXPIRED".equalsIgnoreCase(status);
    }

    public boolean isCancelled() {
        return "CANCELLED".equalsIgnoreCase(status);
    }

    /** True once nothing further can happen, so polling should stop. */
    public boolean isTerminal() {
        return isPaid() || isFailed() || isExpired() || isCancelled();
    }

    /**
     * True when a person has to vouch for the payment.
     *
     * <p>An unsigned code never confirms itself, so waiting for the server would leave the cashier
     * at a dialog that can only time out.
     */
    public boolean requiresManualConfirmation() {
        return !qrSigned && !isTerminal();
    }

    /** The code to draw, or null when there is nothing scannable. */
    public String code() {
        return qrPayload == null || qrPayload.isBlank() ? null : qrPayload.trim();
    }
}

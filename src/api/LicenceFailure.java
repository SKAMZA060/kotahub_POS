package api;

/**
 * Turns a licence refusal into a sentence a shopkeeper can act on.
 *
 * <p>Expired, revoked, unknown and unpaid all arrive as the same 401, and the raw message from Hub is
 * not something to put in front of a shop with a queue at the counter. The wording points at
 * renewing, because that is the one thing they can do themselves - and it says the sales are safe,
 * because the first question after a lockout is whether anything was lost.
 *
 * <p>One place, because this text was written out three times: at startup, on the licence gate, and
 * on the onboarding step. Three copies of a sentence that must say the same thing is how a shop ends
 * up with two screens disagreeing about why it cannot trade.
 */
public final class LicenceFailure {

    private LicenceFailure() {
    }

    /**
     * @return a sentence naming what to do next, never null
     */
    public static String describe(Throwable cause) {
        if (cause == null) {
            return "The licence could not be checked. Press the button to try again.";
        }
        if (cause instanceof HubApiException api) {
            if (api.getStatusCode() == 401 || api.getStatusCode() == 403) {
                return "This terminal's licence is not active. Renew it in Hub, then press the button "
                        + "again - your sales, open orders and the order in progress are safe.";
            }
            if (api.getStatusCode() >= 500) {
                return "Hub could not check the licence just now. Press the button to try again.";
            }
            String message = api.getMessage();
            if (message != null && !message.isBlank()) {
                return message;
            }
        }
        String message = cause.getMessage();
        if (message == null || message.isBlank()) {
            message = cause.getClass().getSimpleName();
        }
        return "Could not reach Hub to check the licence: " + message
                + ". The till stays locked until a check succeeds.";
    }
}

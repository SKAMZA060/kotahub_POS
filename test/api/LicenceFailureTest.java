package api;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * What a shop is told when its licence will not open the till.
 *
 * <p>Expired, revoked and unpaid all arrive as the same 401, and "Licence is not valid" is the same
 * text for all three - which is why a shop after a lapsed renewal reported the till as broken. The
 * sentence has to name the one thing they can do, and has to say nothing was lost.
 */
class LicenceFailureTest {

    @Test
    void anInactiveLicencePointsAtRenewingAndReassuresAboutSales() {
        String text = LicenceFailure.describe(new HubApiException("no", 401, false));

        assertTrue(text.contains("Renew"), "must name the action the shop can take");
        assertTrue(text.contains("safe"), "the first worry is whether sales were lost");
    }

    @Test
    void aServerErrorAsksForARetryRatherThanBlamingTheLicence() {
        String text = LicenceFailure.describe(new HubApiException("boom", 503, true));

        assertTrue(text.contains("try again"));
        assertTrue(!text.contains("Renew"), "Hub being down is not a licensing problem");
    }

    @Test
    void aNetworkFailureSaysTheTillStaysLocked() {
        String text = LicenceFailure.describe(new java.io.IOException("no route to host"));

        assertTrue(text.contains("no route to host"), "the real reason must survive");
        assertTrue(text.contains("locked"));
    }

    @Test
    void nothingAtAllStillProducesASentence() {
        String text = LicenceFailure.describe(null);

        assertTrue(text != null && !text.isBlank());
        assertTrue(text.contains("try again"));
    }

    @Test
    void aCauseWithNoMessageIsNamedByItsType() {
        String text = LicenceFailure.describe(new IllegalStateException());

        assertTrue(text.contains("IllegalStateException"));
    }
}

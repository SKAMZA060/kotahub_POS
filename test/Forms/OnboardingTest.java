package Forms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import api.HubApiClient;
import javax.swing.JLabel;
import org.junit.jupiter.api.Test;

/**
 * The first-run wizard's rules, without a screen.
 *
 * <p>Two of these protect things that are invisible until they bite: Continue must stay shut until the
 * licence verifies, or a shop reaches the counter with no session; and long text must actually wrap,
 * because this JVM ignores a {@code div} width and clipped sentences mid-word at the card edge.
 */
class OnboardingTest {

    private static Onboarding wizard() {
        return new Onboarding(new HubApiClient(), (session, key) -> { }, null);
    }

    @Test
    void itOpensOnTheWelcomeStep() {
        assertEquals(0, wizard().currentStep());
    }

    @Test
    void theWelcomeStepCanBeLeftImmediately() {
        assertTrue(wizard().canAdvance(), "the first screen asks for nothing, so it cannot block");
    }

    /**
     * The licence is the only hard prerequisite. Without this, a shop that skips checking reaches
     * Open till with no session and the terminal fails at the worst possible moment.
     */
    @Test
    void theLicenceStepBlocksUntilTheKeyVerifies() {
        Onboarding wizard = wizard();
        wizard.goTo(1);

        assertEquals(1, wizard.currentStep());
        assertFalse(wizard.canAdvance(), "Continue must be shut until the licence checks out");
    }

    @Test
    void everyStepCanBeReachedByGoingBack() {
        Onboarding wizard = wizard();
        wizard.goTo(3);
        assertEquals(3, wizard.currentStep());

        wizard.goTo(1);
        assertEquals(1, wizard.currentStep(), "Back must not be a one-way door");
    }

    @Test
    void aStepOutsideTheRangeIsIgnoredRatherThanBreaking() {
        Onboarding wizard = wizard();
        wizard.goTo(9);
        assertEquals(0, wizard.currentStep());
        wizard.goTo(-1);
        assertEquals(0, wizard.currentStep());
    }

    @Test
    void thePrinterStepCarriesTheSameControlsSettingsUses() {
        // One component, embedded twice - so a shop cannot find different choices in each place.
        assertNotNull(wizard().printerPanel());
    }

    /**
     * Measured: this JVM's HTML renderer ignores {@code <div style='width:…'>} and {@code <p>}, so the
     * text stayed on one line and was clipped. A table width is honoured. This pins the form that
     * works rather than the one that reads better.
     */
    @Test
    void longTextIsWrappedByAWidthTheRendererHonours() {
        String sentence = "An internet connection is required. The till checks its licence online at "
                + "every start, which is how a renewal takes effect without anyone visiting.";

        JLabel label = new JLabel(Onboarding.wrap(sentence, 600));
        label.setFont(ui.Theme.body(10));

        assertTrue(label.getPreferredSize().width <= 600,
                "text wider than the column will be clipped at the card edge");
        assertTrue(label.getPreferredSize().height > 14,
                "one line tall means it did not wrap");
    }

    @Test
    void theSharedPanelWrapsItsOwnHintsToo() {
        JLabel label = new JLabel(PrinterSetupPanel.wrap(
                "Most thermal printers take 80 mm. The small cheap ones take 58 mm - choosing 80 on "
                        + "those clips the right-hand side of every line.", 380));
        label.setFont(ui.Theme.body(10));

        assertTrue(label.getPreferredSize().width <= 380);
    }
}

package api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The rolled-paper width decides whether a receipt is readable.
 *
 * <p>It was hardcoded to 80 mm, so a shop with a 58 mm printer got a clipped or squeezed slip and no
 * indication why. The failure is invisible on screen and obvious only to the cashier holding the paper.
 */
class PrintSettingsTest {

    @Test
    void bothSoldWidthsAreHonoured() {
        assertEquals(80, PrintSettings.parseWidth("80"));
        assertEquals(58, PrintSettings.parseWidth("58"));
    }

    @Test
    void aWidthInPointsMatchesTheRoll() {
        // 80 mm is 226.77 points; the conversion is what the page geometry is built from.
        assertEquals(80 * PrintSettings.POINTS_PER_MM, PrintSettings.parseWidth("80") * PrintSettings.POINTS_PER_MM,
                0.001);
    }

    @Test
    void aBadValueFallsBackToTheDefaultRatherThanStoppingTheTill() {
        // A receipt that comes out slightly wrong beats a shop that cannot sell anything.
        assertEquals(PrintSettings.STANDARD_WIDTH_MM, PrintSettings.parseWidth(null));
        assertEquals(PrintSettings.STANDARD_WIDTH_MM, PrintSettings.parseWidth(""));
        assertEquals(PrintSettings.STANDARD_WIDTH_MM, PrintSettings.parseWidth("wide"));
        assertEquals(PrintSettings.STANDARD_WIDTH_MM, PrintSettings.parseWidth("0"));
        assertEquals(PrintSettings.STANDARD_WIDTH_MM, PrintSettings.parseWidth("-58"));
        assertEquals(PrintSettings.STANDARD_WIDTH_MM, PrintSettings.parseWidth("5000"));
    }

    @Test
    void aDecimalWidthIsRoundedRatherThanTreatedAsInvalid() {
        assertEquals(58, PrintSettings.parseWidth("57.6"));
        assertEquals(80, PrintSettings.parseWidth(" 80.4 "));
    }

    @Test
    void theDefaultIsTheStandardRoll() {
        assertEquals(PrintSettings.STANDARD_WIDTH_MM, PrintSettings.paperWidthMm());
        assertTrue(PrintSettings.paperWidthPoints() > 200);
    }
}

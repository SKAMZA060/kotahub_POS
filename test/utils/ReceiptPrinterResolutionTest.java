package utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.awt.print.PrinterJob;
import javax.print.PrintService;
import org.junit.jupiter.api.Test;

/**
 * Choosing which printer a receipt comes out of.
 *
 * <p>Before this, every job went to the operating system's default, so a till with both a receipt
 * printer and an office printer produced slips on whichever one the OS happened to list first, and
 * nothing on screen said so. The dangerous half is the fallback: a printer can be uninstalled between
 * sessions, and refusing to print then costs a sale.
 */
class ReceiptPrinterResolutionTest {

    @Test
    void noSavedPrinterMeansTheOperatingSystemDefault() {
        // Returning null is what tells the caller "do not override", so the OS default is used.
        assertNull(ReceiptPrinter.resolvePrinter(null));
        assertNull(ReceiptPrinter.resolvePrinter(""));
        assertNull(ReceiptPrinter.resolvePrinter("   "));
    }

    @Test
    void aNameThatIsNotInstalledFallsBackInsteadOfThrowing() {
        // A shop that uninstalls a printer between shifts must still be able to sell.
        assertNull(ReceiptPrinter.resolvePrinter("Definitely Not An Installed Printer 9000"));
    }

    @Test
    void anInstalledPrinterIsResolvedRegardlessOfCase() {
        PrintService[] available = PrinterJob.lookupPrintServices();
        if (available.length == 0) {
            // A bare CI box has no printers at all; there is nothing to resolve and nothing to prove.
            return;
        }
        String name = available[0].getName();

        assertNotNull(ReceiptPrinter.resolvePrinter(name));
        assertNotNull(ReceiptPrinter.resolvePrinter(name.toUpperCase(java.util.Locale.ROOT)),
                "the operating system name should not have to match exactly");
        assertNotNull(ReceiptPrinter.resolvePrinter("  " + name + "  "),
                "a stray space from a hand-edited file should not lose the printer");
    }

    @Test
    void buildingAJobNeverThrowsEvenWithNoPrintersInstalled() {
        // The till opens and prints on machines with no printer; that must degrade, not crash.
        assertDoesNotThrow(ReceiptPrinter::printerJobForReceipts);
    }

    @Test
    void thePageFormatCarriesTheConfiguredRollWidth() {
        PrinterJob job = ReceiptPrinter.printerJobForReceipts();
        double widthPoints = ReceiptPrinter.receiptPageFormat(job).getPaper().getWidth();

        // 80 mm or 58 mm depending on this machine's config, never the 612pt of US Letter.
        org.junit.jupiter.api.Assertions.assertTrue(widthPoints < 300,
                "the roll is narrow; a letter-width page means the paper was never applied");
        org.junit.jupiter.api.Assertions.assertTrue(widthPoints > 100);
    }
}

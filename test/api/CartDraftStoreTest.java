package api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A half-rung-up order must survive a lapse or a crash, and must never come back after it is paid.
 *
 * <p>Losing the order meant asking the customer to repeat it; resurrecting a paid one would print a
 * second receipt for the same food. Both are pinned here.
 */
class CartDraftStoreTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void forgetOverride() {
        System.clearProperty("kotahub.cart.file");
    }

    private Path pointAt(String fileName) {
        Path file = tempDir.resolve(fileName);
        System.setProperty("kotahub.cart.file", file.toString());
        return file;
    }

    private static CartDraftStore.Line kota() {
        return new CartDraftStore.Line(100L, "Kota", 35.0, 2, "6001234567890");
    }

    private static CartDraftStore.Line coldDrink() {
        return new CartDraftStore.Line(101L, "Cold drink", 12.5, 1, null);
    }

    @Test
    void theOrderOnTheCounterComesBackExactlyAsItWas() {
        pointAt("cart.properties");

        CartDraftStore.save("Thabo", List.of(kota(), coldDrink()));
        CartDraftStore.Draft draft = CartDraftStore.load();

        assertEquals("Thabo", draft.customerName());
        assertEquals(2, draft.lines().size());
        CartDraftStore.Line first = draft.lines().get(0);
        assertEquals(100L, first.productId());
        assertEquals("Kota", first.productName());
        assertEquals(35.0, first.unitPrice(), 0.001);
        assertEquals(2, first.quantity());
        assertEquals("6001234567890", first.barcode());
        assertEquals(null, draft.lines().get(1).barcode(), "a line without a barcode stays that way");
    }

    @Test
    void payingForTheOrderRemovesTheDraft() {
        Path file = pointAt("cart.properties");
        CartDraftStore.save("Thabo", List.of(kota()));

        CartDraftStore.clear();

        assertFalse(Files.exists(file));
        assertTrue(CartDraftStore.load().isEmpty());
    }

    @Test
    void anEmptyOrderDoesNotLeaveAFileBehind() {
        Path file = pointAt("cart.properties");

        CartDraftStore.save("Thabo", List.of());

        assertFalse(Files.exists(file));
    }

    @Test
    void aCorruptDraftLoadsAsNoOrderRatherThanStoppingTheTill() throws IOException {
        Path file = pointAt("cart.properties");
        Files.writeString(file, "count=not-a-number\\nline.0.name=Kota\\n");

        CartDraftStore.Draft draft = CartDraftStore.load();

        assertTrue(draft.isEmpty());
    }

    /** A customer name with separators in it must not corrupt the file. */
    @Test
    void namesAndProductsWithAwkwardCharactersSurviveARoundTrip() {
        pointAt("cart.properties");
        CartDraftStore.save("A|B=C\nD", List.of(
                new CartDraftStore.Line(7L, "Kota & \"cheese\"", 40.0, 1, "123")));

        CartDraftStore.Draft draft = CartDraftStore.load();

        assertEquals("A|B=C\nD", draft.customerName());
        assertEquals("Kota & \"cheese\"", draft.lines().get(0).productName());
    }
}

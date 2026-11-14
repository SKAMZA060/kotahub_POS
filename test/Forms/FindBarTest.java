package Forms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Models.Product;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * What happens when the cashier presses Enter.
 *
 * <p>This is the decision that can cost money: Enter either adds one item or leaves the grid for the
 * cashier to choose. Getting it wrong adds the wrong product to a sale the customer is watching. The
 * rule is narrow on purpose - exactly one match adds, anything else does not.
 */
class FindBarTest {

    private final List<Product> shown = new ArrayList<>();
    private final List<Product> added = new ArrayList<>();
    private int resets;

    private static Product product(String name, String barcode) {
        Product p = new Product();
        p.setProductName(name);
        p.setBarcode(barcode);
        p.setProductCategory("General");
        p.setProductPrice(10d);
        return p;
    }

    private FindBar bar(List<Product> catalogue) {
        return FindBar.withLookup(catalogue,
                shown::addAll,
                added::add,
                () -> resets++);
    }

    private static void type(FindBar bar, String text) {
        bar.field().setText(text);
    }

    @Test
    void oneMatchIsAddedWhenEnterIsPressed() {
        List<Product> catalogue = List.of(product("Bread", "6001234567890"),
                product("Milk", "6009876543210"));
        FindBar bar = bar(catalogue);
        type(bar, "6001234567890");

        bar.submit();

        assertEquals(1, added.size());
        assertEquals("Bread", added.get(0).getProductName());
    }

    @Test
    void twoMatchesAreNotGuessedBetween() {
        // Enter must never pick one of several: the cashier has to look.
        List<Product> catalogue = List.of(product("Bread", null), product("Bread knife", null));
        FindBar bar = bar(catalogue);
        type(bar, "bread");

        bar.submit();

        assertTrue(added.isEmpty(), "nothing should be added when the choice is ambiguous");
    }

    @Test
    void theFieldIsClearedAfterAnAddSoTheNextScanStartsEmpty() {
        FindBar bar = bar(List.of(product("Bread", "6001234567890")));
        type(bar, "6001234567890");

        bar.submit();

        assertEquals("", bar.field().getText());
    }

    @Test
    void aShortNumberIsNotSentToTheHub() {
        // Below barcode length it is more likely a price being typed than a barcode.
        int[] lookups = {0};
        FindBar bar = new FindBar(new FindBar.Handler() {
            @Override
            public List<Product> onFilter(String query) {
                return List.of();
            }

            @Override
            public void onAdd(Product product, String query) {
                added.add(product);
            }
        }, () -> resets++);
        bar.setLookup(barcode -> {
            lookups[0]++;
            return null;
        });
        type(bar, "12345");

        bar.submit();

        assertEquals(0, lookups[0]);
    }

    @Test
    void aBarcodeTheCatalogueDoesNotHaveIsAskedOfTheHub() {
        Product fromHub = product("New item", "1112223334445");
        FindBar bar = new FindBar(new FindBar.Handler() {
            @Override
            public List<Product> onFilter(String query) {
                return List.of();
            }

            @Override
            public void onAdd(Product product, String query) {
                added.add(product);
            }
        }, () -> resets++);
        bar.setLookup(barcode -> "1112223334445".equals(barcode) ? fromHub : null);
        type(bar, "1112223334445");

        bar.submit();

        assertEquals(1, added.size());
        assertSame(fromHub, added.get(0));
    }

    @Test
    void aBarcodeNobodyKnowsAddsNothing() {
        FindBar bar = new FindBar(new FindBar.Handler() {
            @Override
            public List<Product> onFilter(String query) {
                return List.of();
            }

            @Override
            public void onAdd(Product product, String query) {
                added.add(product);
            }
        }, () -> resets++);
        bar.setLookup(barcode -> null);
        type(bar, "9998887776665");

        bar.submit();

        assertTrue(added.isEmpty());
    }

    @Test
    void withoutALookupALongNumberSimplyAddsNothing() {
        // A caller with no session still must not throw.
        FindBar bar = new FindBar(new FindBar.Handler() {
            @Override
            public List<Product> onFilter(String query) {
                return List.of();
            }

            @Override
            public void onAdd(Product product, String query) {
                added.add(product);
            }
        }, () -> resets++);
        type(bar, "6001234567890");

        bar.submit();

        assertTrue(added.isEmpty());
        // The text stays so the cashier can see what was scanned and correct it.
        assertEquals("6001234567890", bar.field().getText());
    }

    @Test
    void anEmptyFieldDoesNothingAtAll() {
        FindBar bar = bar(List.of(product("Bread", "6001234567890")));
        type(bar, "   ");

        bar.submit();

        assertTrue(added.isEmpty());
        assertEquals(0, shown.size());
    }
}

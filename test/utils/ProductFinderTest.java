package utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import Models.Product;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * How a scanned barcode and a typed name both find the right item.
 *
 * <p>A retail counter scans; a food counter types, because a prepared meal has no barcode. Treating
 * those as one gesture is what keeps the till from growing two search boxes, and these tests pin the
 * behaviour that makes it safe: an exact barcode wins, a partial name never adds the wrong thing.
 */
class ProductFinderTest {

    private static Product product(String name, String barcode) {
        return product(name, barcode, "General");
    }

    private static Product product(String name, String barcode, String category) {
        Product p = new Product();
        p.setProductName(name);
        p.setBarcode(barcode);
        p.setProductCategory(category);
        return p;
    }

    private static List<Product> shop() {
        return List.of(
                product("Bread", "6001234567890", "Bakery"),
                product("Bread knife", "6001234567891", "Household"),
                product("Brown Bread", null, "Bakery"),
                product("Milk 2L", "6009876543210", "Dairy"),
                product("Kota", null, "Meals"));
    }

    @Test
    void anExactBarcodeFindsItsProduct() {
        Product hit = ProductFinder.exactBarcode(shop(), "6001234567890");

        assertEquals("Bread", hit.getProductName());
    }

    @Test
    void aBarcodePrefixNeverCountsAsAHit() {
        // Barcodes are numbered in runs, so a prefix match would add the neighbour's item.
        assertNull(ProductFinder.exactBarcode(shop(), "600123456789"));
    }

    @Test
    void barcodeMatchingIgnoresSurroundingWhitespace() {
        assertEquals("Milk 2L",
                ProductFinder.exactBarcode(shop(), "  6009876543210  ").getProductName());
    }

    @Test
    void aPreparedMealIsFoundByTypingItsName() {
        // Meals carry no barcode at all, so a name search is the only way to reach one.
        List<Product> matches = ProductFinder.matching(shop(), "kota");

        assertEquals(1, matches.size());
        assertEquals("Kota", matches.get(0).getProductName());
        assertNull(matches.get(0).getBarcode());
    }

    @Test
    void aShorterNameRanksAboveALongerOneThatContainsIt() {
        // "Bread" must be first: with Enter adding a single match, the order decides the sale.
        List<Product> matches = ProductFinder.matching(shop(), "bread");

        assertEquals("Bread", matches.get(0).getProductName());
        assertTrue(matches.size() > 1, "the knife and brown bread should also match");
    }

    @Test
    void searchingIsCaseInsensitive() {
        assertEquals("Milk 2L", ProductFinder.matching(shop(), "MILK").get(0).getProductName());
    }

    @Test
    void aTypedBarcodePrefixFiltersToThatItem() {
        List<Product> matches = ProductFinder.matching(shop(), "6001234567890");

        assertEquals(1, matches.size());
        assertEquals("Bread", matches.get(0).getProductName());
    }

    @Test
    void theCategoryIsSearchableWhenTheNameIsNotRemembered() {
        List<Product> matches = ProductFinder.matching(shop(), "dairy");

        assertEquals(1, matches.size());
        assertEquals("Milk 2L", matches.get(0).getProductName());
    }

    @Test
    void anEmptyQueryMatchesNothingRatherThanEverything() {
        assertTrue(ProductFinder.matching(shop(), "").isEmpty());
        assertTrue(ProductFinder.matching(shop(), "   ").isEmpty());
        assertTrue(ProductFinder.matching(shop(), null).isEmpty());
    }

    @Test
    void aNullCatalogueDoesNotThrow() {
        assertTrue(ProductFinder.matching(null, "bread").isEmpty());
        assertNull(ProductFinder.exactBarcode(null, "6001234567890"));
    }

    @Test
    void aNullProductInsideTheCatalogueIsSkipped() {
        List<Product> withHole = java.util.Arrays.asList(product("Bread", null), null);

        assertEquals(1, ProductFinder.matching(withHole, "bread").size());
    }

    @Test
    void onlyABarcodeLengthDigitStringIsWorthAskingTheHubAbout() {
        assertTrue(ProductFinder.looksLikeBarcode("6001234567890"));
        assertTrue(ProductFinder.looksLikeBarcode("123456"));
        // Shorter than a barcode: more likely a price someone started typing.
        assertFalse(ProductFinder.looksLikeBarcode("12345"));
        assertFalse(ProductFinder.looksLikeBarcode("bread"));
        assertFalse(ProductFinder.looksLikeBarcode("60012345678a"));
        assertFalse(ProductFinder.looksLikeBarcode(""));
    }

    @Test
    void theReturnedProductIsTheSameObjectSoTheTileCanBeFound() {
        // The grid locates a tile by identity, so a copy would fail to highlight or animate.
        List<Product> catalogue = shop();
        assertSame(catalogue.get(0), ProductFinder.exactBarcode(catalogue, "6001234567890"));
    }
}

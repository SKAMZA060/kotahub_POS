package utils;

import Models.Product;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns whatever the cashier typed or scanned into the products to show.
 *
 * <p>One rule set for both kinds of till. A retail counter scans a barcode; a food counter types
 * "kota" because a prepared meal has no barcode at all. Handling those as two features would mean
 * two inputs, two code paths and two sets of bugs, so they are one: the query is matched against the
 * barcode exactly first, and against the name and category when that finds nothing.
 *
 * <p>Kept free of Swing so the matching can be tested without a screen. The caller decides what to do
 * with the answer; this class only decides what matches.
 */
public final class ProductFinder {

    /**
     * Shortest digit string treated as a barcode rather than a search term.
     *
     * <p>Scanner guns type the barcode and press Enter. Below this length a number is far more likely
     * to be a price the cashier started typing, and looking it up against the Hub would be a wasted
     * round trip on every keystroke.
     */
    static final int MIN_BARCODE_DIGITS = 6;

    private ProductFinder() {
    }

    /**
     * The product whose barcode is exactly this query, or null.
     *
     * <p>Exact, not prefix: a barcode is an identity, and matching a prefix would add the wrong item
     * whenever one barcode is the start of another - which is common, because they are numbered in
     * runs.
     */
    public static Product exactBarcode(List<Product> catalogue, String query) {
        String wanted = trim(query);
        if (wanted.isEmpty() || catalogue == null) {
            return null;
        }
        for (Product product : catalogue) {
            String barcode = product == null ? null : product.getBarcode();
            if (barcode != null && barcode.equalsIgnoreCase(wanted)) {
                return product;
            }
        }
        return null;
    }

    /**
     * Everything matching the query, best matches first.
     *
     * <p>Ordered by how the cashier most likely meant it: barcode prefix, then name starts-with, then
     * name contains, then category. Without that ordering a search for "bread" puts "Bread knife"
     * above "Bread" and the wrong one is one Enter away.
     *
     * @return an empty list for a blank query, never null
     */
    public static List<Product> matching(List<Product> catalogue, String query) {
        List<Product> out = new ArrayList<>();
        String wanted = trim(query).toLowerCase(Locale.ROOT);
        if (wanted.isEmpty() || catalogue == null) {
            return out;
        }

        List<Product> barcodeHits = new ArrayList<>();
        List<Product> nameStarts = new ArrayList<>();
        List<Product> nameHas = new ArrayList<>();
        List<Product> categoryHas = new ArrayList<>();

        for (Product product : catalogue) {
            if (product == null) {
                continue;
            }
            String barcode = lower(product.getBarcode());
            String name = lower(product.getProductName());
            String category = lower(product.getProductCategory());

            if (!barcode.isEmpty() && barcode.startsWith(wanted)) {
                barcodeHits.add(product);
            } else if (name.startsWith(wanted)) {
                nameStarts.add(product);
            } else if (name.contains(wanted)) {
                nameHas.add(product);
            } else if (category.contains(wanted)) {
                categoryHas.add(product);
            }
        }

        out.addAll(barcodeHits);
        out.addAll(nameStarts);
        out.addAll(nameHas);
        out.addAll(categoryHas);
        return out;
    }

    /**
     * Whether the query is worth asking the Hub about when the local catalogue has no exact match.
     *
     * <p>Only a digit string of barcode length qualifies. A name the local catalogue does not have is
     * a name the shop does not sell, so asking the Hub about it would be a round trip to be told the
     * same thing.
     */
    public static boolean looksLikeBarcode(String query) {
        String wanted = trim(query);
        if (wanted.length() < MIN_BARCODE_DIGITS) {
            return false;
        }
        for (int i = 0; i < wanted.length(); i++) {
            if (!Character.isDigit(wanted.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }
}

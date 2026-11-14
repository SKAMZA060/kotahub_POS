package Forms;

import Models.Product;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import ui.Theme;
import utils.ProductFinder;

/**
 * The one line a cashier uses to find an item: scan it, or type its name.
 *
 * <p>A retail counter works by barcode and a food counter works by name, because a prepared meal has
 * no barcode. Those are the same gesture - aim at one item - so they are one field rather than two
 * features. The difference is only what the query is matched against, and {@link ProductFinder}
 * decides that.
 *
 * <p>The field takes focus whenever the till is opened or an item is added, because a scanner gun is
 * a keyboard: it types into whatever has focus. If focus drifts to a tile, the next scan goes nowhere
 * and the cashier will not know why.
 */
public class FindBar extends JPanel {

    /** What the till should do with a query: show these matches, or add this one. */
    public interface Handler {

        /** @return the products matching the query, in the order they should be shown */
        List<Product> onFilter(String query);

        /** Called for a query that the till resolved to a single item. */
        void onAdd(Product product, String query);
    }

    private static final String SCAN_HINT = "Scan a barcode, or type a name";

    private final JTextField field = new JTextField();
    private final JLabel hint = Theme.muted(SCAN_HINT, 11);
    private final Handler handler;
    private final Runnable onQueryEmpty;

    /** Set after construction by the till, once it has a session to ask the Hub with. */
    private Function<String, Product> lookup;

    /**
     * @param onQueryEmpty restores the full grid when the field is cleared, so a filtered grid is
     *     never mistaken for the shop's whole catalogue
     */
    public FindBar(Handler handler, Runnable onQueryEmpty) {
        this.handler = handler;
        this.onQueryEmpty = onQueryEmpty;

        setLayout(new BorderLayout(8, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));

        field.setFont(Theme.body(13));
        Theme.styleField(field);
        field.setPreferredSize(new Dimension(0, 34));
        // The gun's Enter must not also press a focused button.
        field.setFocusTraversalKeysEnabled(false);

        add(field, BorderLayout.CENTER);
        add(hint, BorderLayout.EAST);

        field.addActionListener(event -> submit());
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                filter();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                filter();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                filter();
            }
        });
    }

    /** Puts the caret back in the field. Called on open and after every add. */
    public void focusField() {
        SwingUtilities.invokeLater(() -> {
            field.requestFocusInWindow();
            field.selectAll();
        });
    }

    private void clear() {
        field.setText("");
    }

    /**
     * Supplies the Hub lookup used for a barcode the cached catalogue does not have.
     *
     * <p>A setter rather than a constructor argument because the bar is built with the layout, which
     * happens before the session exists.
     */
    public void setLookup(Function<String, Product> lookup) {
        this.lookup = lookup;
    }

    /** Visible for tests: the field the scanner types into. */
    JTextField field() {
        return field;
    }

    private void filter() {
        String query = field.getText().trim();
        if (query.isEmpty()) {
            onQueryEmpty.run();
            return;
        }
        handler.onFilter(query);
    }

    /**
     * Resolves the field to one item, or leaves the matches on screen.
     *
     * <p>Exactly-one match is added, because that is the common case: the gun scanned a barcode, or
     * the cashier typed enough of a name to leave one item. Anything else keeps the filtered grid up
     * so the choice is made by looking rather than by guessing.
     */
    void submit() {
        String query = field.getText().trim();
        if (query.isEmpty()) {
            return;
        }

        List<Product> matches = handler.onFilter(query);
        if (matches.size() == 1) {
            add(matches.get(0), query);
            return;
        }

        if (matches.isEmpty() && ProductFinder.looksLikeBarcode(query)) {
            Product fromHub = lookup == null ? null : lookup.apply(query);
            if (fromHub != null) {
                add(fromHub, query);
            } else {
                hint.setText("No item with that barcode");
            }
        }
    }

    private void add(Product product, String query) {
        handler.onAdd(product, query);
        clear();
        hint.setText(SCAN_HINT);
        // The next scan has to land in this field, so focus is restored rather than left wherever
        // the click landed.
        focusField();
    }

    /**
     * Builds the bar the till uses, so the wiring lives in one place instead of in a panel.
     *
     */
    public static FindBar withLookup(List<Product> catalogue,
            Consumer<List<Product>> show,
            Consumer<Product> add,
            Runnable reset) {

        return new FindBar(new Handler() {
            @Override
            public List<Product> onFilter(String query) {
                List<Product> matches = ProductFinder.matching(catalogue, query);
                show.accept(matches);
                return matches;
            }

            @Override
            public void onAdd(Product product, String query) {
                add.accept(product);
            }
        }, reset);
    }
}

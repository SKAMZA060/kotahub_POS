/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package Forms;

import Models.Product;
import SwingComponents.ScrollBar;
import SwingItem.Cart;
import SwingItem.Item;
import api.HubApiClient;
import api.HubSession;
import api.SaleSubmissionService;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import ui.Theme;



/**
 *
 * @author Kamogelo
 */
public class PoSMain extends javax.swing.JPanel{

    /**
     * Creates new form PoSMain
     * 
     */
    
     private Consumer<Product> onItemClick;
     private final Cart cartReference; // This should reference the actual cart component
  
     
    /** The one line a cashier scans or types into. */
    private FindBar findBar;

    /** Every product on the till, so filtering and barcode matching read one list. */
    private final java.util.List<Product> catalogue = new java.util.ArrayList<>();

    /**
     * Asked for a barcode the cached catalogue does not have. Null until the till supplies it.
     *
     * <p>The catalogue is a snapshot, so an item added at the Hub since the last refresh is invisible
     * here. The barcode route is exact and shop-scoped, which makes it the right fallback: it either
     * knows the item or the shop does not sell it.
     */
    private java.util.function.Function<String, Product> barcodeLookup;

    /** Shown in place of the grid when Hub returns no sellable items, instead of a blank void. */
    private java.awt.CardLayout productsCards;
    /**
     * The container the cards belong to.
     *
     * <p>Held as a field because {@link #refreshEmptyState()} has to name it. It used to be a local,
     * so the toggle walked up from {@code scroll} instead and passed the parent of the card panel -
     * a container that does not own the layout. {@code CardLayout.show} then threw
     * {@code IllegalArgumentException: wrong parent for CardLayout} on the event thread, which
     * killed the rest of that update and left the screen half-drawn.
     */
    private javax.swing.JPanel productsBody;

    /** The left column. The fly animation lands on it, so its bounds are the item's resting area. */
    private javax.swing.JPanel ordersCard;

    /**
     * The selected-item preview, at the top of the left column.
     *
     * <p>It is a real member of the column rather than something painted over it. Painted over, the
     * card covered the order list - and with the list empty the "No open orders" hint sat centred
     * under it, so a card tall enough to show a portrait photo whole would have painted straight
     * over both. As a member it takes its space and the list gets the rest, whatever the window
     * size and however many orders are waiting.
     */
    private final SwingComponents.MainPanel itemPreview = new SwingComponents.MainPanel();
    private javax.swing.JPanel previewHolder;

    /** The resting text when the shop genuinely has nothing to sell. */
    private static final String EMPTY_CATALOGUE =
            "<html><div style='text-align:center;'>No items on this terminal yet.<br>"
            + "Add them to your Hub catalogue and they appear here.</div></html>";

    private final JLabel emptyProducts = new JLabel(EMPTY_CATALOGUE);

    public PoSMain(HubApiClient client, HubSession session,
            SaleSubmissionService saleSubmissionService) {
        initComponents();
        scroll.setVerticalScrollBar(new ScrollBar());
        removeScrollPaneBorders();
        cart1.initializeRuntime(client, session, saleSubmissionService);
        cart1.setOrderPanel(orderPanel1);
        orderPanel1.initializeRuntime(client, session);
        this.cartReference = cart1;
        buildLayout();
    }

    /**
     * Three cards - orders, products, cart - on a padded surface.
     *
     * <p>The generated form pinned a 274px panel with a stray separator and a text pane to the left
     * of the product grid, leaving most of the screen empty and pushing the cart's buttons out of the
     * window. A BorderLayout makes the middle column take the remaining space at any window size.
     */
    private void buildLayout() {
        removeAll();
        setLayout(new BorderLayout(14, 0));
        setBackground(Theme.SURFACE);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 16, 16));

        // The left column belongs to the tapped item: the fly-to-cart animation lands here and the
        // picture stays, which is the large view of whatever was selected. The order list sits
        // underneath it, so the column is the item first and the orders second.
        ordersCard = Theme.card();
        ordersCard.setLayout(new BorderLayout());
        ordersCard.setPreferredSize(new Dimension(300, 0));
        orderPanel1.setOpaque(false);
        // The order panel is a rounded card of its own, but it lives inside the column's card. While
        // it filled the column the two shapes coincided and the doubling could not be seen; now that
        // the preview takes the top, the order panel's own rounded top edge shows up as a seam
        // through the middle of the column. Clearing its surface leaves one continuous card.
        orderPanel1.setBackgroundColor(new java.awt.Color(0, 0, 0, 0));
        previewHolder = new JPanel(new BorderLayout());
        previewHolder.setOpaque(false);
        // The order panel below pads by 14. The preview card carries 10 of its own, so 4 here puts
        // the photo's left edge on the same line as the ORDERS heading instead of 8px out.
        previewHolder.setBorder(BorderFactory.createEmptyBorder(12, 4, 0, 4));
        // The column is already a card, so the resting preview does not draw a second one.
        itemPreview.setFramed(false);
        previewHolder.add(itemPreview, BorderLayout.CENTER);
        // Hidden until an item is tapped, so an untouched terminal shows the order list at full
        // height rather than reserving space for a preview that does not exist.
        previewHolder.setVisible(false);
        ordersCard.add(previewHolder, BorderLayout.NORTH);
        ordersCard.add(orderPanel1, BorderLayout.CENTER);

        JPanel productsCard = Theme.card();
        productsCard.setLayout(new BorderLayout(0, 10));
        productsCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JPanel productsHeader = new JPanel(new BorderLayout());
        productsHeader.setOpaque(false);
        productsHeader.add(Theme.sectionLabel("Products"), BorderLayout.WEST);
        productsHeader.add(Theme.muted("Tap an item to add it to the order", 11), BorderLayout.EAST);
        // The heading and the find bar share the top edge: the bar is part of how you look at the
        // catalogue, not a separate screen, so it must sit directly above the grid it filters.
        JPanel productsTop = new JPanel(new BorderLayout(0, 8));
        productsTop.setOpaque(false);
        productsTop.add(productsHeader, BorderLayout.NORTH);
        productsCard.add(productsTop, BorderLayout.NORTH);

        emptyProducts.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        emptyProducts.setForeground(Theme.MUTED);
        emptyProducts.setFont(Theme.body(13));
        JPanel emptyState = new JPanel(new java.awt.GridBagLayout());
        emptyState.setOpaque(false);
        emptyState.add(emptyProducts);

        // Swapped by card rather than hidden: an empty catalogue should read as a state, with the
        // hint where the grid would be, not as a caption pinned to the bottom edge.
        productsCards = new java.awt.CardLayout();
        productsBody = new JPanel(productsCards);
        productsBody.setOpaque(false);
        productsBody.add(scroll, "grid");
        productsBody.add(emptyState, "empty");
        productsCard.add(productsBody, BorderLayout.CENTER);
        productsCards.show(productsBody, "empty");

        productsTop.add(buildFindBar(), BorderLayout.CENTER);

        cart1.setPreferredSize(new Dimension(330, 0));
        cart1.setMinimumSize(new Dimension(320, 0));

        add(ordersCard, BorderLayout.WEST);
        add(productsCard, BorderLayout.CENTER);
        add(cart1, BorderLayout.EAST);
        revalidate();
    }

    /**
     * Hands the bar the catalogue and the one way to put an item in the order.
     *
     * <p>Called after every catalogue load. The lookup is optional because a caller that has no Hub
     * session - a preview or a test - can still filter what it was given.
     */
    public void configureFinder(java.util.function.Function<String, Product> lookup) {
        this.barcodeLookup = lookup;
        if (findBar != null) {
            findBar.setLookup(lookup);
        }
    }

    /**
     * Empties the grid and the list the finder searches, before a catalogue is rebuilt.
     *
     * <p>Both must be cleared together. {@link #addItem} appends, so a refresh that cleared only the
     * tiles would leave stale entries behind - and because the grid locates a tile by identity, a
     * stale entry means a search result with no tile to highlight or animate.
     */
    public void beginCatalogueLoad() {
        catalogue.clear();
        panelItem.removeAll();
    }

    /** Adds a product the catalogue load did not include, such as one just found by barcode. */
    public void addToCatalogue(Product product) {
        if (product != null) {
            catalogue.add(product);
        }
    }

    /** Puts the caret in the scan line. Called on open and after each add. */
    public void focusFinder() {
        if (findBar != null) {
            findBar.focusField();
        }
    }

    private FindBar buildFindBar() {
        findBar = FindBar.withLookup(
                catalogue,
                this::showMatches,
                // Straight into the order. A tile adds itself when clicked, but a scanned item has no
                // tile to click, so this is the one place the cart is fed without a tile involved.
                product -> {
                    cartReference.addItemToCart(product, 1);
                    if (onItemClick != null) {
                        // Still tell the till, so its own fly-to-cart preview runs for a scan too.
                        onItemClick.accept(product);
                    }
                },
                this::showAll);
        return findBar;
    }

    /**
     * Narrows the grid to the matches.
     *
     * <p>Toggles visibility rather than rebuilding tiles: each tile already holds its product, and
     * {@link Swing.WrapLayout} skips invisible components, so reflow is correct without destroying
     * and recreating images on every keystroke.
     */
    private void showMatches(java.util.List<Product> matches) {
        java.util.Set<Product> keep = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        keep.addAll(matches);
        boolean any = false;
        for (java.awt.Component component : panelItem.getComponents()) {
            if (component instanceof Item item && item.getData() != null) {
                boolean visible = keep.contains(item.getData());
                item.setVisible(visible);
                any |= visible;
            }
        }
        productsCards.show(productsBody, any ? "grid" : "empty");
        if (!any) {
            emptyProducts.setText("Nothing matches that. Clear the box to see everything.");
        }
        panelItem.revalidate();
        panelItem.repaint();
    }

    /** Restores every tile, where an empty search box means "the whole shop". */
    private void showAll() {
        for (java.awt.Component component : panelItem.getComponents()) {
            component.setVisible(true);
        }
        emptyProducts.setText(EMPTY_CATALOGUE);
        refreshEmptyState();
    }

    /** Toggles between the product grid and the empty hint after a catalogue load. */
    public void refreshEmptyState() {
        if (productsCards == null || productsBody == null) {
            return;
        }
        productsCards.show(productsBody, panelItem.getComponentCount() == 0 ? "empty" : "grid");
        productsBody.revalidate();
        productsBody.repaint();
    }

    public void setOnItemClick(Consumer<Product> onItemClick) {
        this.onItemClick = onItemClick;
    }

 public void addItem(Product data) {
        // The finder searches this list, so a tile and a search hit are always the same objects.
        catalogue.add(data);
        Item item = new Item();
        item.setData(data);
        item.setCartReference(cartReference); // Use the embedded cart

     // Set the click consumer for selection animation
        item.setOnItemClick(product -> {
            setSelected(item);
           // Also trigger the animation in the main POS class
            if (onItemClick != null) {
                onItemClick.accept(product);
            }
        });
       
        panelItem.add(item);
        panelItem.repaint();
        panelItem.revalidate();
        refreshEmptyState();
    }

 public void setSelected(Component item) {
        for (Component com : panelItem.getComponents()) {
            Item i = (Item) com;
            if (i.isSelected()) {
                i.setSelected(false);
            }
        }
        ((Item) item).setSelected(true);
    }
  
  
   public javax.swing.JPanel getPanelItem() {
        return panelItem;
    }

    /**
     * Where a tapped item comes to rest: the whole left column.
     *
     * <p>This is the stage the fly-to-cart animation lands on, so it is the area that shows the
     * selected item large. Reported as a component rather than a rectangle because the caller needs
     * it in its own coordinate space, and that differs from this panel's.
     */
    public javax.swing.JComponent getOrdersCard() {
        return ordersCard;
    }

    /**
     * Shows the tapped item at the top of the left column, or hides it when {@code size} is null.
     *
     * <p>The flight animation hands the item over here when it lands: the card the overlay drew and
     * the card that stays are the same size in the same place, so the handover is invisible.
     */
    public void showItemPreview(javax.swing.Icon photo, String title, String price, Dimension size) {
        if (previewHolder == null) {
            return;
        }
        if (size == null || photo == null) {
            itemPreview.setImage(null);
            previewHolder.setVisible(false);
            previewHolder.setPreferredSize(new Dimension(0, 0));
        } else {
            itemPreview.setImage(photo);
            itemPreview.setCaption(title, price);
            itemPreview.setImageSize(size);
            // Centred, so a card narrower than the column (a landscape or very tall photo) sits in
            // the middle rather than hugging the left edge.
            itemPreview.setImageLocation(new Point(Math.max(0, (columnWidth() - size.width) / 2), 0));
            // The holder's own top inset is part of its height, so the card inside it still gets
            // exactly the size the flight aimed at. Without this the card lost 12px on handover and
            // visibly shrank the moment it landed.
            java.awt.Insets insets = previewHolder.getInsets();
            previewHolder.setPreferredSize(
                    new Dimension(0, size.height + insets.top + insets.bottom));
            previewHolder.setVisible(true);
        }
        ordersCard.revalidate();
        ordersCard.repaint();
    }

    /**
     * Where the preview sits, so the animation can aim at the exact place the card will end up.
     *
     * <p>Laid out by the column even while hidden, which is why the flight can measure it before
     * anything has been shown.
     */
    public javax.swing.JPanel getPreviewHolder() {
        return previewHolder;
    }

    /** The width the preview can use: the column minus the holder's own side padding. */
    private int columnWidth() {
        int inset = previewHolder == null ? 0
                : previewHolder.getInsets().left + previewHolder.getInsets().right;
        return Math.max(0, ordersCard.getWidth() - inset);
    }

  public Point getPanelItemLocation() {
        Point p = scroll.getLocation();
        return new Point(p.x, p.y - scroll.getViewport().getViewPosition().y);
  }

private void removeScrollPaneBorders() {

    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.setViewportBorder(BorderFactory.createEmptyBorder());
    

    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    

    scroll.setFocusable(false);

    if (scroll.getViewport().getView() instanceof JComponent view) {
        view.setBorder(BorderFactory.createEmptyBorder());
    }
}

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        scroll = new javax.swing.JScrollPane();
        panelItem = new SwingComponents.PanelItem();
        cart1 = new SwingItem.Cart();
        orderPanel1 = new SwingItem.OrderPanel();

        setBackground(new java.awt.Color(255, 255, 255));

        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.setViewportView(panelItem);
    }// </editor-fold>//GEN-END:initComponents
  /**
     * Creates the components. The layout itself is written by hand in {@link #buildLayout()} so the
     * three columns stay responsive; the NetBeans form is no longer the source of truth for it.
     */

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private SwingItem.Cart cart1;
    private SwingItem.OrderPanel orderPanel1;
    private SwingComponents.PanelItem panelItem;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}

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

    /** The big preview of the last item tapped. Null until the layout is built. */
    private Forms.ItemPreview itemPreview;

    private final JLabel emptyProducts = new JLabel(
            "<html><div style='text-align:center;'>No items on this terminal yet.<br>"
            + "Add them to your Hub catalogue and they appear here.</div></html>");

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

        // The left column is two cards: the tapped item at the top, where its photo can be seen at a
        // useful size, and the order list underneath. The list used to have the whole column, which
        // left a tap with no confirmation beyond a 150px tile changing border.
        JPanel leftColumn = new JPanel(new BorderLayout(0, 12));
        leftColumn.setOpaque(false);
        leftColumn.setPreferredSize(new Dimension(300, 0));

        itemPreview = new ItemPreview(this::addPreviewedToOrder);
        leftColumn.add(itemPreview, BorderLayout.NORTH);

        JPanel ordersCard = Theme.card();
        ordersCard.setLayout(new BorderLayout());
        ordersCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        orderPanel1.setOpaque(false);
        ordersCard.add(orderPanel1, BorderLayout.CENTER);
        leftColumn.add(ordersCard, BorderLayout.CENTER);

        JPanel productsCard = Theme.card();
        productsCard.setLayout(new BorderLayout(0, 10));
        productsCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        JPanel productsHeader = new JPanel(new BorderLayout());
        productsHeader.setOpaque(false);
        productsHeader.add(Theme.sectionLabel("Products"), BorderLayout.WEST);
        productsHeader.add(Theme.muted("Tap an item to add it to the order", 11), BorderLayout.EAST);
        productsCard.add(productsHeader, BorderLayout.NORTH);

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

        cart1.setPreferredSize(new Dimension(330, 0));
        cart1.setMinimumSize(new Dimension(320, 0));

        add(leftColumn, BorderLayout.WEST);
        add(productsCard, BorderLayout.CENTER);
        add(cart1, BorderLayout.EAST);
        revalidate();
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
        Item item = new Item();
        item.setData(data);
        item.setCartReference(cartReference); // Use the embedded cart

     // Set the click consumer for selection animation
        item.setOnItemClick(product -> {
            setSelected(item);
            if (itemPreview != null) {
                itemPreview.showProduct(data);
            }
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

    /**
     * Adds the item shown in the preview to the order.
     *
     * <p>Delegates to the tile's own action so there is one add-to-cart path. A second implementation
     * here would be a second set of stock and price rules to keep in step.
     */
    private void addPreviewedToOrder(Product product) {
        for (Component component : panelItem.getComponents()) {
            if (component instanceof Item item && product.equals(item.getData())) {
                item.performAddToCart();
                setSelected(item);
                return;
            }
        }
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
     * The cart panel, so a caller can aim an animation at where the item is going.
     *
     * <p>Not a styling detail: the fly-to-cart animation used to end wherever the default target
     * happened to be, which was the top-left corner of the window.
     */
    public SwingItem.Cart getCartPanel() {
        return cart1;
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

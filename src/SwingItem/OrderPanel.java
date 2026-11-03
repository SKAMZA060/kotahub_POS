/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package SwingItem;


import Swing.PanelRound;
import api.HubApiClient;
import api.HubSession;
import api.HubTillOrder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import raven.toast.Notifications;
import ui.Theme;
import utils.OrderQr;

/**
 *
 * @author Kamogelo
 */
public class OrderPanel extends PanelRound {

    private static final Logger LOGGER = Logger.getLogger(OrderPanel.class.getName());

    private javax.swing.JPanel ordersContainer;
    private final List<OrderLists> currentOrders = new ArrayList<>();
    private final Set<Long> clearingOrderIds = new HashSet<>();
    private HubApiClient hubClient;
    private String accessToken;
    private JButton cmdScanClear;
    private java.awt.CardLayout cards;
    private javax.swing.JPanel listHolder;

    /** Shown while there is nothing to clear, so an empty list reads as "nothing waiting". */
    private final javax.swing.JLabel emptyHint = new javax.swing.JLabel(
            "<html><div style='text-align:center;'>No open orders.<br>"
            + "Completed orders appear here.</div></html>");

    public OrderPanel() {
        initComponents();
        removeScrollPaneBorders();
        initializeOrdersContainer();
    }

    private void initializeOrdersContainer() {
        // Create a container panel for orders
        ordersContainer = new javax.swing.JPanel();
        ordersContainer.setLayout(new javax.swing.BoxLayout(ordersContainer, javax.swing.BoxLayout.Y_AXIS));
        ordersContainer.setBackground(new java.awt.Color(255, 255, 255));
        ordersContainer.setOpaque(false);
        
        scroll.setViewportView(ordersContainer);
    }

    private void refreshEmptyHint() {
        if (listHolder == null) {
            return;
        }
        cards.show(listHolder, currentOrders.isEmpty() ? "empty" : "list");
        listHolder.revalidate();
        listHolder.repaint();
    }

    public void addOrderToScrollPane(OrderLists orderPanel) {
        if (currentOrders.stream().anyMatch(
                existing -> existing.getOrderNumber().equals(orderPanel.getOrderNumber()))) {
            return;
        }
        currentOrders.add(orderPanel);
        
        // Wrap orderPanel in a JPanel with FlowLayout centered
        javax.swing.JPanel wrapper = new javax.swing.JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.CENTER, 0, 0));
        wrapper.setOpaque(false);

        // Set preferred size for orderPanel to control width
        orderPanel.setMaximumSize(new java.awt.Dimension(230, Integer.MAX_VALUE));
        orderPanel.setPreferredSize(new java.awt.Dimension(230, orderPanel.getPreferredSize().height));
        
        // Set the parent reference for removal
        orderPanel.setParentOrderPanel(this);
        
        wrapper.add(orderPanel);
        
        // Add the wrapper to ordersContainer
        ordersContainer.add(wrapper);
        
        // Add vertical spacing after each order
        ordersContainer.add(javax.swing.Box.createVerticalStrut(10));
        
        // Refresh the display
        ordersContainer.revalidate();
        ordersContainer.repaint();
        refreshEmptyHint();

        // Scroll to bottom to show newest order
        SwingUtilities.invokeLater(() -> {
            scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
        });
        
    }

    /** Loads persisted, uncleared orders when the licensed till session starts. */
    public void initializeRuntime(HubApiClient client, HubSession session) {
        this.hubClient = client;
        this.accessToken = session.getAccessToken();
        new SwingWorker<List<HubTillOrder>, Void>() {
            @Override
            protected List<HubTillOrder> doInBackground() throws Exception {
                return hubClient.getOpenOrders(accessToken, 200);
            }

            @Override
            protected void done() {
                try {
                    List<HubTillOrder> orders = get();
                    // The endpoint is newest-first; add oldest-first so the newest order appears
                    // at the bottom, consistent with orders placed during this till session.
                    for (int i = orders.size() - 1; i >= 0; i--) {
                        HubTillOrder order = orders.get(i);
                        if (order.id != null) {
                            addOrderToScrollPane(toOrderList(order));
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showWarning("Could not load open orders from Hub.");
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    LOGGER.log(Level.WARNING, "Could not load open orders from Hub", cause);
                    showWarning("Could not load open orders from Hub: " + cause.getMessage());
                }
            }
        }.execute();
    }

    private static OrderLists toOrderList(HubTillOrder order) {
        String status = Boolean.TRUE.equals(order.refunded) ? "Refunded"
                : order.orderState == null || order.orderState.isBlank()
                        ? (order.paymentMethod == null ? "Recorded" : order.paymentMethod)
                        : order.orderState;
        String time = order.timestamp == null ? "" : order.timestamp.replace('T', ' ');
        return new OrderLists(String.valueOf(order.id), "Hub order", time, status,
                order.itemCount == null ? 0 : order.itemCount);
    }

    // Method to clear all orders. Each stays visible unless Hub confirms its durable clear.
    public void clearAllOrders() {
        int result = JOptionPane.showConfirmDialog(
            this, 
            "Are you sure you want to clear all orders from Hub?",
            "Clear Orders", 
            JOptionPane.YES_NO_OPTION
        );

        if (result == JOptionPane.YES_OPTION) {
            for (OrderLists order : new ArrayList<>(currentOrders)) {
                clearByReference(order.getOrderNumber());
            }
        }
    }

    // Get current orders count (optional utility method)
    public int getOrdersCount() {
        return currentOrders.size();
    }

    /** Called by a manual row click. The order stays visible unless Hub confirms the clear. */
    public void requestManualClear(OrderLists order) {
        int answer = JOptionPane.showConfirmDialog(this,
                "Clear order #" + order.getOrderNumber() + " from the Hub order list?",
                "Clear order", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.YES_OPTION) {
            clearByReference(order.getOrderNumber());
        }
    }

    /**
     * Clears whatever order a scanned code refers to.
     *
     * <p>This is the counter's shortcut: the customer hands back the receipt, the gun reads the
     * order code printed at the top, and the order leaves the list without anyone hunting for the
     * right row. The row is removed only after Hub has persisted the clear.
     *
     * <p>A payment link is refused rather than treated as an order code. Charging and clearing must
     * never be the same scan, or a customer could clear somebody else's order with their own
     * receipt.
     */
    public void clearByScannedCode(String scanned) {
        if (scanned == null || scanned.isBlank()) {
            showWarning("Nothing was scanned.");
            return;
        }
        if (OrderQr.isPaymentLink(scanned)) {
            showWarning("That is a payment code, not an order code. Scan the code at the top of the receipt.");
            return;
        }
        String reference = OrderQr.decode(scanned);
        if (reference == null) {
            showWarning("That code is not a Kotahub order code.");
            return;
        }
        clearByReference(reference);
    }

    private void clearByReference(String reference) {
        final long saleId;
        try {
            saleId = Long.parseLong(reference);
            if (saleId <= 0) {
                throw new NumberFormatException("not positive");
            }
        } catch (NumberFormatException e) {
            showWarning("This order has not synced to Hub yet, so it cannot be cleared there.");
            return;
        }
        if (hubClient == null || accessToken == null) {
            showWarning("The Hub session is not ready. The order was not cleared.");
            return;
        }
        if (!clearingOrderIds.add(saleId)) {
            return;
        }

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                hubClient.clearSale(accessToken, saleId);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    OrderLists order = currentOrders.stream()
                            .filter(item -> item.getOrderNumber().equals(String.valueOf(saleId)))
                            .findFirst()
                            .orElse(null);
                    if (order != null) {
                        removeClearedOrder(order);
                    }
                    showSuccess("Order #" + saleId + " cleared in Hub.");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showWarning("Could not confirm the clear in Hub. The order remains on the list.");
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    LOGGER.log(Level.WARNING, "Could not clear order " + saleId + " in Hub", cause);
                    showWarning("Could not clear order #" + saleId + " in Hub: " + cause.getMessage());
                } finally {
                    clearingOrderIds.remove(saleId);
                }
            }
        }.execute();
    }

    private void removeClearedOrder(OrderLists orderToRemove) {
        currentOrders.remove(orderToRemove);
        for (java.awt.Component comp : ordersContainer.getComponents()) {
            if (comp instanceof javax.swing.JPanel wrapper) {
                boolean containsOrder = false;
                for (java.awt.Component innerComp : wrapper.getComponents()) {
                    if (innerComp == orderToRemove) {
                        containsOrder = true;
                        break;
                    }
                }
                if (!containsOrder) {
                    continue;
                }

                int index = ordersContainer.getComponentZOrder(wrapper);
                ordersContainer.remove(wrapper);
                if (index >= 0 && index < ordersContainer.getComponentCount()
                        && ordersContainer.getComponent(index) instanceof javax.swing.Box.Filler) {
                    ordersContainer.remove(index);
                }
                ordersContainer.revalidate();
                ordersContainer.repaint();
                refreshEmptyHint();
                return;
            }
        }
    }

    private void showSuccess(String message) {
        Notifications.getInstance().show(Notifications.Type.SUCCESS,
                Notifications.Location.TOP_CENTER, message);
    }

    private void showWarning(String message) {
        Notifications.getInstance().show(Notifications.Type.WARNING,
                Notifications.Location.TOP_CENTER, message);
    }
    
    /**
     * Asks for a scan, then clears the matching order.
     *
     * <p>The input dialog is used on purpose: a scanner gun types into whatever has focus, so the
     * field has to be the only thing that can receive the keystrokes. A background listener would
     * also catch a barcode read at the till, and that one is for a product, not an order.
     */
    private void cmdScanClearActionPerformed(java.awt.event.ActionEvent evt) {
        String scanned = JOptionPane.showInputDialog(this,
                "Scan the order code from the top of the receipt, then press Enter.",
                "Clear order by scan", JOptionPane.QUESTION_MESSAGE);
        if (scanned == null) {
            return;
        }
        clearByScannedCode(scanned);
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
    
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        scroll = new javax.swing.JScrollPane();
        jLabel1 = Theme.sectionLabel("Orders");
        cmdScanClear = new JButton("Scan to clear");

        setBackground(Theme.CARD);
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        setLayout(new BorderLayout(0, 10));

        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);

        cmdScanClear.setFont(Theme.strong(12));
        cmdScanClear.putClientProperty(com.formdev.flatlaf.FlatClientProperties.STYLE,
                "background:#FFFFFF; foreground:#221D1A; borderColor:#E4DED8;"
                        + " hoverBackground:#F3EEE9; focusWidth:0; arc:10;");
        cmdScanClear.setPreferredSize(new Dimension(0, 38));
        cmdScanClear.addActionListener(evt -> cmdScanClearActionPerformed(evt));

        emptyHint.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        emptyHint.setForeground(Theme.MUTED);
        emptyHint.setFont(Theme.body(12));
        JPanel emptyState = new JPanel(new java.awt.GridBagLayout());
        emptyState.setOpaque(false);
        emptyState.add(emptyHint);

        cards = new java.awt.CardLayout();
        listHolder = new JPanel(cards);
        listHolder.setOpaque(false);
        listHolder.add(scroll, "list");
        listHolder.add(emptyState, "empty");

        add(jLabel1, BorderLayout.NORTH);
        add(listHolder, BorderLayout.CENTER);
        add(cmdScanClear, BorderLayout.SOUTH);
        refreshEmptyHint();
    }// </editor-fold>//GEN-END:initComponents

    /** The order list layout is written by hand so the scan button stays pinned under the list. */
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel jLabel1;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}

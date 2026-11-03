/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package SwingItem;


import Swing.PanelRound;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import raven.toast.Notifications;
import utils.OrderQr;

/**
 *
 * @author Kamogelo
 */
public class OrderPanel extends PanelRound {

    private javax.swing.JPanel ordersContainer;
    private final List<OrderLists> currentOrders = new ArrayList<>();
    private Swing.Button cmdScanClear;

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

    public void addOrderToScrollPane(OrderLists orderPanel) {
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

        // Scroll to bottom to show newest order
        SwingUtilities.invokeLater(() -> {
            scroll.getVerticalScrollBar().setValue(scroll.getVerticalScrollBar().getMaximum());
        });
        
    }

    // Method to clear all orders
    public void clearAllOrders() {
        int result = JOptionPane.showConfirmDialog(
            this, 
            "Are you sure you want to clear all orders?", 
            "Clear Orders", 
            JOptionPane.YES_NO_OPTION
        );
        
        if (result == JOptionPane.YES_OPTION) {
            // Clear the container
            ordersContainer.removeAll();
            ordersContainer.revalidate();
            ordersContainer.repaint();
            
            // Clear the current orders data list
            currentOrders.clear();
            
            // Show success message
            JOptionPane.showMessageDialog(this, "Orders cleared successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    // Get current orders count (optional utility method)
    public int getOrdersCount() {
        return currentOrders.size();
    }

    // Method to remove a specific order
    public void removeOrder(OrderLists orderToRemove) {
        removeOrder(orderToRemove.getOrderNumber());
    }

    // Method to remove a specific order by order number
    public void removeOrder(String orderNumber) {
        currentOrders.removeIf(order -> order.getOrderNumber().equals(orderNumber));
    }

    /**
     * Clears whatever order a scanned code refers to.
     *
     * <p>This is the counter's shortcut: the customer hands back the receipt, the gun reads the
     * order code printed at the top, and the order leaves the list without anyone hunting for the
     * right row. Clearing is a display action - the sale itself is already recorded in the Hub, so
     * nothing here can lose money.
     *
     * <p>A payment link is refused rather than treated as an order code. Charging and clearing must
     * never be the same scan, or a customer could clear somebody else's order with their own
     * receipt.
     *
     * @return a message describing what happened, for the caller to show
     */
    public synchronized String clearByScannedCode(String scanned) {
        if (scanned == null || scanned.isBlank()) {
            return "Nothing was scanned.";
        }
        if (OrderQr.isPaymentLink(scanned)) {
            return "That is a payment code, not an order code. Scan the code at the top of the receipt.";
        }
        String reference = OrderQr.decode(scanned);
        if (reference == null) {
            return "That code is not a Kotahub order code.";
        }
        for (OrderLists order : new ArrayList<>(currentOrders)) {
            if (order.getOrderNumber().equalsIgnoreCase(reference)) {
                removeOrderFromUI(order);
                currentOrders.remove(order);
                return "Order #" + reference + " cleared.";
            }
        }
        return "No open order matches #" + reference + ".";
    }
    
    // Remove order from UI only (without database update)
    public void removeOrderFromUI(OrderLists orderToRemove) {
        // Find the wrapper containing this order and remove it
        for (java.awt.Component comp : ordersContainer.getComponents()) {
            if (comp instanceof javax.swing.JPanel wrapper) {
                for (java.awt.Component innerComp : wrapper.getComponents()) {
                    if (innerComp == orderToRemove) {
                        // Remove the wrapper and its spacing
                        ordersContainer.remove(wrapper);
                        
                        // Also remove the spacing component that follows
                        int index = -1;
                        java.awt.Component[] components = ordersContainer.getComponents();
                        for (int i = 0; i < components.length; i++) {
                            if (components[i] == wrapper) {
                                index = i;
                                break;
                            }
                        }
                        
                        if (index != -1 && index < components.length - 1) {
                            java.awt.Component nextComp = components[index + 1];
                            if (nextComp instanceof javax.swing.Box.Filler) {
                                ordersContainer.remove(nextComp);
                            }
                        }
                        
                        ordersContainer.revalidate();
                        ordersContainer.repaint();
                        return;
                    }
                }
            }
        }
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
        String message = clearByScannedCode(scanned);
        boolean cleared = message.startsWith("Order #");
        Notifications.getInstance().show(
                cleared ? Notifications.Type.SUCCESS : Notifications.Type.WARNING,
                Notifications.Location.TOP_CENTER,
                message);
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

        jPanel1 = new javax.swing.JPanel();
        scroll = new javax.swing.JScrollPane();
        jLabel1 = new javax.swing.JLabel();
        cmdScanClear = new Swing.Button();

        jPanel1.setBackground(new java.awt.Color(255, 255, 255));

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(scroll, javax.swing.GroupLayout.Alignment.TRAILING, javax.swing.GroupLayout.PREFERRED_SIZE, 256, javax.swing.GroupLayout.PREFERRED_SIZE)
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(jPanel1Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 192, Short.MAX_VALUE)
                .addContainerGap())
        );

        jLabel1.setFont(new java.awt.Font("Impact", 0, 18)); // NOI18N
        jLabel1.setForeground(new java.awt.Color(255, 51, 0));
        jLabel1.setText("Orders");

        cmdScanClear.setBackground(new java.awt.Color(255, 51, 0));
        cmdScanClear.setForeground(new java.awt.Color(255, 255, 255));
        cmdScanClear.setText("Scan to Clear");
        cmdScanClear.setFont(new java.awt.Font("Impact", 0, 13)); // NOI18N
        cmdScanClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmdScanClearActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(cmdScanClear, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, 265, Short.MAX_VALUE)))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1, javax.swing.GroupLayout.PREFERRED_SIZE, 29, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jPanel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdScanClear, javax.swing.GroupLayout.PREFERRED_SIZE, 30, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents


    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JLabel jLabel1;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}

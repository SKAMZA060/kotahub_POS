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
import java.awt.Component;
import java.awt.Point;
import java.sql.SQLException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JComponent;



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
  
     
    public PoSMain(HubApiClient client, HubSession session,
            SaleSubmissionService saleSubmissionService) {
        initComponents();
        scroll.setVerticalScrollBar(new ScrollBar());
         removeScrollPaneBorders();
         cart1.initializeRuntime(client, session, saleSubmissionService);
         cart1.setOrderPanel(orderPanel1);
         orderPanel1.initializeRuntime(client, session);
      this.cartReference = cart1;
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
           // Also trigger the animation in the main POS class
            if (onItemClick != null) {
                onItemClick.accept(product);
            }
        });
       
        panelItem.add(item);
        panelItem.repaint();
        panelItem.revalidate();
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

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        cmd = new javax.swing.JPanel();
        panelRound1 = new Swing.PanelRound();
        jSeparator1 = new javax.swing.JSeparator();
        txtDescription = new javax.swing.JTextPane();
        scroll = new javax.swing.JScrollPane();
        panelItem = new SwingComponents.PanelItem();
        cart1 = new SwingItem.Cart();
        orderPanel1 = new SwingItem.OrderPanel();

        setBackground(new java.awt.Color(255, 255, 255));

        cmd.setBackground(new java.awt.Color(255, 255, 255));

        txtDescription.setBorder(null);
        txtDescription.setFont(new java.awt.Font("sansserif", 1, 14)); // NOI18N
        txtDescription.setForeground(new java.awt.Color(178, 178, 178));
        txtDescription.setFocusable(false);

        javax.swing.GroupLayout panelRound1Layout = new javax.swing.GroupLayout(panelRound1);
        panelRound1.setLayout(panelRound1Layout);
        panelRound1Layout.setHorizontalGroup(
            panelRound1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelRound1Layout.createSequentialGroup()
                .addComponent(txtDescription, javax.swing.GroupLayout.PREFERRED_SIZE, 280, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE))
            .addGroup(panelRound1Layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jSeparator1)
                .addContainerGap())
        );
        panelRound1Layout.setVerticalGroup(
            panelRound1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelRound1Layout.createSequentialGroup()
                .addGap(253, 253, 253)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(94, 94, 94)
                .addComponent(txtDescription, javax.swing.GroupLayout.PREFERRED_SIZE, 142, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.setViewportView(panelItem);

        javax.swing.GroupLayout cmdLayout = new javax.swing.GroupLayout(cmd);
        cmd.setLayout(cmdLayout);
        cmdLayout.setHorizontalGroup(
            cmdLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(cmdLayout.createSequentialGroup()
                .addGroup(cmdLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(panelRound1, javax.swing.GroupLayout.PREFERRED_SIZE, 274, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(cmdLayout.createSequentialGroup()
                        .addContainerGap()
                        .addComponent(orderPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 507, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cart1, javax.swing.GroupLayout.PREFERRED_SIZE, 250, javax.swing.GroupLayout.PREFERRED_SIZE))
        );
        cmdLayout.setVerticalGroup(
            cmdLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(cmdLayout.createSequentialGroup()
                .addGroup(cmdLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scroll)
                    .addComponent(cart1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(cmdLayout.createSequentialGroup()
                        .addComponent(panelRound1, javax.swing.GroupLayout.PREFERRED_SIZE, 275, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(orderPanel1, javax.swing.GroupLayout.PREFERRED_SIZE, 336, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(cmd, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(cmd, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
  /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private SwingItem.Cart cart1;
    private javax.swing.JPanel cmd;
    private javax.swing.JSeparator jSeparator1;
    private SwingItem.OrderPanel orderPanel1;
    private SwingComponents.PanelItem panelItem;
    private Swing.PanelRound panelRound1;
    private javax.swing.JScrollPane scroll;
    private javax.swing.JTextPane txtDescription;
    // End of variables declaration//GEN-END:variables
}

/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package SwingItem;

import Models.CartItem;
import Models.Product;
import api.ProductImageProvider;
import Swing.PanelRound;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.DecimalFormat;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;

/**
 *
 * @author Kamogelo
 */
public class Item extends PanelRound {
    
    private Cart cartReference;
    private Product data;
    private boolean selected;
    private Consumer<Product> onItemClick;

    public Item(Consumer<Product> onItemClick) {
        initComponents();
        this.onItemClick = onItemClick;
        setupButtonAction();
        setupMouseListener();
    }

    public Item() {
        initComponents();
        setupButtonAction();
        setupMouseListener(); 
    }

    private void setupButtonAction() {
        cmdAddCart.addActionListener(e -> {
            if (data != null) {
                // Check if product can be made before adding to cart
                if (data.canBeMade(1)) {
                    Cart cart = getCartReference();
                    if (cart != null) {
                        cart.addItemToCart(data, 1);
                    }
                }
                
                // Trigger selection logic if provided
                if (onItemClick != null) {
                    onItemClick.accept(data);
                }
            }
        });
    }

   private void setupMouseListener() {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evt) {
                if (SwingUtilities.isLeftMouseButton(evt)) {
                    // Left click - selection animation
                    if (onItemClick != null && data != null) {
                        onItemClick.accept(data);
                    }
                } else if (SwingUtilities.isRightMouseButton(evt)) {
                    // Right click - decrease quantity
                    if (data != null && cartReference != null) {
                        decreaseCartQuantity();
                    }
                }
            }
        });
    }
    private void decreaseCartQuantity() {
        int currentQty = getCurrentQuantityInCart();
        if (currentQty > 1) {
  
            cartReference.updateItemQuantity(data, currentQty - 1);
        } else if (currentQty == 1) {
        
            cartReference.removeItemFromCart(data);
        }
    }

    private int getCurrentQuantityInCart() {
        if (data != null && cartReference != null) {
            for (CartItem item : cartReference.getCartItems()) {
                if (item.getProduct().equals(data)) {
                    return item.getQuantity();
                }
            }
        }
        return 0;
    }

    public void setOnItemClick(Consumer<Product> onItemClick) {
        this.onItemClick = onItemClick;
    }

    public Product getData() {   
        return data;
    }
    
    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }
    
    public void setData(Product data) {
        this.data = data;
        // No stand-in photo. A hardcoded kota image was drawn for every item that had none, so eggs,
        // lettuce and ingredients all appeared as the same sandwich - which reads as "the catalogue
        // is full of kotas" rather than "these items have no photo yet". An item with no photo from
        // the server shows a neutral placeholder and nothing else.
        pic.setImage(data.getImage());
        pic.getAccessibleContext().setAccessibleName(data.getProductName() + " product image");
        ProductImageProvider.loadAsync(data, image -> {
            if (this.data == data) {
                pic.setImage(image);
                pic.repaint();
            }
        });
        lbName.setText(data.getProductName());
        lbDescription.setText(data.getProductDescription() == null ? "" : data.getProductDescription());
        lbCategory.setText(data.getProductCategory());
        DecimalFormat df = new DecimalFormat("R#,##0.00");
        lbPrice.setText(df.format(data.getProductPrice()));
    }

    public Swing.Button getAddCartButton() {
        return cmdAddCart;
    }

    /**
     * Runs the tile's own add-to-cart action.
     *
     * <p>Exposed so the preview panel can add an item without duplicating the stock and price rules
     * that live in this button's listener. Does exactly what a tap on the tile's button does.
     */
    public void performAddToCart() {
        cmdAddCart.doClick();
    }
    
    public void setCartReference(Cart cart) {
        this.cartReference = cart;
    }
    
    private Cart getCartReference() {
        return cartReference;
    } 
    
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        lbCategory = new javax.swing.JLabel();
        lbDescription = new javax.swing.JLabel();
        lbPrice = new javax.swing.JLabel();
        lbName = new javax.swing.JLabel();
        pic = new SwingComponents.PictureBox();
        cmdAddCart = new Swing.Button();

        lbCategory.setFont(new java.awt.Font("Segoe UI Black", 1, 14)); // NOI18N
        lbCategory.setForeground(new java.awt.Color(255, 51, 0));
        lbCategory.setText("Product Category");

        lbDescription.setFont(new java.awt.Font("Segoe UI Black", 1, 8)); // NOI18N
        lbDescription.setForeground(new java.awt.Color(255, 51, 0));
        lbDescription.setText("Description");

        lbPrice.setFont(new java.awt.Font("Segoe UI Black", 1, 12)); // NOI18N
        lbPrice.setForeground(new java.awt.Color(255, 51, 0));
        lbPrice.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        lbPrice.setText("R0.00");

        lbName.setFont(new java.awt.Font("Segoe UI Black", 1, 12)); // NOI18N
        lbName.setForeground(new java.awt.Color(255, 51, 0));
        lbName.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        lbName.setText("product Name");

        // No design-time photo: whatever Hub sends is the only image this tile ever shows.

        cmdAddCart.setBackground(new java.awt.Color(51, 0, 0));
        cmdAddCart.setForeground(new java.awt.Color(255, 102, 51));
        cmdAddCart.setIcon(new javax.swing.ImageIcon(getClass().getResource("/icons/shopping_cart_24dp_EA3323_FILL1_wght400_GRAD0_opsz24.png"))); // NOI18N
        cmdAddCart.setText("Add to cart");
        cmdAddCart.setEffectColor(new java.awt.Color(255, 0, 0));
        cmdAddCart.setFont(new java.awt.Font("Impact", 0, 12)); // NOI18N

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(lbDescription, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(pic, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(lbCategory, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(lbName, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addComponent(lbPrice, javax.swing.GroupLayout.PREFERRED_SIZE, 56, javax.swing.GroupLayout.PREFERRED_SIZE))
                    .addComponent(cmdAddCart, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(lbCategory)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(pic, javax.swing.GroupLayout.PREFERRED_SIZE, 191, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(lbName, javax.swing.GroupLayout.PREFERRED_SIZE, 17, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(lbPrice))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbDescription)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdAddCart, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );
    }// </editor-fold>//GEN-END:initComponents
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    // Variables declaration - do not modify//GEN-BEGIN:variables
    private Swing.Button cmdAddCart;
    private javax.swing.JLabel lbCategory;
    private javax.swing.JLabel lbDescription;
    private javax.swing.JLabel lbName;
    private javax.swing.JLabel lbPrice;
    private SwingComponents.PictureBox pic;
    // End of variables declaration//GEN-END:variables
  @Override
    public void paint(Graphics grphcs) {
        Graphics2D g2 = (Graphics2D) grphcs.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(242, 242, 242));
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
        if (selected) {
            g2.setColor(new Color(94, 156, 255));
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 20, 20);
        }
        g2.dispose();
        super.paint(grphcs);
    }
}

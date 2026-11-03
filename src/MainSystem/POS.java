/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JPanel.java to edit this template
 */
package MainSystem;

import Forms.PoSMain;
import Models.Product;
import SwingItem.Item;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.util.List;
import javax.swing.SwingUtilities;
import org.jdesktop.animation.timing.Animator;
import org.jdesktop.animation.timing.TimingTargetAdapter;
import org.jdesktop.animation.timing.interpolation.PropertySetter;
import api.HubApiClient;
import api.HubProductRepository;
import api.HubSession;
import api.SaleSubmissionService;
import raven.toast.Notifications;

/**
 *
 * @author Kamogelo
 */
public class POS extends javax.swing.JPanel {
   
    private PoSMain home;
    private Animator animator;
    private Point animatePoint;
    private Product itemSelected;
    private final HubApiClient client;
    private final HubSession session;
    private final HubProductRepository productRepository;
    private final SaleSubmissionService saleSubmissionService;
    private static POS currentInstance;
    public POS(HubApiClient client, HubSession session, SaleSubmissionService saleSubmissionService) {
        this.client = client;
        this.session = session;
        this.productRepository = new HubProductRepository(client);
        this.saleSubmissionService = saleSubmissionService;
        initComponents();
  
        initializeAnimation();
         currentInstance = this;
        SwingUtilities.invokeLater(() -> {
            addData();
        });
    }
    
     
    // Static method to refresh POS from anywhere
    public static void refreshPOSProducts() {
        if (currentInstance != null) {
            currentInstance.refreshProducts();
        }
    }
    
    
    // Instance method to refresh products
    public void refreshProducts() {
        SwingUtilities.invokeLater(() -> {
            addData();
        });
    }
    
    private void initializeAnimation(){
        animator = PropertySetter.createAnimator(500, mainPanel, "imageLocation", animatePoint, mainPanel.getTargetLocation());
        animator.addTarget(new PropertySetter(mainPanel, "imageSize", new Dimension(180, 120), mainPanel.getTargetSize()));
        animator.addTarget(new TimingTargetAdapter() {
            @Override
            public void end() {
                mainPanel.setImageOld(null);
            }
        });
        animator.setResolution(0);
        animator.setAcceleration(.5f);
        animator.setDeceleration(.5f);
        
        home = new PoSMain(client, session, saleSubmissionService);
        home.setOnItemClick(this::handleItemClick); 
        
        mainPanel.setLayout(new BorderLayout());
        mainPanel.add(home);
    }

    private void handleItemClick(Product product) {
        Component itemComponent = findComponentForProduct(product);
        if (itemComponent != null) {
            if (itemSelected != null) {
                mainPanel.setImageOld(itemSelected.getImage());
            }
            if (itemSelected != product) {
                if (!animator.isRunning()) {
                    itemSelected = product;
                    animatePoint = getLocationOf(itemComponent);
                    mainPanel.setImage(product.getImage());
                    mainPanel.setImageLocation(animatePoint);
                    mainPanel.setImageSize(new Dimension(180, 120));
                    mainPanel.repaint();
                
                  //  home.setSelected(itemComponent);
                    animator.start();
                }
            }
        }
    }

 private void addData() {
        home.getPanelItem().removeAll();
        new javax.swing.SwingWorker<List<Product>, Void>() {
            @Override
            protected List<Product> doInBackground() throws Exception {
                return productRepository.getProducts(session.getAccessToken(), true);
            }

            @Override
            protected void done() {
                try {
                    for (Product product : get()) {
                        home.addItem(product);
                    }
                    home.revalidate();
                    home.repaint();
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    Notifications.getInstance().show(
                            Notifications.Type.ERROR,
                            Notifications.Location.TOP_CENTER,
                            "Could not load the Hub catalogue: " + cause.getMessage());
                }
            }
        }.execute();
    }
  
    private Component findComponentForProduct(Product product) {
        for (Component comp : home.getPanelItem().getComponents()) {
            if (comp instanceof Item item) {
                if (item.getData().equals(product)) {
                    return comp;
                }
            }
        }
        return null;
    }
    
private Point getLocationOf(Component com) {
        Point p = home.getPanelItemLocation();
        int x = p.x;
        int y = p.y;
        int itemX = com.getX();
        int itemY = com.getY();
        int left = 10;
        int top = 35;
        return new Point(x + itemX + left, y + itemY + top);
}

    public void cleanup() {
        saleSubmissionService.close();
        currentInstance = null;
    }
    
    
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        bg = new javax.swing.JPanel();
        mainPanel = new SwingComponents.MainPanel();
        header1 = new Forms.Header();

        bg.setBackground(new java.awt.Color(255, 255, 255));

        javax.swing.GroupLayout mainPanelLayout = new javax.swing.GroupLayout(mainPanel);
        mainPanel.setLayout(mainPanelLayout);
        mainPanelLayout.setHorizontalGroup(
            mainPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 0, Short.MAX_VALUE)
        );
        mainPanelLayout.setVerticalGroup(
            mainPanelLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 476, Short.MAX_VALUE)
        );

        javax.swing.GroupLayout bgLayout = new javax.swing.GroupLayout(bg);
        bg.setLayout(bgLayout);
        bgLayout.setHorizontalGroup(
            bgLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(mainPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(header1, javax.swing.GroupLayout.DEFAULT_SIZE, 1101, Short.MAX_VALUE)
        );
        bgLayout.setVerticalGroup(
            bgLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, bgLayout.createSequentialGroup()
                .addComponent(header1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addGap(0, 0, Short.MAX_VALUE)
                .addComponent(mainPanel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
        );

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(bg, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(bg, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
    }// </editor-fold>//GEN-END:initComponents
     /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel bg;
    private Forms.Header header1;
    private SwingComponents.MainPanel mainPanel;
    // End of variables declaration//GEN-END:variables
}

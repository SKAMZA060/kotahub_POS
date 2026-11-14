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
import api.HubApiException;
import api.HubProduct;
import api.HubProductRepository;
import api.HubSession;
import api.SaleSubmissionService;
import raven.toast.Notifications;
import ui.Theme;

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

    /** Re-checked while the till is open; a lapsed licence must lock it, not wait for a restart. */
    private static final long LICENCE_CHECK_SECONDS = 300;

    private final Runnable signOffRequest;
    private final java.util.concurrent.ScheduledExecutorService licenceWatch =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "licence-watch");
                thread.setDaemon(true);
                return thread;
            });
    private java.awt.CardLayout rootCards;
    private javax.swing.JPanel rootPanel;
    private javax.swing.JLabel lockMessage;
    private boolean locked;

    public POS(HubApiClient client, HubSession session, SaleSubmissionService saleSubmissionService) {
        this(client, session, saleSubmissionService, () -> { });
    }

    public POS(HubApiClient client, HubSession session, SaleSubmissionService saleSubmissionService,
            Runnable signOffRequest) {
        this.client = client;
        this.session = session;
        this.signOffRequest = signOffRequest;
        this.productRepository = new HubProductRepository(client);
        this.saleSubmissionService = saleSubmissionService;
        initComponents();
        installLicenceLock();

        initializeAnimation();
         currentInstance = this;
        SwingUtilities.invokeLater(() -> {
            addData();
        });
        startLicenceWatch();
    }

    /**
     * Wraps the terminal in a card so a licence failure can cover it without destroying it.
     *
     * <p>The order on the counter, the open-order list and the outbox all stay alive underneath:
     * renewing the licence returns the cashier to exactly the screen they left.
     */
    private void installLicenceLock() {
        removeAll();
        setLayout(new java.awt.BorderLayout());
        rootCards = new java.awt.CardLayout();
        rootPanel = new javax.swing.JPanel(rootCards);
        rootPanel.add(bg, "till");
        rootPanel.add(buildLockCard(), "locked");
        add(rootPanel, java.awt.BorderLayout.CENTER);
    }

    private javax.swing.JPanel buildLockCard() {
        javax.swing.JPanel card = Theme.card();
        card.setLayout(new java.awt.GridBagLayout());
        javax.swing.JPanel stack = new javax.swing.JPanel();
        stack.setOpaque(false);
        stack.setLayout(new javax.swing.BoxLayout(stack, javax.swing.BoxLayout.Y_AXIS));

        javax.swing.JLabel title = Theme.title("Licence inactive", 22f);
        title.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        lockMessage = new javax.swing.JLabel();
        lockMessage.setFont(Theme.body(13));
        lockMessage.setForeground(Theme.MUTED);
        lockMessage.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        lockMessage.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);

        javax.swing.JButton retry = Theme.primary("Check licence again");
        retry.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        retry.addActionListener(e -> retryLicence());
        javax.swing.JButton signOff = Theme.secondary("Use a different licence");
        signOff.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        signOff.addActionListener(e -> signOffRequest.run());

        stack.add(title);
        stack.add(javax.swing.Box.createRigidArea(new Dimension(0, 8)));
        stack.add(lockMessage);
        stack.add(javax.swing.Box.createRigidArea(new Dimension(0, 18)));
        stack.add(retry);
        stack.add(javax.swing.Box.createRigidArea(new Dimension(0, 8)));
        stack.add(signOff);
        card.add(stack);
        return card;
    }

    private void startLicenceWatch() {
        licenceWatch.scheduleWithFixedDelay(this::checkLicenceQuietly,
                LICENCE_CHECK_SECONDS, LICENCE_CHECK_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
    }

    private void checkLicenceQuietly() {
        if (locked) {
            return;
        }
        try {
            client.verifyLicense(session.getLicenseKey());
        } catch (api.HubApiException e) {
            if (e.getStatusCode() == 401 || e.getStatusCode() == 403) {
                SwingUtilities.invokeLater(() -> lock(e.getMessage()));
            }
            // Any other failure is transport: the outbox keeps working and the next check retries.
        }
    }

    /** Covers the till, keeping every piece of its state, until the licence checks out again. */
    private void lock(String reason) {
        if (locked) {
            return;
        }
        locked = true;
        lockMessage.setText("<html><div style='text-align:center;width:380px'>"
                + "This terminal's licence is no longer active, so selling is paused.<br><br>"
                + "Your open orders and the order on the counter are safe. Renew in Hub, then check "
                + "again to continue where you left off."
                + (reason == null || reason.isBlank() ? "" : "<br><br><i>" + reason + "</i>")
                + "</div></html>");
        rootCards.show(rootPanel, "locked");
        raven.toast.Notifications.getInstance().show(raven.toast.Notifications.Type.WARNING,
                raven.toast.Notifications.Location.TOP_CENTER,
                "Licence is no longer active. Selling is paused.");
    }

    private void retryLicence() {
        new javax.swing.SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() {
                try {
                    client.verifyLicense(session.getLicenseKey());
                    return true;
                } catch (api.HubApiException e) {
                    return false;
                }
            }

            @Override
            protected void done() {
                try {
                    if (Boolean.TRUE.equals(get())) {
                        locked = false;
                        rootCards.show(rootPanel, "till");
                        raven.toast.Notifications.getInstance().show(
                                raven.toast.Notifications.Type.SUCCESS,
                                raven.toast.Notifications.Location.TOP_CENTER,
                                "Licence active again. Carrying on where you left off.");
                    } else {
                        raven.toast.Notifications.getInstance().show(
                                raven.toast.Notifications.Type.ERROR,
                                raven.toast.Notifications.Location.TOP_CENTER,
                                "The licence is still not active in Hub.");
                    }
                } catch (Exception e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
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
    
    /**
     * Runs the item from the tapped tile to the cart.
     *
     * <p>Built per click rather than once: a PropertySetter captures its end value when it is
     * created, so an animator made at startup always flew to wherever the target happened to be
     * then - the top-left corner of the window - no matter where the cart later sat.
     */
    private void startFlyAnimation(Product product, Dimension landed) {
        animator = PropertySetter.createAnimator(500, mainPanel, "imageLocation",
                animatePoint, mainPanel.getTargetLocation());
        animator.addTarget(new PropertySetter(mainPanel, "imageSize",
                new Dimension(180, 120), mainPanel.getTargetSize()));
        animator.addTarget(new TimingTargetAdapter() {
            @Override
            public void end() {
                // The item has landed and stays, so the handover goes to the column's own preview
                // card. That card is the same size in the same place as the one that just flew, so
                // the swap is invisible - and because it is a real member of the column, the order
                // list below is pushed down instead of being painted over.
                home.showItemPreview(product.getImage(), product.getProductName(),
                        String.format("R%.2f", product.getProductPrice()), landed);
                mainPanel.setImage(null);
                mainPanel.repaint();
            }
        });
        animator.setResolution(0);
        animator.setAcceleration(.5f);
        animator.setDeceleration(.5f);
        animator.start();
    }

    private void initializeAnimation(){
        header1.configure(session.getShopProfile());
        header1.onSignOff(signOffRequest);
        header1.onSettings(this::openSettings);
        home = new PoSMain(client, session, saleSubmissionService);
        home.setOnItemClick(this::handleItemClick);
        // A barcode the cached catalogue does not have is still worth one exact, shop-scoped ask:
        // the item may have been added at the Hub since the last refresh.
        home.configureFinder(this::lookUpBarcode);
        
        mainPanel.setLayout(new BorderLayout());
        mainPanel.add(home);
    }

    /**
     * Opens the till settings over the counter.
     *
     * <p>Modal on purpose: printing is being changed, and a sale completing mid-change would print
     * one slip with the old setting and one with the new.
     */
    private void openSettings() {
        java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
        Forms.SettingsDialog dialog = new Forms.SettingsDialog(
                owner, session.getShopProfile() == null ? null : session.getShopProfile().shopName);
        dialog.setVisible(true);
        if (dialog.wasSaved()) {
            // Next receipt picks the change up; nothing else has to be re-read.
            Notifications.getInstance().show(Notifications.Type.SUCCESS,
                    Notifications.Location.TOP_CENTER, "Till settings saved.");
            home.focusFinder();
        }
    }

    private void handleItemClick(Product product) {
        Component itemComponent = findComponentForProduct(product);
        if (itemComponent != null) {
            if (itemSelected != product) {
                if (animator == null || !animator.isRunning()) {
                    itemSelected = product;
                    animatePoint = getLocationOf(itemComponent);
                    if (product.getImage() == null) {
                        // Nothing to carry. A tile with no photo must not start an animation that
                        // paints an empty rectangle over the screen.
                        return;
                    }
                    // The flying thing is a preview card, so it carries the caption with it.
                    mainPanel.setImage(product.getImage());
                    mainPanel.setCaption(product.getProductName(),
                            String.format("R%.2f", product.getProductPrice()));
                    mainPanel.setImageLocation(animatePoint);
                    mainPanel.setImageSize(new Dimension(180, 120));
                    // Aimed after the photo is known: the card takes that photo's shape, so the
                    // target cannot be worked out before the item is chosen.
                    Dimension landed = aimAtItemStage(product);
                    mainPanel.repaint();
                    startFlyAnimation(product, landed);
                }
            }
        }
    }

    /**
     * Aims the flight at the item stage: the left column, where the selected item is shown large.
     *
     * <p>Measured from the live component rather than fixed numbers, so the card lands in the column
     * at any window size instead of drifting to the window corner. The card's own shape comes from
     * the photo, so the whole item is visible; the height is capped so the order list underneath
     * keeps enough room to be usable rather than being pushed off the bottom of the column.
     */
    private Dimension aimAtItemStage(Product product) {
        if (home == null || home.getOrdersCard() == null || home.getPreviewHolder() == null) {
            return mainPanel.getTargetSize();
        }
        java.awt.Component column = home.getOrdersCard();
        if (column.getWidth() <= 0 || column.getHeight() <= 0) {
            return mainPanel.getTargetSize();
        }
        Point origin = SwingUtilities.convertPoint(column, 0, 0, mainPanel);
        java.awt.Insets holder = home.getPreviewHolder().getInsets();

        // The orders need room of their own: the column is the item first and the orders second, so
        // the preview is capped rather than allowed to squeeze the list out of the column.
        int ordersHeight = 200;
        int maxWidth = Math.max(120, column.getWidth() - holder.left - holder.right);
        int maxHeight = Math.max(120,
                column.getHeight() - holder.top - holder.bottom - ordersHeight);
        Dimension card = mainPanel.landedSizeFor(product.getImage(), maxWidth, maxHeight);

        // Centred, so a card narrower than the column sits in the middle instead of hugging a side.
        // The same centring is applied when the column's own preview takes over, so the handover
        // does not shift the card sideways.
        int x = origin.x + holder.left + Math.max(0, (maxWidth - card.width) / 2);
        mainPanel.setTargetLocation(new Point(x, origin.y + holder.top));
        mainPanel.setTargetSize(card);
        return card;
    }

    /**
     * Asks the Hub for one barcode.
     *
     * <p>Returns null for anything that is not a hit, including a 404, because "the shop does not sell
     * this" is a normal answer that the scan line shows as a message. Only an unexpected failure is
     * worth interrupting the cashier for, and even then the sale itself is unaffected.
     */
    private Product lookUpBarcode(String barcode) {
        try {
            HubProduct found = productRepository.getByBarcode(session.getAccessToken(), barcode);
            if (found == null) {
                return null;
            }
            Product product = new Product();
            product.setProductId(found.id == null ? 0 : found.id.intValue());
            product.setProductName(found.productName == null ? "" : found.productName);
            product.setProductPrice(found.unitPrice == null ? 0d : found.unitPrice);
            product.setProductCategory(found.category == null ? "" : found.category);
            product.setBarcode(found.barcode);
            product.setPrepared(found.prepared);
            home.addToCatalogue(product);
            home.addItem(product);
            return product;
        } catch (HubApiException e) {
            if (e.getStatusCode() != 404) {
                Notifications.getInstance().show(
                        Notifications.Type.WARNING,
                        Notifications.Location.TOP_CENTER,
                        "Could not check that barcode: " + e.getMessage());
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

 private void addData() {
        // Clears the grid and the finder's list in one step, so a refresh cannot leave the finder
        // matching products that no longer have a tile.
        home.beginCatalogueLoad();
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
                    home.refreshEmptyState();
                    // The gun types into whatever has focus, so the pointer starts here rather than
                    // wherever the last click left it.
                    home.focusFinder();
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    Notifications.getInstance().show(
                            Notifications.Type.ERROR,
                            Notifications.Location.TOP_CENTER,
                            "Could not load the Hub catalogue: " + cause.getMessage());
                    home.refreshEmptyState();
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
        licenceWatch.shutdownNow();
        saleSubmissionService.close();
        currentInstance = null;
    }
    
    
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        bg = new javax.swing.JPanel();
        mainPanel = new SwingComponents.MainPanel();
        header1 = new Forms.Header();

        bg.setBackground(Theme.SURFACE);
        bg.setLayout(new java.awt.BorderLayout());
        bg.add(header1, java.awt.BorderLayout.NORTH);
        bg.add(mainPanel, java.awt.BorderLayout.CENTER);

        setLayout(new java.awt.BorderLayout());
        add(bg, java.awt.BorderLayout.CENTER);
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

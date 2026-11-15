package SwingItem;

import Models.CartItem;
import Models.Product;
import api.HubApiClient;
import api.HubApiException;
import api.HubPaymentCapabilities;
import api.HubSaleRequest;
import api.HubSession;
import api.HubShopProfile;
import api.SaleSubmissionService;
import ui.PaymentDialog;
import utils.OrderQr;
import utils.ReceiptPrinter;
import com.formdev.flatlaf.FlatClientProperties;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.text.DecimalFormat;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Box;
import javax.swing.SwingWorker;
import ui.Theme;
import raven.toast.Notifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Objects;
import java.util.Optional;

/**
 * Production-ready Cart component handling shopping cart operations
 */
public class Cart extends JPanel {
    private static final Logger logger = LoggerFactory.getLogger(Cart.class);
    
    // Constants
    private static final String PAYMENT_CASH = "CASH";
    private static final DecimalFormat CURRENCY_FORMAT = new DecimalFormat("R#,##0.00");
    
    // Dependencies
    private final Models.Cart cartModel;
    private SaleSubmissionService saleSubmissionService;
    private HubApiClient hubClient;
    private String accessToken;
    private HubShopProfile shopProfile;
    private OrderPanel orderPanelInstance;
    /**
     * Gateway behind each payment button, aligned to the buttons' order.
     *
     * <p>Kept beside the buttons rather than inside them because the buttons hold only text: index 0
     * is always cash, so it is always null here.
     */
    private final java.util.List<HubPaymentCapabilities.Provider> paymentProviders =
            new java.util.ArrayList<>();

    /**
     * One button per method the shop can actually take, side by side.
     *
     * <p>This was a drop-down. A cashier serving a queue picks the method once per sale, and a list
     * that has to be opened to see whether a card is even possible hid the answer. The row shows
     * every option at once, in the order the shop will reach for them.
     */
    private final JPanel paymentRow = new JPanel(new java.awt.GridLayout(1, 0, 8, 0));
    private final javax.swing.ButtonGroup paymentGroup = new javax.swing.ButtonGroup();
    private final java.util.List<javax.swing.JToggleButton> paymentButtons =
            new java.util.ArrayList<>();
    private boolean processingTransaction;
    private HubSaleRequest unresolvedSaleRequest;
    
    public Cart() {
        initComponents();
        
        this.cartModel = new Models.Cart();
        
        initializeUI();
        initializePaymentMethods();
        setupEventHandlers();
        
        // The customer field takes focus at start-up: it is the first thing a cashier types, and it
        // keeps the focus ring off the scan button.
        javax.swing.SwingUtilities.invokeLater(cmdCustomer::requestFocusInWindow);

        logger.info("Cart component initialized successfully");
    }

    private void initializeUI() {
        Theme.styleField(cmdCustomer);
        setupCartUI();
    }

    private void setupEventHandlers() {
        cmdPay.addActionListener(e -> processTransaction());
    }

    public void setOrderPanel(OrderPanel orderPanel) {
        this.orderPanelInstance = Objects.requireNonNull(orderPanel, "OrderPanel cannot be null");
    }

    private void setupCartUI() {
        panelRound2.setLayout(new BoxLayout(panelRound2, BoxLayout.Y_AXIS));
        scroll.setViewportView(panelRound2);
        scroll.setBorder(null);
        scroll.setViewportBorder(null);
    }

    public void addItemToCart(Product product, int quantity) {
        if (processingTransaction) {
            return;
        }
        Objects.requireNonNull(product, "Product cannot be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        
        cartModel.addItem(product, quantity);
        updateTotal();
        refreshCartDisplay();
        persistDraft();
        logger.debug("Added {} units of product {} to cart", quantity, product.getProductName());
    }

    public void updateItemQuantity(Product product, int newQuantity) {
        if (processingTransaction) {
            return;
        }
        Objects.requireNonNull(product, "Product cannot be null");
        
        Optional<CartItem> existingItem = cartModel.getItems().stream()
                .filter(item -> item.getProduct().equals(product))
                .findFirst();

        if (existingItem.isPresent()) {
            if (newQuantity <= 0) {
                removeItemFromCart(product);
            } else {
                existingItem.get().setQuantity(newQuantity);
                updateTotal();
                refreshCartDisplay();
                persistDraft();
                logger.debug("Updated quantity for product {} to {}", product.getProductName(), newQuantity);
            }
        }
    }

    public void removeItemFromCart(Product product) {
        if (processingTransaction) {
            return;
        }
        Objects.requireNonNull(product, "Product cannot be null");
        Optional<CartItem> existing = cartModel.getItems().stream()
                .filter(item -> item.getProduct().equals(product))
                .findFirst();
        if (existing.isPresent()) {
            cartModel.removeItem(product, existing.get().getQuantity());
            updateTotal();
            refreshCartDisplay();
            persistDraft();
            logger.debug("Removed product {} from cart", product.getProductName());
        }
    }

    public List<CartItem> getCartItems() {
        return List.copyOf(cartModel.getItems()); // Return defensive copy
    }

    private void refreshCartDisplay() {
        panelRound2.removeAll();

        for (CartItem cartItem : cartModel.getItems()) {
            CartItems uiItem = new CartItems();
            uiItem.setProductData(cartItem.getProduct(), cartItem.getQuantity());
            panelRound2.add(uiItem);

            // Add spacing between items
            panelRound2.add(Box.createRigidArea(new Dimension(0, 5)));
        }

        panelRound2.revalidate();
        panelRound2.repaint();
    }

    private void updateTotal() {
        double total = cartModel.getTotalPrice();
        lbTotal.setText(CURRENCY_FORMAT.format(total));
    }

    public double getTotal() {
        return cartModel.getTotalPrice();
    }

    public void clearCart() {
        if (processingTransaction) {
            return;
        }
        int itemCount = cartModel.getItems().size();
        cartModel.clear();
        lbTotal.setText("R0.00");
        refreshCartDisplay();
        api.CartDraftStore.clear();
        logger.debug("Cleared cart containing {} items", itemCount);
    }

    private void processTransaction() {
        if (processingTransaction || !validateTransactionPrerequisites()) {
            return;
        }
        processingTransaction = true;
        cmdPay.setEnabled(false);
        submitSale();
    }

    private boolean validateTransactionPrerequisites() {
        if (getCustomerName().isEmpty()) {
            showWarningNotification("Please enter customer name.");
            return false;
        }

        if (cartModel.getItems().isEmpty()) {
            showWarningNotification("Cart is empty");
            return false;
        }

        return true;
    }

    private void submitSale() {
        if (saleSubmissionService == null) {
            finishProcessing();
            showErrorNotification("The Hub session is not ready. Restart Kotahub and validate the licence.");
            return;
        }
        if (unresolvedSaleRequest == null) {
            unresolvedSaleRequest = HubSaleRequest.fromCart(
                    cartModel.getItems(), cartModel.getTotalPrice(), getPaymentMethod());
        }
        HubSaleRequest sale = unresolvedSaleRequest;
        Models.Cart receiptCart = copyCart();
        String customerName = getCustomerName();
        HubPaymentCapabilities.Provider provider = selectedProvider();
        String paymentMethod = provider == null ? PAYMENT_CASH : provider.label();
        int itemCount = cartModel.getItems().stream().mapToInt(CartItem::getQuantity).sum();

        new SwingWorker<SaleSubmissionService.Result, Void>() {
            @Override
            protected SaleSubmissionService.Result doInBackground() throws Exception {
                return saleSubmissionService.submit(sale);
            }

            @Override
            protected void done() {
                try {
                    SaleSubmissionService.Result result = get();
                    boolean queued = result.getStatus() == SaleSubmissionService.Status.QUEUED;
                    String reference = queued
                            ? sale.requestId.substring(0, 8).toUpperCase(java.util.Locale.ROOT)
                            : String.valueOf(result.getSale().id);
                    unresolvedSaleRequest = null;

                    // A gateway payment needs the Hub to already hold the sale: it reads the amount
                    // from that record rather than trusting this client.
                    PaymentDialog.Result payment = provider == null ? null
                            : takeGatewayPayment(provider, sale.requestId, queued);

                    if (payment != null && !payment.isPaid()) {
                        // The sale is recorded but nobody has paid. The cart is cleared because
                        // retrying would submit the same basket as a second sale; the order stays
                        // in the list marked unpaid, and no receipt is printed that would claim
                        // money was received.
                        clearCartAfterSubmission();
                        addOrderToUI(reference, customerName, getCurrentTime(),
                                "Unpaid - " + (payment.reason == null ? "not paid" : payment.reason),
                                itemCount);
                        showErrorNotification("Sale recorded, but the payment did not go through: "
                                + (payment.reason == null ? "cancelled" : payment.reason)
                                + ". Order " + reference + " is unpaid.");
                        return;
                    }

                    String status = payment != null
                            ? "Paid - " + paymentMethod
                            : (queued ? "Pending Hub sync" : "Recorded");
                    addOrderToUI(reference, customerName, getCurrentTime(), status, itemCount);
                    clearCartAfterSubmission();
                    if (!queued) {
                        applyHubPrices(receiptCart, result.getSale());
                    }
                    printReceipt(receiptCart, reference, customerName, paymentMethod,
                            queued, queued ? null : result.getSale().totalAmount,
                            payment == null ? null : payment.paymentLink);
                    if (payment != null) {
                        showSuccessNotification(paymentMethod + " payment received. Reference: "
                                + reference);
                    } else if (queued) {
                        showWarningNotification("Sale saved on this terminal and pending Hub sync. "
                                + saleSubmissionService.pendingCount() + " sale(s) awaiting connection.");
                    } else {
                        showSuccessNotification("Sale recorded by Hub. Reference: " + reference);
                    }
                } catch (Exception exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    logger.error("Hub sale submission failed", cause);
                    if (cause instanceof api.HubApiException apiException && !apiException.isRetryable()) {
                        unresolvedSaleRequest = null;
                    }
                    showErrorNotification("Sale was not accepted by Hub: " + cause.getMessage()
                            + ". The cart has been kept so you can retry.");
                } finally {
                    finishProcessing();
                }
            }
        }.execute();
    }

    private Models.Cart copyCart() {
        Models.Cart copy = new Models.Cart();
        for (CartItem item : cartModel.getItems()) {
            Product source = item.getProduct();
            Product receiptProduct = new Product(source.getProductId(), source.getProductName(),
                    source.getProductPrice(), source.getProductDescription(),
                    source.getProductCategory(), source.getImage());
            receiptProduct.setBarcode(source.getBarcode());
            receiptProduct.setImageUrl(source.getImageUrl());
            copy.addItem(receiptProduct, item.getQuantity());
        }
        return copy;
    }

    private void applyHubPrices(Models.Cart receiptCart, api.HubSaleResponse response) {
        if (response.items == null) {
            return;
        }
        for (CartItem receiptItem : receiptCart.getItems()) {
            response.items.stream()
                    .filter(item -> item.productId != null
                            && item.productId == (long) receiptItem.getProduct().getProductId()
                            && item.priceAtSale != null)
                    .findFirst()
                    .ifPresent(item -> receiptItem.getProduct().setProductPrice(item.priceAtSale));
        }
    }

    private void clearCartAfterSubmission() {
        cartModel.clear();
        lbTotal.setText("R0.00");
        refreshCartDisplay();
        cmdCustomer.setText("");
        // The sale is Hub's now: keeping the draft would offer it as a duplicate order tomorrow.
        api.CartDraftStore.clear();
    }

    /** Writes the order in progress, so a lapse or a crash cannot lose a half-rung-up sale. */
    private void persistDraft() {
        if (processingTransaction) {
            return;
        }
        List<api.CartDraftStore.Line> lines = cartModel.getItems().stream()
                .map(item -> new api.CartDraftStore.Line(
                        item.getProduct().getProductId(),
                        item.getProduct().getProductName(),
                        item.getProduct().getProductPrice(),
                        item.getQuantity(),
                        item.getProduct().getBarcode()))
                .toList();
        api.CartDraftStore.save(cmdCustomer == null ? "" : cmdCustomer.getText(), lines);
    }

    /** Restores whatever was on the counter when this terminal last stopped. */
    private void restoreDraft() {
        api.CartDraftStore.Draft draft = api.CartDraftStore.load();
        if (draft.isEmpty()) {
            return;
        }
        for (api.CartDraftStore.Line line : draft.lines()) {
            Product product = new Product();
            product.setProductId((int) line.productId());
            product.setProductName(line.productName());
            product.setProductPrice(line.unitPrice());
            product.setBarcode(line.barcode());
            cartModel.addItem(product, line.quantity());
        }
        if (draft.customerName() != null && !draft.customerName().isBlank()) {
            cmdCustomer.setText(draft.customerName());
        }
        updateTotal();
        refreshCartDisplay();
        Notifications.getInstance().show(Notifications.Type.INFO,
                Notifications.Location.TOP_CENTER,
                "Restored the order that was on the counter.");
    }

    private void finishProcessing() {
        processingTransaction = false;
        cmdPay.setEnabled(true);
    }

    /**
     * Runs the gateway payment for a sale Hub has already recorded.
     *
     * <p>Never returns null: every path that cannot charge reports why, so the caller records the
     * order as unpaid instead of printing a receipt that implies the customer paid.
     */
    private PaymentDialog.Result takeGatewayPayment(HubPaymentCapabilities.Provider provider,
            String saleRequestId, boolean queued) {
        if (queued) {
            // Nothing on the Hub to attach a payment to yet, and charging against a sale that only
            // exists on this terminal would leave the two disagreeing about what was collected.
            return PaymentDialog.Result.notPaid(provider.id,
                    "the sale has not reached the Hub yet, so " + provider.label()
                            + " could not be charged");
        }
        if (hubClient == null || accessToken == null) {
            return PaymentDialog.Result.notPaid(provider.id,
                    "the Hub session is not ready, so no payment could be taken");
        }
        return PaymentDialog.collect(
                javax.swing.SwingUtilities.getWindowAncestor(this) instanceof java.awt.Frame frame
                        ? frame : null,
                hubClient, accessToken, saleRequestId, provider.id, provider.label());
    }

    private void printReceipt(Models.Cart receiptCart, String reference, String customerName,
            String paymentMethod, boolean pendingSync, Double totalAmount, String paymentLink) {
        new Thread(() -> {
            try {
                // Two different codes: the order code a scanner gun reads to clear this order, and
                // the gateway link that only exists when money moved through a gateway.
                ReceiptPrinter receiptPrinter = new ReceiptPrinter(receiptCart, reference, shopProfile,
                        customerName, paymentMethod, pendingSync, totalAmount,
                        OrderQr.encode(reference), paymentLink);
                receiptPrinter.printReceipt();
            } catch (Exception e) {
                logger.warn("Receipt printing failed", e);
                showWarningNotification("Receipt printing failed.");
            }
        }, "kotahub-receipt-print").start();
    }

    public void initializeRuntime(HubApiClient client, HubSession session,
            SaleSubmissionService saleSubmissionService) {
        this.hubClient = client;
        this.accessToken = session.getAccessToken();
        this.shopProfile = session.getShopProfile();
        this.saleSubmissionService = saleSubmissionService;
        removeScrollPaneBorders();
        initializePaymentMethods();
        restoreDraft();
        logger.info("Kotahub terminal runtime initialized for {}", shopProfile.shopName);
    }

    public String getCustomerName() {
        return cmdCustomer.getText().trim();
    }

    public void setCustomerName(String name) {
        cmdCustomer.setText(Objects.requireNonNull(name, "Customer name cannot be null"));
    }

    /**
     * The payment method as it should be written down.
     *
     * <p>Cash is the plain string; a gateway contributes its display name, which is what belongs on
     * a receipt and in the Hub's payment_method column.
     */
    public String getPaymentMethod() {
        HubPaymentCapabilities.Provider provider = selectedProvider();
        return provider == null ? PAYMENT_CASH : provider.label();
    }

    /**
     * The gateway behind the selected payment method, or null when the operator records the payment
     * by hand.
     *
     * <p>Cash is the till's default and needs no gateway. Every other entry in the list was put
     * there because the Hub said this shop is configured to charge through it.
     */
    private HubPaymentCapabilities.Provider selectedProvider() {
        for (int index = 0; index < paymentButtons.size(); index++) {
            if (paymentButtons.get(index).isSelected()) {
                return index < paymentProviders.size() ? paymentProviders.get(index) : null;
            }
        }
        return null;
    }

    private String getCurrentTime() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(new java.util.Date());
    }

    private void removeScrollPaneBorders() {
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setFocusable(false);

        if (scroll.getViewport().getView() instanceof JComponent) {
            JComponent view = (JComponent) scroll.getViewport().getView();
            view.setBorder(BorderFactory.createEmptyBorder());
        }
    }

    /**
     * Rebuilds the payment list from what the Hub says this shop can actually do.
     *
     * <p>Cash is always first because it always works. Gateway methods appear only when the Hub
     * reports an integrated provider with a stored key - offering a button that would fail is worse
     * than not offering it, and the cashier cannot tell the difference until the customer is waiting.
     */
    private void initializePaymentMethods() {
        String previous = getPaymentMethod();

        paymentRow.removeAll();
        paymentGroup.clearSelection();
        paymentButtons.clear();
        paymentProviders.clear();

        // Cash is always first and always present: it needs no credential, so the till can always
        // trade even when the Hub is unreachable.
        addPaymentButton("Cash", null);

        if (hubClient != null && accessToken != null) {
            try {
                HubPaymentCapabilities capabilities =
                        hubClient.getPaymentCapabilities(accessToken, "DESKTOP");
                for (HubPaymentCapabilities.Provider provider : capabilities.chargeable()) {
                    addPaymentButton(provider.shortLabel(), provider);
                }
                if (!capabilities.canCharge()) {
                    logger.info("Gateway payments unavailable for this shop: {}", capabilities.reason);
                }
            } catch (HubApiException e) {
                // Cash still works, so a Hub hiccup must not block the till from trading.
                logger.warn("Could not load payment methods from Hub", e);
            }
        }

        selectPaymentMethod(previous);
        paymentRow.revalidate();
        paymentRow.repaint();
    }

    /** Adds one method to the row and keeps the three parallel lists aligned. */
    private void addPaymentButton(String label, HubPaymentCapabilities.Provider provider) {
        javax.swing.JToggleButton button = new javax.swing.JToggleButton(label);
        // 12pt with almost no side padding: three methods have to share about 270px, and the default
        // FlatLaf margins clipped "SnapScan" to "SnapSc...".
        button.setFont(Theme.body(12));
        button.setFocusPainted(false);
        button.setMargin(new java.awt.Insets(0, 0, 0, 0));
        button.setPreferredSize(new Dimension(0, 38));
        // FlatLaf draws a selected toggle in the accent colour, so the chosen method is legible at a
        // glance rather than needing the label read.
        button.putClientProperty(FlatClientProperties.STYLE,
                "arc:10;margin:0,6,0,6;selectedBackground:#E2622B;selectedForeground:#FFFFFF;");

        paymentGroup.add(button);
        paymentButtons.add(button);
        paymentProviders.add(provider);
        paymentRow.add(button);
    }

    /**
     * Restores the method that was selected before the list changed.
     *
     * <p>Falls back to cash, which every shop has, so the row is never left with nothing selected.
     */
    private void selectPaymentMethod(String value) {
        for (int index = 0; index < paymentButtons.size(); index++) {
            HubPaymentCapabilities.Provider provider = paymentProviders.get(index);
            String label = provider == null ? PAYMENT_CASH : provider.label();
            if (label.equals(value)) {
                paymentButtons.get(index).setSelected(true);
                return;
            }
        }
        if (!paymentButtons.isEmpty()) {
            paymentButtons.get(0).setSelected(true);
        }
    }

    private void addOrderToUI(String orderNumber, String customerName,
                            String time, String status, int itemCount) {
        if (orderPanelInstance != null) {
            OrderLists orderPanel = new OrderLists(orderNumber, customerName, time, status, itemCount);
            orderPanelInstance.addOrderToScrollPane(orderPanel);
        } else {
            logger.warn("OrderPanel reference is null! Call setOrderPanel() first.");
        }
    }

    // Helper methods for notifications
    private void showSuccessNotification(String message) {
        javax.swing.SwingUtilities.invokeLater(() -> 
            Notifications.getInstance().show(
                Notifications.Type.SUCCESS,
                Notifications.Location.TOP_CENTER,
                message
            )
        );
    }

    private void showErrorNotification(String message) {
        javax.swing.SwingUtilities.invokeLater(() -> 
            Notifications.getInstance().show(
                Notifications.Type.ERROR,
                Notifications.Location.TOP_CENTER,
                message
            )
        );
    }

    private void showWarningNotification(String message) {
        javax.swing.SwingUtilities.invokeLater(() -> 
            Notifications.getInstance().show(
                Notifications.Type.WARNING,
                Notifications.Location.TOP_CENTER,
                message
            )
        );
    }

    /**
     * Auto-generated form initialization - keep this as is
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        cmdCustomer = new JTextField();
        scroll = new javax.swing.JScrollPane();
        panelRound2 = new Swing.PanelRound();
        cmdPay = Theme.primary("Process transaction");
        cmdClear = Theme.secondary("Clear");
        lbTotal = new javax.swing.JLabel("R0.00");

        setBackground(Theme.CARD);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));
        setLayout(new BorderLayout(0, 12));

        cmdCustomer.setFont(Theme.body(13));
        cmdCustomer.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Customer name (optional)");

        panelRound2.setBackgroundColor(Theme.CARD);
        panelRound2.setBorderRadius(0);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setViewportView(panelRound2);

        paymentRow.setOpaque(false);

        lbTotal.setFont(Theme.strong(24));
        lbTotal.setForeground(Theme.INK);

        cmdPay.setPreferredSize(new Dimension(0, 44));
        cmdClear.addActionListener(evt -> cmdClearActionPerformed(evt));

        // ---- header: order title + clear, then the customer field
        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BorderLayout(8, 8));

        JPanel headerRow = new JPanel(new BorderLayout());
        headerRow.setOpaque(false);
        headerRow.add(Theme.sectionLabel("Current order"), BorderLayout.WEST);
        headerRow.add(cmdClear, BorderLayout.EAST);

        header.add(headerRow, BorderLayout.NORTH);
        header.add(cmdCustomer, BorderLayout.SOUTH);

        // ---- footer: total, payment method, then the one primary action
        JPanel summary = new JPanel();
        summary.setOpaque(false);
        summary.setLayout(new javax.swing.BoxLayout(summary, javax.swing.BoxLayout.Y_AXIS));

        JPanel totalRow = new JPanel(new BorderLayout());
        totalRow.setOpaque(false);
        totalRow.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 0, 8, 0)));
        JLabel totalCaption = Theme.muted("Total", 13);
        totalRow.add(totalCaption, BorderLayout.WEST);
        totalRow.add(lbTotal, BorderLayout.EAST);

        summary.add(totalRow);
        summary.add(paymentRow);
        summary.add(Box.createRigidArea(new Dimension(0, 10)));
        summary.add(cmdPay);

        add(header, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(summary, BorderLayout.SOUTH);
    }// </editor-fold>//GEN-END:initComponents

    /**
     * The cart's layout is written by hand: the generated form pushed the total, the payment method
     * and the pay button past the bottom edge of a 250px column, which is why the till looked clipped.
     */
    private void cmdCustomerActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmdCustomerActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_cmdCustomerActionPerformed

    private void cmdClearActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_cmdClearActionPerformed
        // TODO add your handling code here:
        clearCart();
    }//GEN-LAST:event_cmdClearActionPerformed

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private JButton cmdClear;
    private JTextField cmdCustomer;
    private JButton cmdPay;
    private javax.swing.JLabel lbTotal;
    private Swing.PanelRound panelRound2;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}

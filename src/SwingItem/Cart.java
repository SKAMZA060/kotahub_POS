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
import java.awt.Color;
import java.awt.Dimension;
import java.text.DecimalFormat;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Box;
import javax.swing.SwingWorker;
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
     * Gateway behind each payment method, aligned to the combo's indices.
     *
     * <p>Kept beside the list rather than inside it because the combo holds Strings: a NetBeans
     * save regenerates {@code cmdPaymentMethod} as {@code JComboBox<String>}, which would silently
     * break a combo that stored provider objects. Index 0 is always cash, so it is always null here.
     */
    private final java.util.List<HubPaymentCapabilities.Provider> paymentProviders =
            new java.util.ArrayList<>();
    private boolean processingTransaction;
    private HubSaleRequest unresolvedSaleRequest;
    
    public Cart() {
        initComponents();
        
        this.cartModel = new Models.Cart();
        
        initializeUI();
        initializePaymentMethods();
        setupEventHandlers();
        
        logger.info("Cart component initialized successfully");
    }

    private void initializeUI() {
        cmdCustomer.setHint("Customer name");
        cmdCustomer.setHintColor(new Color(255, 51, 0));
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
        String selected = (String) cmdPaymentMethod.getSelectedItem();
        return selected == null ? PAYMENT_CASH : selected;
    }

    /**
     * The gateway behind the selected payment method, or null when the operator records the payment
     * by hand.
     *
     * <p>Cash is the till's default and needs no gateway. Every other entry in the list was put
     * there because the Hub said this shop is configured to charge through it.
     */
    private HubPaymentCapabilities.Provider selectedProvider() {
        int index = cmdPaymentMethod.getSelectedIndex();
        if (index < 0 || index >= paymentProviders.size()) {
            return null;
        }
        return paymentProviders.get(index);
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
        cmdPaymentMethod.removeAllItems();
        paymentProviders.clear();

        // Cash is index 0 and always present: it always works, so the till can always trade.
        cmdPaymentMethod.addItem(PAYMENT_CASH);
        paymentProviders.add(null);

        if (hubClient == null || accessToken == null) {
            return;
        }
        try {
            HubPaymentCapabilities capabilities =
                    hubClient.getPaymentCapabilities(accessToken, "DESKTOP");
            for (HubPaymentCapabilities.Provider provider : capabilities.chargeable()) {
                cmdPaymentMethod.addItem(provider.label());
                paymentProviders.add(provider);
            }
            if (!capabilities.canCharge()) {
                logger.info("Gateway payments unavailable for this shop: {}", capabilities.reason);
            }
        } catch (HubApiException e) {
            // Cash still works, so a Hub hiccup must not block the till from trading.
            logger.warn("Could not load payment methods from Hub", e);
        }

        int keep = cmdPaymentMethod.getItemCount() - 1;
        for (int index = 1; index <= keep; index++) {
            if (previous != null && previous.equals(cmdPaymentMethod.getItemAt(index))) {
                cmdPaymentMethod.setSelectedIndex(index);
                break;
            }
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
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        jPanel1 = new javax.swing.JPanel();
        jLabel1 = new javax.swing.JLabel();
        cmdCustomer = new Swing.MyTextField();
        jSeparator1 = new javax.swing.JSeparator();
        jLabel2 = new javax.swing.JLabel();
        scroll = new javax.swing.JScrollPane();
        panelRound2 = new Swing.PanelRound();
        jSeparator2 = new javax.swing.JSeparator();
        cmdPaymentMethod = new javax.swing.JComboBox<>();
        cmdPay = new Swing.Button();
        panelRound1 = new Swing.PanelRound();
        jLabel4 = new javax.swing.JLabel();
        lbTotal = new javax.swing.JLabel();
        jLabel3 = new javax.swing.JLabel();
        cmdClear = new Swing.Button();

        javax.swing.GroupLayout jPanel1Layout = new javax.swing.GroupLayout(jPanel1);
        jPanel1.setLayout(jPanel1Layout);
        jPanel1Layout.setHorizontalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 100, Short.MAX_VALUE)
        );
        jPanel1Layout.setVerticalGroup(
            jPanel1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 100, Short.MAX_VALUE)
        );

        setBackground(new java.awt.Color(255, 255, 255));

        jLabel1.setFont(new java.awt.Font("Impact", 0, 18)); // NOI18N
        jLabel1.setForeground(new java.awt.Color(255, 51, 0));
        jLabel1.setIcon(new javax.swing.ImageIcon(getClass().getResource("/icons/contacts_product_25dp_EA3323_FILL0_wght400_GRAD0_opsz24.png"))); // NOI18N
        jLabel1.setText("Customer Information");

        cmdCustomer.setBorder(null);
        cmdCustomer.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmdCustomerActionPerformed(evt);
            }
        });

        jLabel2.setFont(new java.awt.Font("Impact", 0, 18)); // NOI18N
        jLabel2.setForeground(new java.awt.Color(255, 51, 0));
        jLabel2.setIcon(new javax.swing.ImageIcon(getClass().getResource("/icons/order_approve_25dp_EA3323_FILL0_wght400_GRAD0_opsz24.png"))); // NOI18N
        jLabel2.setText("Order Details");

        scroll.setBackground(new java.awt.Color(255, 255, 255));
        scroll.setBorder(null);
        scroll.setForeground(new java.awt.Color(255, 255, 255));

        javax.swing.GroupLayout panelRound2Layout = new javax.swing.GroupLayout(panelRound2);
        panelRound2.setLayout(panelRound2Layout);
        panelRound2Layout.setHorizontalGroup(
            panelRound2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 268, Short.MAX_VALUE)
        );
        panelRound2Layout.setVerticalGroup(
            panelRound2Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGap(0, 337, Short.MAX_VALUE)
        );

        scroll.setViewportView(panelRound2);

        cmdPaymentMethod.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        cmdPaymentMethod.setForeground(new java.awt.Color(255, 51, 0));

        cmdPay.setBackground(new java.awt.Color(255, 0, 0));
        cmdPay.setForeground(new java.awt.Color(255, 255, 255));
        cmdPay.setText("Process Transaction");
        cmdPay.setFont(new java.awt.Font("Impact", 0, 14)); // NOI18N

        jLabel4.setFont(new java.awt.Font("Impact", 0, 14)); // NOI18N
        jLabel4.setForeground(new java.awt.Color(255, 51, 0));
        jLabel4.setText("Total:");

        lbTotal.setFont(new java.awt.Font("Impact", 0, 14)); // NOI18N
        lbTotal.setForeground(new java.awt.Color(255, 51, 0));
        lbTotal.setText("R0.00");

        javax.swing.GroupLayout panelRound1Layout = new javax.swing.GroupLayout(panelRound1);
        panelRound1.setLayout(panelRound1Layout);
        panelRound1Layout.setHorizontalGroup(
            panelRound1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(panelRound1Layout.createSequentialGroup()
                .addComponent(jLabel4, javax.swing.GroupLayout.PREFERRED_SIZE, 142, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lbTotal, javax.swing.GroupLayout.DEFAULT_SIZE, 78, Short.MAX_VALUE)
                .addContainerGap())
        );
        panelRound1Layout.setVerticalGroup(
            panelRound1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, panelRound1Layout.createSequentialGroup()
                .addContainerGap(javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                .addGroup(panelRound1Layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel4)
                    .addComponent(lbTotal))
                .addContainerGap())
        );

        jLabel3.setFont(new java.awt.Font("Impact", 0, 18)); // NOI18N
        jLabel3.setForeground(new java.awt.Color(255, 51, 0));
        jLabel3.setText("Order Summary");

        cmdClear.setBackground(new java.awt.Color(255, 51, 0));
        cmdClear.setForeground(new java.awt.Color(255, 255, 255));
        cmdClear.setText("Clear");
        cmdClear.setEffectColor(new java.awt.Color(0, 0, 0));
        cmdClear.setFont(new java.awt.Font("Impact", 0, 14)); // NOI18N
        cmdClear.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                cmdClearActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(jLabel1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(cmdCustomer, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(jSeparator1)
                    .addComponent(jSeparator2)
                    .addComponent(jLabel3, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(panelRound1, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(cmdPaymentMethod, 0, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                    .addComponent(scroll, javax.swing.GroupLayout.PREFERRED_SIZE, 0, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(cmdPay, javax.swing.GroupLayout.PREFERRED_SIZE, 231, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addGap(0, 0, Short.MAX_VALUE))
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(jLabel2, javax.swing.GroupLayout.PREFERRED_SIZE, 140, javax.swing.GroupLayout.PREFERRED_SIZE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(cmdClear, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(jLabel1)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdCustomer, javax.swing.GroupLayout.PREFERRED_SIZE, 33, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator1, javax.swing.GroupLayout.PREFERRED_SIZE, 10, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(jLabel2)
                    .addComponent(cmdClear, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scroll, javax.swing.GroupLayout.DEFAULT_SIZE, 241, Short.MAX_VALUE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jSeparator2, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(jLabel3)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(panelRound1, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdPaymentMethod, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(cmdPay, javax.swing.GroupLayout.PREFERRED_SIZE, 36, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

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
    private Swing.Button cmdClear;
    private Swing.MyTextField cmdCustomer;
    private Swing.Button cmdPay;
    private javax.swing.JComboBox<String> cmdPaymentMethod;
    private javax.swing.JLabel jLabel1;
    private javax.swing.JLabel jLabel2;
    private javax.swing.JLabel jLabel3;
    private javax.swing.JLabel jLabel4;
    private javax.swing.JPanel jPanel1;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JSeparator jSeparator2;
    private javax.swing.JLabel lbTotal;
    private Swing.PanelRound panelRound1;
    private Swing.PanelRound panelRound2;
    private javax.swing.JScrollPane scroll;
    // End of variables declaration//GEN-END:variables
}

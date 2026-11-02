package api;

import Models.CartItem;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Sale payload matching the existing Hub SaleRequestDTO contract. */
public class HubSaleRequest {
    public Double totalAmount;
    public String paymentMethod;
    public List<Item> items = new ArrayList<>();
    public String requestId;

    /**
     * EAT_IN, TAKEAWAY or DELIVERY. Left null by a retail sale, which is what keeps a spaza's sale
     * exactly as it was before food service existed.
     */
    public String serviceMode;

    /** Required when serviceMode is EAT_IN. Ignored otherwise. */
    public String tableNumber;

    public static HubSaleRequest fromCart(List<CartItem> cartItems, double total, String paymentMethod) {
        HubSaleRequest request = new HubSaleRequest();
        request.totalAmount = total;
        request.paymentMethod = paymentMethod;
        request.requestId = UUID.randomUUID().toString();
        for (CartItem cartItem : cartItems) {
            Item item = new Item();
            item.productId = (long) cartItem.getProduct().getProductId();
            item.productName = cartItem.getProduct().getProductName();
            item.quantity = cartItem.getQuantity();
            item.price = cartItem.getProduct().getProductPrice();
            item.barcode = cartItem.getProduct().getBarcode();
            request.items.add(item);
        }
        return request;
    }

    /** A food-service order: the same sale, plus how it is served. */
    public static HubSaleRequest serviceOrderFromCart(List<CartItem> cartItems, double total,
                                                      String paymentMethod, String serviceMode,
                                                      String tableNumber) {
        HubSaleRequest request = fromCart(cartItems, total, paymentMethod);
        // Blank is sent as null on purpose: the Hub validates the value against a pattern, and an
        // empty string fails it where an absent field means "a plain counter sale".
        request.serviceMode = blankToNull(serviceMode);
        request.tableNumber = blankToNull(tableNumber);
        return request;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public static class Item {
        public Long productId;
        public String productName;
        public Integer quantity;
        public Double price;
        public String barcode;
    }
}

package api;

import java.util.List;

/** Successful server response for a recorded Hub sale. */
public class HubSaleResponse {
    public Long id;
    public Double totalAmount;
    public String paymentMethod;
    public String timestamp;
    public List<Item> items;

    public static class Item {
        public Long productId;
        public String productName;
        public Integer quantity;
        public Double priceAtSale;
        public String barcode;
    }
}

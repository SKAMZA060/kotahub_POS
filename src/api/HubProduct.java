package api;

/**
 * Desktop product payload, as the Hub's ProductDTO reports it.
 *
 * <p>`prepared` is the line between the two kinds of catalogue row: a stocked product is picked off a
 * shelf, a prepared one is a meal the Hub assembles from materials at the moment of sale.
 */
public class HubProduct {
    public Long id;
    public String barcode;
    public String sku;
    public String productName;
    public String brand;
    public String category;
    public Double unitPrice;
    public Integer quantity;
    public Integer reorderLevel;
    public Long ownerId;
    public String imageUrl;

    /**
     * True for a made-to-order meal: no shelf quantity, and its ingredients are deducted by the Hub
     * when it is sold. A till must not treat one as stock.
     */
    public boolean prepared;

    /** Raw storage key for the photo, when the product has one. */
    public String imageKey;
}

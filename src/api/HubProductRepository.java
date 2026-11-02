package api;

import Models.Product;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.Icon;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Maps Hub catalogue DTOs into the existing terminal product model. */
public final class HubProductRepository {
    private static final Logger LOGGER = Logger.getLogger(HubProductRepository.class.getName());
    private final HubApiClient client;

    public HubProductRepository(HubApiClient client) {
        this.client = client;
    }

    public List<Product> getProducts(String token, boolean refresh) throws HubApiException {
        List<HubProduct> hubProducts;
        try {
            hubProducts = client.getProducts(token, refresh);
            try {
                ProductCache.save(hubProducts);
            } catch (IOException e) {
                // Cache failure must not make an otherwise valid online catalogue unavailable.
                LOGGER.log(Level.WARNING, "Could not cache the latest Hub product catalogue", e);
            }
        } catch (HubApiException e) {
            if (!e.isRetryable()) {
                throw e;
            }
            hubProducts = ProductCache.load();
            if (hubProducts.isEmpty()) {
                throw e;
            }
        }

        List<Product> products = new ArrayList<>();
        for (HubProduct source : hubProducts) {
            if (source.id == null || source.productName == null || source.unitPrice == null) {
                continue;
            }
            Product product = new Product(Math.toIntExact(source.id), source.productName,
                    source.unitPrice, source.brand, source.category, (Icon) null);
            product.setBarcode(source.barcode);
            product.setImageUrl(source.imageUrl);
            // Carried through so the UI can label a meal as made-to-order instead of showing it as
            // an out-of-stock shelf item.
            product.setPrepared(source.prepared);
            products.add(product);
        }
        return products;
    }

    public HubProduct getByBarcode(String token, String barcode) throws HubApiException {
        return client.getProductByBarcode(token, barcode);
    }
}

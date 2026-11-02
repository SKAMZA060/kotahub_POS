package api;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import com.google.gson.JsonParseException;

/** Per-user last-known Hub catalogue cache for an already validated terminal session. */
public final class ProductCache {
    private static final Logger LOGGER = Logger.getLogger(ProductCache.class.getName());
    private static final Gson GSON = new Gson();
    private static final Type PRODUCT_LIST_TYPE = new TypeToken<List<HubProduct>>() { }.getType();
    private static final Path FILE = Path.of(System.getProperty("user.home"),
            ".kotahub", "cache", "products.json");

    private ProductCache() {
    }

    public static void save(List<HubProduct> products) throws IOException {
        Files.createDirectories(FILE.getParent());
        Path temporary = FILE.resolveSibling("products.tmp");
        Files.writeString(temporary, GSON.toJson(products), StandardCharsets.UTF_8);
        try {
            Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicMoveUnsupported) {
            Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static List<HubProduct> load() {
        if (!Files.isRegularFile(FILE)) {
            return new ArrayList<>();
        }
        try {
            List<HubProduct> products = GSON.fromJson(
                    Files.readString(FILE, StandardCharsets.UTF_8), PRODUCT_LIST_TYPE);
            return products == null ? new ArrayList<>() : new ArrayList<>(products);
        } catch (IOException | JsonParseException | IllegalStateException e) {
            LOGGER.log(Level.WARNING, "Could not read the cached Hub product catalogue", e);
            return new ArrayList<>();
        }
    }
}

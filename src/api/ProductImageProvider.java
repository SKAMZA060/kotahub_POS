package api;

import Models.Product;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.Icon;
import javax.swing.SwingUtilities;

/** Loads optional Hub product image URLs off the Swing event thread and caches valid images. */
public final class ProductImageProvider {
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final Path CACHE_DIR = Path.of(System.getProperty("user.home"),
            ".kotahub", "cache", "images");
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private ProductImageProvider() {
    }

    public static void loadAsync(Product product, Consumer<Icon> onLoaded) {
        String imageUrl = product.getImageUrl();
        if (imageUrl == null || imageUrl.isBlank()) {
            return;
        }

        final URI uri;
        try {
            uri = URI.create(imageUrl.trim());
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null) {
                return;
            }
        } catch (IllegalArgumentException e) {
            return;
        }

        Path cacheFile;
        try {
            cacheFile = CACHE_DIR.resolve(cacheKey(uri) + ".img");
            if (Files.isRegularFile(cacheFile)) {
                BufferedImage cached = ImageIO.read(cacheFile.toFile());
                if (cached != null) {
                    deliver(product, onLoaded, new ImageIcon(cached));
                    return;
                }
            }
        } catch (Exception ignored) {
            // Invalid or unavailable cache entries are fetched again below.
        }

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(8))
                .header("Accept", "image/*")
                .GET()
                .build();
        Path destination = CACHE_DIR.resolve(cacheKey(uri) + ".img");
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream())
                .thenAccept(response -> {
                    if (response.statusCode() < 200 || response.statusCode() >= 300) {
                        closeQuietly(response.body());
                        return;
                    }
                    try (InputStream input = response.body()) {
                        byte[] bytes = input.readNBytes(MAX_IMAGE_BYTES + 1);
                        if (bytes.length > MAX_IMAGE_BYTES) {
                            return;
                        }
                        BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
                        if (image == null) {
                            return;
                        }
                        Files.createDirectories(CACHE_DIR);
                        Path temporary = destination.resolveSibling(destination.getFileName() + ".tmp");
                        Files.write(temporary, bytes);
                        Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
                        pruneCache();
                        deliver(product, onLoaded, new ImageIcon(image));
                    } catch (IOException ignored) {
                        // Missing images should never block product sales.
                    }
                })
                .exceptionally(error -> null);
    }

    /** How many downloaded photos to keep. Beyond this the oldest are discarded. */
    private static final int MAX_CACHED_IMAGES = 300;

    /**
     * Keeps the on-disk cache bounded.
     *
     * <p>Every replaced photo gets a new object name and therefore a new file, so without this the
     * cache grows for the life of the till. Best-effort: failing to prune must never stop a sale.
     */
    private static void pruneCache() {
        try (var files = Files.list(CACHE_DIR)) {
            var images = files.filter(Files::isRegularFile)
                    .sorted(java.util.Comparator.comparingLong(ProductImageProvider::lastModified)
                            .reversed())
                    .toList();
            for (int i = MAX_CACHED_IMAGES; i < images.size(); i++) {
                Files.deleteIfExists(images.get(i));
            }
        } catch (IOException ignored) {
            // A cache that cannot be pruned is still a working cache.
        }
    }

    private static long lastModified(Path file) {
        try {
            return Files.getLastModifiedTime(file).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }

    private static void deliver(Product product, Consumer<Icon> callback, Icon icon) {
        SwingUtilities.invokeLater(() -> {
            product.setImage(icon);
            if (callback != null) {
                callback.accept(icon);
            }
        });
    }

    /**
     * The name a downloaded photo is cached under.
     *
     * <p>Derived from the object the URL points at, not from the URL itself. Photos are presigned, so
     * the query string carries a fresh signature and expiry on every request: hashing the whole URL
     * produced a different name each time, which meant the cache never hit and the same picture was
     * downloaded again on every launch.
     *
     * <p>Keying on host and path makes the two cases behave correctly - an unchanged photo is reused
     * from disk, and a replaced photo has a new object name and is therefore fetched again.
     */
    static String cacheKey(URI uri) {
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(java.util.Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();
        return hash(host + path);
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static void closeQuietly(InputStream input) {
        try {
            input.close();
        } catch (IOException ignored) {
        }
    }
}

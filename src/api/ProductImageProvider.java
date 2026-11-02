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
            cacheFile = CACHE_DIR.resolve(hash(imageUrl) + ".img");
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
        Path destination = CACHE_DIR.resolve(hash(imageUrl) + ".img");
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
                        deliver(product, onLoaded, new ImageIcon(image));
                    } catch (IOException ignored) {
                        // Missing images should never block product sales.
                    }
                })
                .exceptionally(error -> null);
    }

    private static void deliver(Product product, Consumer<Icon> callback, Icon icon) {
        SwingUtilities.invokeLater(() -> {
            product.setImage(icon);
            if (callback != null) {
                callback.accept(icon);
            }
        });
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

package api;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.time.LocalDateTime;
import java.util.Properties;
import java.util.Set;

/**
 * Remembers which licence key this terminal was activated with.
 *
 * <p>The till is a counter device, not a website: making a cashier retype a 16-character key every
 * morning is how a shop ends up sharing one key on a sticky note. The key is therefore kept on the
 * machine it was activated on, and Hub is still asked whether it is valid on every start - the file
 * proves the terminal was activated here, it never decides access on its own.
 *
 * <p>Access tokens are deliberately not stored: they are short-lived, and a stolen token would grant
 * shop data without the key being re-checked. Only the licence key is kept, in a file readable by
 * the account that runs the till.
 */
public final class LicenceStore {
    private static final String KEY = "licence.key";
    private static final String SHOP = "shop.name";
    private static final String ACTIVATED_AT = "activated.at";

    private LicenceStore() {
    }

    /** Where the key is kept. Override with {@code -Dkotahub.session.file=/path}. */
    public static Path file() {
        String override = System.getProperty("kotahub.session.file");
        if (override != null && !override.isBlank()) {
            return Path.of(override.trim());
        }
        return Path.of(System.getProperty("user.home", "."), ".kotahub", "session.properties");
    }

    /** The key this terminal was last activated with, or null when it has never been activated. */
    public static String loadKey() {
        String key = read().getProperty(KEY);
        return key == null || key.isBlank() ? null : key.trim();
    }

    /** The shop the remembered key belongs to, for an honest message when access lapses. */
    public static String loadShopName() {
        return read().getProperty(SHOP);
    }

    /** Records a successful activation, so the next start needs no typing. */
    public static void save(String licenceKey, String shopName) {
        if (licenceKey == null || licenceKey.isBlank()) {
            return;
        }
        Properties properties = new Properties();
        properties.setProperty(KEY, licenceKey.trim());
        if (shopName != null && !shopName.isBlank()) {
            properties.setProperty(SHOP, shopName.trim());
        }
        properties.setProperty(ACTIVATED_AT, LocalDateTime.now().toString());
        write(properties);
    }

    /** Forgets the activation: a deliberate sign-off, or a key that support has withdrawn. */
    public static void clear() {
        try {
            Files.deleteIfExists(file());
        } catch (IOException ignored) {
            // An unremovable file is not a reason to block the till; it will simply be re-checked.
        }
    }

    private static Properties read() {
        Path path = file();
        if (!Files.isReadable(path)) {
            return new Properties();
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            properties.load(in);
        } catch (IOException | IllegalArgumentException e) {
            // A corrupt file must not stop the terminal: the cashier is asked for the key again.
            return new Properties();
        }
        return properties;
    }

    private static void write(Properties properties) {
        Path path = file();
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            // Written beside the target then moved, so a power cut cannot leave a half-written key
            // that would look like "no licence" on the next start.
            Path temp = Files.createTempFile(parent, "session", ".tmp");
            try (OutputStream out = Files.newOutputStream(temp)) {
                properties.store(out, "Kotahub activation - keep this file private");
            }
            restrictToOwner(temp);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            restrictToOwner(path);
        } catch (IOException e) {
            // The till still works for this session; the next start simply asks for the key again.
            System.err.println("Could not remember the licence key: " + e.getMessage());
        }
    }

    /** Owner-only permissions where the platform supports them; Windows uses the profile ACL. */
    private static void restrictToOwner(Path path) {
        try {
            Files.setPosixFilePermissions(path, Set.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        } catch (IOException | UnsupportedOperationException ignored) {
            // Not a POSIX filesystem: the file still lives inside the user's profile directory.
        }
    }
}

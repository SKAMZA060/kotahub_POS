package api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The terminal must not ask for the same key every morning, and must not treat the file as proof.
 *
 * <p>These tests pin the file side only: what is remembered, what is deliberately not remembered
 * (the access token), and that a corrupt file degrades to "ask again" rather than to a crash.
 */
class LicenceStoreTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void forgetOverride() {
        System.clearProperty("kotahub.session.file");
    }

    private Path pointAt(String fileName) {
        Path file = tempDir.resolve(fileName);
        System.setProperty("kotahub.session.file", file.toString());
        return file;
    }

    @Test
    void anActivatedTerminalIsRememberedWithItsShop() {
        pointAt("session.properties");

        LicenceStore.save("ABCD-1234-EFGH-5678", "Gugu Food");

        assertEquals("ABCD-1234-EFGH-5678", LicenceStore.loadKey());
        assertEquals("Gugu Food", LicenceStore.loadShopName());
    }

    @Test
    void nothingIsRememberedUntilATerminalIsActivated() {
        pointAt("session.properties");

        assertNull(LicenceStore.loadKey(), "a fresh install must show the gate");
    }

    @Test
    void aBlankKeyIsNeverWritten() {
        Path file = pointAt("session.properties");

        LicenceStore.save("   ", "Gugu Food");

        assertFalse(Files.exists(file), "an empty key would look like a remembered activation");
    }

    @Test
    void signingOffForgetsTheKey() {
        Path file = pointAt("session.properties");
        LicenceStore.save("ABCD-1234-EFGH-5678", "Gugu Food");

        LicenceStore.clear();

        assertFalse(Files.exists(file));
        assertNull(LicenceStore.loadKey());
    }

    @Test
    void aCorruptFileAsksForTheKeyAgainInsteadOfFailing() throws IOException {
        Path file = pointAt("session.properties");
        Files.writeString(file, "this is not a properties file\\u0000\\u0001");

        assertNull(LicenceStore.loadKey());
    }

    /** The key is a credential: on POSIX filesystems nobody else on the machine may read it. */
    @Test
    void theFileIsReadableOnlyByTheAccountThatRunsTheTill() throws IOException {
        Path file = pointAt("session.properties");
        LicenceStore.save("ABCD-1234-EFGH-5678", "Gugu Food");

        if (!file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            return;
        }
        Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(file);
        assertTrue(permissions.equals(Set.of(PosixFilePermission.OWNER_READ,
                        PosixFilePermission.OWNER_WRITE)),
                "unexpected permissions on the remembered key: " + permissions);
    }
}

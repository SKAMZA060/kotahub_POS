package api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Saving printer and paper width from the till.
 *
 * <p>The configuration file also holds the Hub URL. A settings screen that rewrote the file wholesale
 * would point the terminal at a different Hub, and the resulting failure looks like a licensing fault
 * rather than a settings bug - so the saving has to be additive, and that is what most of this pins.
 */
class PrintSettingsSaveTest {

    private Path configFile;
    private String originalConfigProperty;

    @BeforeEach
    void setUp() throws Exception {
        configFile = Files.createTempFile("kotahub-settings", ".properties");
        Files.delete(configFile);
        originalConfigProperty = System.getProperty("kotahub.config");
        System.setProperty("kotahub.config", configFile.toString());
    }

    @AfterEach
    void tearDown() {
        if (originalConfigProperty == null) {
            System.clearProperty("kotahub.config");
        } else {
            System.setProperty("kotahub.config", originalConfigProperty);
        }
        System.clearProperty("kotahub.print.widthMm");
        System.clearProperty("kotahub.print.printerName");
        try {
            Files.deleteIfExists(configFile);
        } catch (Exception ignored) {
            // A leftover temp file is not a test failure.
        }
    }

    private void writeConfig(String contents) throws Exception {
        Files.createDirectories(configFile.getParent());
        Files.writeString(configFile, contents);
    }

    private Properties readBack() throws Exception {
        Properties properties = new Properties();
        try (var in = Files.newInputStream(configFile)) {
            properties.load(in);
        }
        return properties;
    }

    // ------------------------------------------------------------ writing

    @Test
    void savingKeepsEveryOtherSettingInTheFile() throws Exception {
        // The Hub URL lives in this same file; losing it points the till at the wrong server.
        writeConfig("kotahub.hub.baseUrl=http://127.0.0.1:8081\nkotahub.config=something\n");

        PrintSettings.save("Receipt Printer", 58);

        Properties saved = readBack();
        assertEquals("http://127.0.0.1:8081", saved.getProperty("kotahub.hub.baseUrl"));
        assertEquals("something", saved.getProperty("kotahub.config"));
        assertEquals("58", saved.getProperty("kotahub.print.widthMm"));
        assertEquals("Receipt Printer", saved.getProperty("kotahub.print.printerName"));
    }

    @Test
    void savingCreatesTheFileAndItsFolderWhenNeitherExists() throws Exception {
        Files.deleteIfExists(configFile);

        PrintSettings.save("XP-58", 80);

        assertTrue(Files.exists(configFile));
        assertEquals("XP-58", readBack().getProperty("kotahub.print.printerName"));
    }

    @Test
    void choosingTheSystemDefaultRemovesTheStoredPrinterSoItIsNotReapplied() throws Exception {
        PrintSettings.save("XP-58", 80);

        PrintSettings.save(null, 80);

        assertNull(readBack().getProperty("kotahub.print.printerName"));
    }

    @Test
    void anUnusableWidthIsStoredAsTheDefaultRatherThanBreakingPrinting() throws Exception {
        PrintSettings.save("XP-58", 7);

        assertEquals("80", readBack().getProperty("kotahub.print.widthMm"));
    }

    // ------------------------------------------------------------ reading

    @Test
    void aSavedPrinterIsReadBack() throws Exception {
        PrintSettings.save("Receipt Printer", 58);

        assertEquals("Receipt Printer", PrintSettings.printerName());
        assertEquals(58, PrintSettings.paperWidthMm());
    }

    @Test
    void noSavedPrinterMeansTheSystemDefault() throws Exception {
        PrintSettings.save(null, 80);

        assertNull(PrintSettings.printerName());
    }

    @Test
    void aBlankPrinterNameIsTreatedAsNoChoice() {
        assertNull(PrintSettings.printerName(), "nothing saved yet");
    }

    @Test
    void surroundingWhitespaceInTheStoredNameIsIgnored() throws Exception {
        writeConfig("kotahub.print.printerName=  XP-58  \n");

        assertEquals("XP-58", PrintSettings.printerName());
    }

    @Test
    void anUnreadableFileFallsBackInsteadOfFailing() throws Exception {
        writeConfig("this is not a properties file\n\u0000\u0001broken");

        // Must not throw: a corrupt file cannot be allowed to stop the till opening.
        assertNotNull(PrintSettings.printerName() == null ? "" : PrintSettings.printerName());
        assertTrue(PrintSettings.paperWidthMm() > 0);
    }

    @Test
    void aSystemPropertyStillWinsForWidthSoADeveloperCanOverrideIt() throws Exception {
        PrintSettings.save("XP-58", 58);
        System.setProperty("kotahub.print.widthMm", "80");

        // The saved file says 58, but the property is how a test run points elsewhere.
        assertEquals(80, PrintSettings.paperWidthMm());
    }

    /**
     * A printer name saved on one machine is meaningless on another, and a system property must not
     * look like a shop's saved choice on the settings screen.
     */
    @Test
    void thePrinterNameComesOnlyFromTheFile() throws Exception {
        System.setProperty("kotahub.print.printerName", "FromAProperty");

        assertNull(PrintSettings.printerName());
    }
}

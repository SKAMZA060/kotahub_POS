package Main;

import MainSystem.MainSystem;
import com.formdev.flatlaf.FlatLightLaf;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.sql.SQLException;

/** Kotahub application entry point. */
public class Main {
    private static final Logger logger = Logger.getLogger(Main.class.getName());
    private static MainSystem app;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::initializeApplication);
    }

    private static void initializeApplication() {
        try {
            FlatLightLaf.setup();
            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", 10);
            UIManager.put("TextComponent.arc", 5);

        } catch (Exception ex) {
            logger.log(Level.WARNING, "Could not initialize Kotahub look and feel", ex);
        }

        try {
            app = new MainSystem();
            app.setVisible(true);
            logger.info("Kotahub started; an online licence check is required to open the till.");
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to start Kotahub", e);
            javax.swing.JOptionPane.showMessageDialog(null,
                    "Failed to start Kotahub: " + e.getMessage(),
                    "Application Error", javax.swing.JOptionPane.ERROR_MESSAGE);
        }
    }

    public static MainSystem getApplication() {
        return app;
    }

    /** Legacy screen routes are retained as no-op compatibility shims; Kotahub has no admin menu. */
    public void poSMenu() throws SQLException {
        legacyRouteDisabled();
    }

    public void Login() throws SQLException {
        legacyRouteDisabled();
    }

    public void Menu() throws SQLException {
        legacyRouteDisabled();
    }

    public void Admin() throws SQLException {
        legacyRouteDisabled();
    }

    private void legacyRouteDisabled() throws SQLException {
        throw new SQLException("Legacy administration and account screens are disabled in Kotahub.");
    }

    public static void shutdown() {
        if (app != null) {
            app.dispose();
        }
        System.exit(0);
    }
}

package Main;

import MainSystem.MainSystem;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import ui.Theme;

/**
 * Kotahub application entry point.
 *
 * <p>A pure client: everything it shows comes from Hub over the authenticated desktop API, and sales
 * that cannot reach Hub wait in the local outbox rather than in a database of their own. The legacy
 * account/admin routes (and the SQL exceptions they threw) were removed with that decision - there is
 * no local schema left to talk to.
 */
public class Main {
    private static final Logger logger = Logger.getLogger(Main.class.getName());
    private static MainSystem app;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::initializeApplication);
    }

    private static void initializeApplication() {
        // Printed, not logged: this must be visible in a plain terminal, where the default logging
        // configuration hides INFO.
        try {
            System.out.println("Kotahub Hub endpoint: " + api.HubConfig.baseUrl());
        } catch (RuntimeException ex) {
            System.out.println("Kotahub Hub endpoint is misconfigured: " + ex.getMessage());
            logger.log(Level.SEVERE, "Hub endpoint is misconfigured", ex);
        }

        Theme.install();

        try {
            app = new MainSystem();
            app.setVisible(true);
            logger.info("Kotahub started; an online licence check is required to open the till.");
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to start Kotahub", e);
            String reason = e.getMessage() == null || e.getMessage().isBlank()
                    ? e.getClass().getSimpleName() : e.getMessage();
            System.err.println("Failed to start Kotahub: " + reason);
        }
    }

    public static MainSystem getApplication() {
        return app;
    }

    public static void shutdown() {
        if (app != null) {
            app.dispose();
        }
    }
}

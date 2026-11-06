package MainSystem;

import Forms.LicenseGate;
import api.HubApiClient;
import api.HubApiException;
import api.HubSession;
import api.LicenceStore;
import api.SaleSubmissionService;
import java.awt.Dimension;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingWorker;
import raven.toast.Notifications;

/**
 * Kotahub desktop window: opens the till straight away on an activated machine, and falls back to
 * the licence gate only when Hub says the licence is no longer usable.
 *
 * <p>The remembered key is a convenience, never an entitlement: every start still asks Hub, so a
 * lapsed or revoked licence locks the terminal on the next launch - and the key stays on file, so
 * renewing restores access without retyping or losing the shop's place.
 */
public class MainSystem extends JFrame {
    private final HubApiClient hubClient = new HubApiClient();
    private POS terminal;
    private String licenceKey;

    public MainSystem() {
        super("Kotahub");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(new Dimension(1366, 768));
        setMinimumSize(new Dimension(1080, 680));
        setLocationRelativeTo(null);
        Notifications.getInstance().setJFrame(this);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent event) {
                if (terminal != null) {
                    terminal.cleanup();
                }
            }
        });

        String remembered = LicenceStore.loadKey();
        if (remembered == null) {
            showGate(null, null);
        } else {
            resume(remembered);
        }
    }

    /** Tries the key this machine was activated with, without showing the gate first. */
    private void resume(String key) {
        showGate(key, "Checking the licence on file…", false);
        new SwingWorker<HubSession, Void>() {
            @Override
            protected HubSession doInBackground() throws Exception {
                return hubClient.openSession(key);
            }

            @Override
            protected void done() {
                try {
                    openTerminal(get(), key);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    showGate(key, "The licence check was interrupted. Press the button to try again.");
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    showGate(key, messageFor(cause));
                }
            }
        }.execute();
    }

    /**
     * Turns a refusal into something a shopkeeper can act on.
     *
     * <p>"Licence is not valid" is the same text for expired, revoked and unknown, which is why the
     * till used to look broken after a lapsed renewal. The wording points at renewing, because that
     * is the one thing they can do from the Hub.
     */
    private static String messageFor(Throwable cause) {
        if (cause instanceof HubApiException api && (api.getStatusCode() == 401 || api.getStatusCode() == 403)) {
            return "This terminal's licence is not active. Renew it in Hub, then press the button "
                    + "again - your sales, open orders and the order in progress are safe.";
        }
        if (cause instanceof HubApiException api && api.getStatusCode() >= 500) {
            return "Hub could not check the licence just now. Press the button to try again.";
        }
        return "Could not reach Hub to check the licence: " + cause.getMessage()
                + ". The till stays locked until a check succeeds.";
    }

    /**
     * Shows the licence gate.
     *
     * <p>{@code failed} exists because the "key kept for the next attempt" line used to be printed by
     * every call, including the normal resume while the check is still running. Every launch then
     * announced a licence failure that had not happened, which is indistinguishable in a terminal
     * from the real thing and sends whoever reads it looking for a fault that is not there.
     */
    private void showGate(String rememberedKey, String message) {
        showGate(rememberedKey, message, true);
    }

    private void showGate(String rememberedKey, String message, boolean failed) {
        setContentPane(new LicenseGate(hubClient, this::openTerminal, rememberedKey, message));
        revalidate();
        repaint();
        if (rememberedKey != null && failed) {
            // The check failed: keep the key on file so a renewal is picked up automatically.
            System.out.println("Kotahub: licence check failed, key kept for the next attempt.");
        }
    }

    /** Called by the gate once a key has been verified and a session opened. */
    private void openTerminal(HubSession session) {
        openTerminal(session, session.getLicenseKey());
    }

    private void openTerminal(HubSession session, String key) {
        this.licenceKey = key;
        LicenceStore.save(key, session.getShopProfile().shopName);

        SaleSubmissionService sales = new SaleSubmissionService(hubClient, session);
        terminal = new POS(hubClient, session, sales, this::signOff);

        setContentPane(terminal);
        revalidate();
        repaint();
        setLocationRelativeTo(null);
        Notifications.getInstance().show(Notifications.Type.SUCCESS,
                Notifications.Location.TOP_CENTER,
                "Licence verified. " + nonBlank(session.getShopProfile().shopName, "Shop") + " is ready.");
    }

    /** Manual sign-off: forget this machine's key and go back to the gate. */
    private void signOff() {
        LicenceStore.clear();
        if (terminal != null) {
            terminal.cleanup();
            terminal = null;
        }
        showGate(null, "Signed off. Enter a licence key to activate this terminal.", false);
    }

    private static String nonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Kept for callers that only need the frame. */
    public JPanel currentContent() {
        return (JPanel) getContentPane();
    }
}

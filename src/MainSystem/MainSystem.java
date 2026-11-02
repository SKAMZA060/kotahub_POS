package MainSystem;

import Forms.LicenseGate;
import api.HubApiClient;
import api.HubSession;
import api.SaleSubmissionService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import raven.toast.Notifications;

/** Kotahub desktop window: online licence gate followed by the client-side POS terminal. */
public class MainSystem extends JFrame {
    private final HubApiClient hubClient = new HubApiClient();
    private POS terminal;

    public MainSystem() {
        super("Kotahub");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(new Dimension(1366, 768));
        setMinimumSize(new Dimension(1000, 650));
        setLocationRelativeTo(null);
        setContentPane(new LicenseGate(hubClient, this::openTerminal));
        Notifications.getInstance().setJFrame(this);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent event) {
                if (terminal != null) {
                    terminal.cleanup();
                }
            }
        });
    }

    private void openTerminal(HubSession session) {
        SaleSubmissionService sales = new SaleSubmissionService(hubClient, session);
        terminal = new POS(hubClient, session, sales);

        JPanel root = new JPanel(new BorderLayout());
        JPanel shopBanner = new JPanel(new FlowLayout(FlowLayout.LEFT, 18, 8));
        shopBanner.setBackground(new Color(50, 35, 29));
        JLabel shopName = new JLabel(nonBlank(session.getShopProfile().shopName, "Your shop"));
        shopName.setForeground(Color.WHITE);
        shopName.setFont(new Font("SansSerif", Font.BOLD, 16));
        shopBanner.add(shopName);
        String location = session.getShopProfile().displayLocation();
        if (!location.isBlank()) {
            JLabel shopLocation = new JLabel(location);
            shopLocation.setForeground(new Color(232, 220, 207));
            shopBanner.add(shopLocation);
        }
        JLabel connection = new JLabel("LICENCE VERIFIED • SESSION ACTIVE");
        connection.setForeground(new Color(175, 221, 183));
        shopBanner.add(connection);
        root.add(shopBanner, BorderLayout.NORTH);
        root.add(terminal, BorderLayout.CENTER);

        setContentPane(root);
        revalidate();
        repaint();
        setLocationRelativeTo(null);
    }

    private static String nonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}

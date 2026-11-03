package Forms;

import api.HubApiClient;
import api.HubSession;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingWorker;
import ui.Theme;

/** Online licence gate shown before the terminal is made available. */
public final class LicenseGate extends JPanel {
    private static final Color SURFACE = Theme.SURFACE;
    private static final Color ORANGE = Theme.BRAND;

    private final JPasswordField licenseKey = new JPasswordField(24);
    private final JButton connect = new JButton("Validate licence and open till");
    private final JLabel status = new JLabel("An internet connection is required to validate your licence.");

    public LicenseGate(HubApiClient client, java.util.function.Consumer<HubSession> onConnected) {
        this(client, onConnected, null, null);
    }

    /**
     * Gate with a remembered key and an explanation.
     *
     * <p>Used when the machine was already activated but Hub now refuses the licence: the key is
     * pre-filled so renewing and pressing the button is all a shop has to do, and the reason is on
     * screen instead of a generic failure.
     */
    public LicenseGate(HubApiClient client, java.util.function.Consumer<HubSession> onConnected,
            String rememberedKey, String message) {
        setBackground(SURFACE);
        setLayout(new GridBagLayout());

        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 18));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(34, 42, 34, 42)));
        card.setPreferredSize(new Dimension(490, 360));

        JLabel brand = new JLabel("KOTAHUB", JLabel.CENTER);
        brand.setForeground(ORANGE);
        brand.setFont(Theme.strong(30));
        JLabel subtitle = new JLabel("Kitchen point of sale · Connected to SpazaHub", JLabel.CENTER);
        subtitle.setForeground(Theme.MUTED);
        subtitle.setFont(Theme.body(13));

        JPanel heading = new JPanel(new BorderLayout(0, 6));
        heading.setOpaque(false);
        heading.add(brand, BorderLayout.NORTH);
        heading.add(subtitle, BorderLayout.CENTER);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(3, 0, 8, 0);
        JLabel label = new JLabel("Licence key");
        label.setForeground(Theme.INK);
        label.setFont(Theme.strong(12));
        label.setLabelFor(licenseKey);
        form.add(label, constraints);
        constraints.gridy++;
        licenseKey.setFont(Theme.body(15));
        Theme.styleField(licenseKey);
        licenseKey.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(205, 197, 186)),
                BorderFactory.createEmptyBorder(9, 10, 9, 10)));
        form.add(licenseKey, constraints);
        constraints.gridy++;
        constraints.insets = new Insets(13, 0, 0, 0);
        connect.setBackground(ORANGE);
        connect.setForeground(Color.WHITE);
        connect.setFocusPainted(false);
        connect.setFont(Theme.strong(14));
        form.add(connect, constraints);
        constraints.gridy++;
        constraints.insets = new Insets(11, 0, 0, 0);
        status.setForeground(Theme.MUTED);
        status.setFont(Theme.body(12));
        form.add(status, constraints);

        if (message != null && !message.isBlank()) {
            status.setText("<html><body style='width:340px'>" + escape(message) + "</body></html>");
            status.setForeground(Theme.DANGER);
        }
        if (rememberedKey != null && !rememberedKey.isBlank()) {
            licenseKey.setText(rememberedKey);
            connect.setText("Check licence and open till");
        }
        constraints.gridy++;
        constraints.insets = new Insets(6, 0, 0, 0);
        JLabel hubTarget = new JLabel("Hub: " + client.getBaseUrl());
        hubTarget.setForeground(Theme.MUTED);
        hubTarget.setFont(Theme.body(11));
        form.add(hubTarget, constraints);

        card.add(heading, BorderLayout.NORTH);
        card.add(form, BorderLayout.CENTER);
        GridBagConstraints outer = new GridBagConstraints();
        outer.gridx = 0;
        outer.gridy = 0;
        outer.insets = new Insets(18, 18, 18, 18);
        add(card, outer);

        connect.addActionListener(event -> connect(client, onConnected));
        licenseKey.addActionListener(event -> connect(client, onConnected));
        javax.swing.SwingUtilities.invokeLater(licenseKey::requestFocusInWindow);
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void connect(HubApiClient client, java.util.function.Consumer<HubSession> onConnected) {
        String key = new String(licenseKey.getPassword()).trim();
        if (key.isEmpty()) {
            status.setForeground(new Color(176, 49, 37));
            status.setText("Enter your Kotahub licence key to continue.");
            return;
        }

        connect.setEnabled(false);
        licenseKey.setEnabled(false);
        status.setForeground(new Color(105, 91, 82));
        status.setText("Checking licence and connecting to your shop…");
        new SwingWorker<HubSession, Void>() {
            @Override
            protected HubSession doInBackground() throws Exception {
                return client.openSession(key);
            }

            @Override
            protected void done() {
                try {
                    HubSession session = get();
                    licenseKey.setText("");
                    status.setForeground(new Color(44, 125, 78));
                    status.setText("Licence active. Opening " + session.getShopProfile().shopName + "…");
                    onConnected.accept(session);
                } catch (Exception exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    status.setForeground(new Color(176, 49, 37));
                    status.setText(cause.getMessage() == null
                            ? "Unable to validate licence. Check the key and connection."
                            : cause.getMessage());
                    connect.setEnabled(true);
                    licenseKey.setEnabled(true);
                    licenseKey.requestFocusInWindow();
                }
            }
        }.execute();
    }
}

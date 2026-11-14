package Forms;

import api.HubApiClient;
import api.HubSession;
import api.LicenceFailure;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.function.BiConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingWorker;
import ui.Theme;

/**
 * First-run setup: what this till needs before it can take a sale.
 *
 * <p>A brand-new machine used to drop straight onto a bare licence field. Nothing said what the key
 * was, where to get one, or that the printer also had to be sorted out - so a shop got past the gate
 * and then found out at the counter, mid-queue, that its slips came out blank or on the office
 * printer. Getting started is four screens instead, and the last one states what was configured.
 *
 * <p>Deliberately four steps and no more. Each one exists because leaving it out costs the shop a
 * sale: the licence is the entitlement, the printer is what the customer walks out with, and the
 * summary is how they know both are right before the doors open. Nothing here asks for a preference
 * that a later screen could not change.
 *
 * <p>Steps can be revisited with Back, because a shop often finds the licence key only after reading
 * where to get it.
 */
public class Onboarding extends JPanel {

    private static final String[] STEP_TITLES = {"Welcome", "Licence", "Printer", "Ready"};

    private final HubApiClient client;
    private final BiConsumer<HubSession, String> onReady;

    private final JPanel content = new JPanel(new java.awt.CardLayout());
    private final JPanel rail = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JPanel railItems = new JPanel();
    private final JLabel footerHint = Theme.muted("", 10);
    private final JButton back = Theme.secondary("Back");
    private final JButton next = Theme.primary("Continue");

    private final JPasswordField licenceKey = new JPasswordField(24);
    private final JLabel licenceStatus = new JLabel();
    private final JButton verify = Theme.primary("Check licence");

    private PrinterSetupPanel printer;
    private final JLabel summary = new JLabel();

    private int step;
    private HubSession session;
    private String verifiedKey;

    /**
     * @param rememberedKey pre-filled licence key, when one is on file but Hub refused it
     * @param onReady called with the verified session and the key that produced it
     */
    public Onboarding(HubApiClient client, BiConsumer<HubSession, String> onReady, String rememberedKey) {
        this.client = client;
        this.onReady = onReady;

        setLayout(new BorderLayout());
        setBackground(Theme.SURFACE);

        printer = new PrinterSetupPanel(null);

        // Transparent, or every step sits on a grey rectangle against the card.
        content.setOpaque(false);
        content.add(buildWelcome(), "0");
        content.add(buildLicence(), "1");
        content.add(buildPrinter(), "2");
        content.add(buildReady(), "3");

        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(0, 16));
        card.setPreferredSize(new Dimension(700, 520));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(26, 32, 24, 32)));
        card.add(buildHeading(), BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);
        card.add(buildFooter(), BorderLayout.SOUTH);

        JPanel centre = new JPanel(new GridBagLayout());
        centre.setOpaque(false);
        centre.add(card);
        add(centre, BorderLayout.CENTER);

        if (rememberedKey != null && !rememberedKey.isBlank()) {
            licenceKey.setText(rememberedKey);
        }
        showStep(0);
    }

    // ------------------------------------------------------------------ chrome

    private JPanel buildHeading() {
        JPanel heading = new JPanel(new BorderLayout(0, 14));
        heading.setOpaque(false);

        JLabel wordmark = new JLabel("KOTAHUB");
        wordmark.setForeground(Theme.BRAND);
        wordmark.setFont(Theme.strong(24));
        JLabel tagline = Theme.muted("Kitchen point of sale · setup", 11);
        JPanel brand = new JPanel();
        brand.setOpaque(false);
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        wordmark.setAlignmentX(LEFT_ALIGNMENT);
        tagline.setAlignmentX(LEFT_ALIGNMENT);
        brand.add(wordmark);
        brand.add(tagline);

        railItems.setOpaque(false);
        railItems.setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        rail.setOpaque(false);
        rail.add(railItems);

        heading.add(brand, BorderLayout.NORTH);
        heading.add(rail, BorderLayout.CENTER);
        return heading;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);


        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        back.setFont(Theme.strong(12));
        next.setFont(Theme.strong(12));
        back.addActionListener(e -> showStep(step - 1));
        next.addActionListener(e -> advance());
        buttons.add(back);
        buttons.add(next);

        footer.add(footerHint, BorderLayout.WEST);
        footer.add(buttons, BorderLayout.EAST);
        return footer;
    }

    /** Numbers the steps and marks how far along the shop is. */
    private void paintRail() {
        railItems.removeAll();
        for (int i = 0; i < STEP_TITLES.length; i++) {
            boolean done = i < step;
            boolean active = i == step;

            JLabel badge = new JLabel(done ? "✓" : String.valueOf(i + 1), JLabel.CENTER);
            badge.setOpaque(true);
            badge.setFont(Theme.strong(10));
            badge.setPreferredSize(new Dimension(18, 18));
            badge.setBackground(done ? Theme.SUCCESS : active ? Theme.BRAND : Theme.BORDER);
            badge.setForeground(done || active ? Color.WHITE : Theme.MUTED);

            JLabel label = new JLabel(STEP_TITLES[i]);
            label.setFont(active ? Theme.strong(11) : Theme.body(11));
            label.setForeground(active ? Theme.INK : done ? Theme.SUCCESS : Theme.MUTED);
            label.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 14));

            JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            item.setOpaque(false);
            item.add(badge);
            item.add(label);
            railItems.add(item);
        }
        railItems.revalidate();
        railItems.repaint();
    }

    // ------------------------------------------------------------------ steps

    private JPanel buildWelcome() {
        JPanel body = stepBody();
        body.add(title("Let's get this till ready"));
        body.add(para("About two minutes. You will need two things."));

        body.add(Box.createRigidArea(new Dimension(0, 14)));
        body.add(bullet("Your licence key",
                "Sent when you bought Kotahub, and shown any time in Hub under your licence. "
                        + "It is what connects this till to your shop."));
        body.add(Box.createRigidArea(new Dimension(0, 10)));
        body.add(bullet("Your receipt printer",
                "Switched on and loaded with a roll. We will print a test slip so you know it works "
                        + "before the first customer arrives."));
        body.add(Box.createVerticalGlue());
        body.add(note("An internet connection is required. The till checks its licence online at "
                + "every start, which is how a renewal takes effect without anyone visiting."));
        return body;
    }

    private JPanel buildLicence() {
        JPanel body = stepBody();
        body.add(title("Your licence"));
        body.add(para("Paste the key exactly as it was sent, then check it."));

        JLabel field = new JLabel("Licence key");
        field.setFont(Theme.strong(12));
        field.setForeground(Theme.INK);
        field.setAlignmentX(LEFT_ALIGNMENT);
        field.setBorder(BorderFactory.createEmptyBorder(16, 0, 5, 0));
        body.add(field);

        licenceKey.setFont(Theme.body(15));
        licenceKey.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        licenceKey.setAlignmentX(LEFT_ALIGNMENT);
        Theme.styleField(licenceKey);
        body.add(licenceKey);

        body.add(Box.createRigidArea(new Dimension(0, 10)));
        verify.setFont(Theme.strong(12));
        verify.setAlignmentX(LEFT_ALIGNMENT);
        verify.addActionListener(e -> checkLicence());
        body.add(verify);

        licenceStatus.setFont(Theme.body(11));
        licenceStatus.setForeground(Theme.MUTED);
        licenceStatus.setAlignmentX(LEFT_ALIGNMENT);
        licenceStatus.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        body.add(licenceStatus);

        body.add(Box.createVerticalGlue());
        body.add(note("Hub: " + client.getBaseUrl()));
        licenceKey.addActionListener(e -> checkLicence());
        return body;
    }

    private JPanel buildPrinter() {
        JPanel body = stepBody();
        body.add(title("Your receipt printer"));
        body.add(para("Pick the printer and the roll width, then print a test slip."));
        body.add(Box.createRigidArea(new Dimension(0, 14)));
        body.add(printer);
        return body;
    }

    private JPanel buildReady() {
        JPanel body = stepBody();
        body.add(title("Ready to trade"));
        body.add(para("Check this looks right. Both can be changed later."));

        summary.setFont(Theme.body(12));
        summary.setAlignmentX(LEFT_ALIGNMENT);
        summary.setBorder(BorderFactory.createEmptyBorder(14, 0, 0, 0));
        body.add(summary);

        body.add(Box.createVerticalGlue());
        body.add(note("Your licence is checked again at every start and every five minutes while the "
                + "till is open. If it lapses, selling pauses and nothing already rung up is lost."));
        return body;
    }

    // ------------------------------------------------------------------ behaviour

    private void showStep(int target) {
        if (target < 0 || target >= STEP_TITLES.length) {
            return;
        }
        step = target;
        ((java.awt.CardLayout) content.getLayout()).show(content, Integer.toString(target));
        paintRail();

        footerHint.setText(new String[] {
                "About two minutes.",
                "Your key stays on this machine only.",
                "You can change this later from Settings.",
                "You can change these later from Settings."
        }[step]);
        back.setVisible(step > 0);
        if (step == STEP_TITLES.length - 1) {
            next.setText("Open till");
            refreshSummary();
        } else {
            next.setText("Continue");
        }
        // Continue is blocked on the licence until it verifies; nothing else has a prerequisite.
        next.setEnabled(step != 1 || session != null);
        verify.setEnabled(session == null);

        if (step == 1) {
            javax.swing.SwingUtilities.invokeLater(licenceKey::requestFocusInWindow);
        }
        revalidate();
        repaint();
    }

    private void advance() {
        if (step == STEP_TITLES.length - 1) {
            if (session != null) {
                onReady.accept(session, verifiedKey);
            }
            return;
        }
        if (step == 1 && session == null) {
            return;
        }
        if (step == 2) {
            // Saved on the way out so the choice survives even if the shop never reaches Ready.
            printer.persist();
        }
        showStep(step + 1);
    }

    /** Verifies the key against Hub. Nothing opens the till until this succeeds. */
    private void checkLicence() {
        String key = new String(licenceKey.getPassword()).trim();
        if (key.isEmpty()) {
            say("Enter your licence key to continue.", Theme.DANGER);
            return;
        }
        verify.setEnabled(false);
        licenceKey.setEnabled(false);
        next.setEnabled(false);
        say("Checking with Hub…", Theme.MUTED);

        new SwingWorker<HubSession, Void>() {
            @Override
            protected HubSession doInBackground() throws Exception {
                return client.openSession(key);
            }

            @Override
            protected void done() {
                try {
                    session = get();
                    verifiedKey = key;
                    licenceKey.setText("");
                    String shop = session.getShopProfile() == null ? null : session.getShopProfile().shopName;
                    say("Licence active" + (shop == null || shop.isBlank() ? "" : " for " + shop) + ".",
                            Theme.SUCCESS);
                    // The test slip carries the shop name, which the wizard only learns now.
                    printer.setShopName(shop);
                    next.setEnabled(true);
                } catch (Exception exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    session = null;
                    verifiedKey = null;
                    say(LicenceFailure.describe(cause), Theme.DANGER);
                    verify.setEnabled(true);
                } finally {
                    licenceKey.setEnabled(true);
                    licenceKey.requestFocusInWindow();
                }
            }
        }.execute();
    }

    private void refreshSummary() {
        String shop = session == null || session.getShopProfile() == null
                ? "Your shop" : session.getShopProfile().shopName;
        summary.setText(wrap(
                row("Shop", shop == null || shop.isBlank() ? "Your shop" : shop)
                        + row("Licence", "Active")
                        + row("Receipts", printer.describeChoice()), 600));
    }

    private static String row(String label, String value) {
        return "<div style='margin-bottom:4px;'><span style='color:#8a8078;'>" + label
                + "</span>&nbsp;&nbsp;<b>" + escape(value) + "</b></div>";
    }

    private void say(String text, Color colour) {
        licenceStatus.setText(wrap(text, 600));
        licenceStatus.setForeground(colour);
        revalidate();
    }

    // ------------------------------------------------------------------ pieces

    private static JPanel stepBody() {
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        return body;
    }

    private static JLabel title(String text) {
        JLabel label = Theme.title(text, 20);
        label.setAlignmentX(LEFT_ALIGNMENT);
        label.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        return label;
    }

    private static JLabel para(String text) {
        JLabel label = Theme.muted(wrap(text, 600), 12);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private static JLabel note(String text) {
        JLabel label = Theme.muted(wrap(text, 600), 10);
        label.setAlignmentX(LEFT_ALIGNMENT);
        label.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        return label;
    }

    private static JPanel bullet(String heading, String detail) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setAlignmentX(LEFT_ALIGNMENT);

        JLabel head = new JLabel(heading);
        head.setFont(Theme.strong(12));
        head.setForeground(Theme.INK);
        head.setAlignmentX(LEFT_ALIGNMENT);

        JLabel body = Theme.muted(wrap(detail, 580), 11);
        body.setAlignmentX(LEFT_ALIGNMENT);

        panel.add(head);
        panel.add(body);
        return panel;
    }

    /**
     * Wraps text to a width that Swing's HTML renderer will actually honour.
     *
     * <p>Measured on this JVM: `<div style='width:…'>` and `<p style='width:…'>` are ignored, so a long
     * sentence laid out on one line and was clipped at the card edge. A single-cell table with an
     * explicit width does wrap, which is why this looks heavier than it needs to.
     */
    static String wrap(String text, int width) {
        return "<html><body><table width='" + width + "'><tr><td>" + text
                + "</td></tr></table></body></html>";
    }

    private static String escape(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ------------------------------------------------------------------ for tests

    int currentStep() {
        return step;
    }

    boolean canAdvance() {
        return next.isEnabled();
    }

    /** Moves to a step by index; used by tests and by a caller resuming a half-finished setup. */
    public void goTo(int target) {
        showStep(target);
    }

    JPasswordField keyField() {
        return licenceKey;
    }

    JButton verifyButton() {
        return verify;
    }

    PrinterSetupPanel printerPanel() {
        return printer;
    }
}

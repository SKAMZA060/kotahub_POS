package Forms;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import ui.Theme;

/**
 * The printer and paper-width settings, available from the header at any time.
 *
 * <p>The controls themselves live in {@link PrinterSetupPanel}, which first-run onboarding also
 * embeds - so a shop that set its printer up while getting started finds exactly the same choices
 * here, and the two screens cannot drift apart.
 */
public class SettingsDialog extends JDialog {

    private final PrinterSetupPanel panel;
    private boolean saved;

    /**
     * @param owner the window to centre on; may be null
     * @param shopName printed on the test slip so a shop with two tills can tell them apart
     */
    public SettingsDialog(Window owner, String shopName) {
        super(owner, "Till settings", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.SURFACE);
        setMinimumSize(new Dimension(470, 0));

        panel = new PrinterSetupPanel(shopName);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));
        JLabel heading = Theme.title("Receipts", 15);
        JLabel blurb = Theme.muted("Which printer the slip comes out of, and how wide the paper is.", 11);
        JPanel titleBlock = new JPanel(new BorderLayout(0, 4));
        titleBlock.setOpaque(false);
        titleBlock.add(heading, BorderLayout.NORTH);
        titleBlock.add(blurb, BorderLayout.CENTER);
        body.add(titleBlock, BorderLayout.NORTH);
        body.add(panel, BorderLayout.CENTER);

        add(body, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(owner);
    }

    /** Whether the shop pressed Save. False means nothing was written. */
    public boolean wasSaved() {
        return saved;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));

        JButton cancel = Theme.secondary("Cancel");
        cancel.addActionListener(e -> dispose());
        JButton save = Theme.primary("Save");
        save.addActionListener(e -> {
            if (panel.persist()) {
                saved = true;
                dispose();
            }
        });

        footer.add(cancel);
        footer.add(save);
        return footer;
    }
}

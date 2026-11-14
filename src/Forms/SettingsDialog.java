package Forms;

import api.PrintSettings;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.print.PrinterJob;
import javax.print.PrintService;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.ButtonGroup;
import utils.ReceiptPrinter;
import ui.Theme;

/**
 * The settings a shop has to be able to change without anyone's help: where receipts come out and how
 * wide the paper is.
 *
 * <p>Both were only settable by editing a properties file by hand, which meant a shop whose slip
 * printed blank, clipped or on the office printer had no way forward. That is not a preference - it
 * is the thing the customer walks out with.
 *
 * <p>Deliberately small. Three controls and a test print, because every extra field is one more thing
 * to get wrong at a counter, and the receipt printer either works or the shop cannot trade.
 */
public class SettingsDialog extends JDialog {

    private static final String SYSTEM_DEFAULT = "System default";

    private final JComboBox<String> printerChoice = new JComboBox<>();
    private final JRadioButton narrow = new JRadioButton("58 mm (small roll)");
    private final JRadioButton standard = new JRadioButton("80 mm (standard roll)");
    private final JLabel status = Theme.muted("", 11);

    private boolean saved;

    /**
     * @param owner the window to centre on; may be null
     * @param shopName printed on the test slip so a shop with two tills can tell them apart
     */
    public SettingsDialog(Window owner, String shopName) {
        super(owner, "Till settings", ModalityType.APPLICATION_MODAL);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Theme.SURFACE);
        setMinimumSize(new Dimension(460, 0));

        add(buildBody(shopName), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
        loadCurrentSettings();

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        pack();
        setLocationRelativeTo(owner);
    }

    /** Whether the shop pressed Save. False means nothing was written. */
    public boolean wasSaved() {
        return saved;
    }

    private JPanel buildBody(String shopName) {
        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));

        JLabel heading = Theme.title("Receipts", 15);
        heading.setAlignmentX(LEFT_ALIGNMENT);
        body.add(heading);
        body.add(space(4));
        JLabel blurb = Theme.muted("Which printer the slip comes out of, and how wide the paper is.", 11);
        blurb.setAlignmentX(LEFT_ALIGNMENT);
        body.add(blurb);
        body.add(space(14));

        // --- printer ---
        body.add(section("Printer"));
        printerChoice.setFont(Theme.body(12));
        printerChoice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        printerChoice.setAlignmentX(LEFT_ALIGNMENT);
        fillPrinterList();
        body.add(printerChoice);
        body.add(space(4));
        JLabel printerHint = Theme.muted(wrap(
                "A receipt printer is usually the one with a roll. Leave this on System default if "
                        + "you are not sure."), 10);
        printerHint.setAlignmentX(LEFT_ALIGNMENT);
        body.add(printerHint);

        body.add(space(16));

        // --- width ---
        body.add(section("Paper width"));
        ButtonGroup widths = new ButtonGroup();
        widths.add(narrow);
        widths.add(standard);
        for (JRadioButton button : new JRadioButton[] {narrow, standard}) {
            button.setOpaque(false);
            button.setFont(Theme.body(12));
            button.setAlignmentX(LEFT_ALIGNMENT);
            button.setFocusPainted(false);
            body.add(button);
        }
        body.add(space(4));
        JLabel widthHint = Theme.muted(wrap(
                "Most thermal printers take 80 mm. The small cheap ones take 58 mm - choosing 80 on "
                        + "those clips the right-hand side of every line."), 10);
        widthHint.setAlignmentX(LEFT_ALIGNMENT);
        body.add(widthHint);

        body.add(space(16));
        status.setAlignmentX(LEFT_ALIGNMENT);
        body.add(status);
        return body;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER));

        JButton test = Theme.secondary("Print test slip");
        test.addActionListener(e -> testPrint());
        JButton cancel = Theme.secondary("Cancel");
        cancel.addActionListener(e -> dispose());
        JButton save = Theme.primary("Save");
        save.addActionListener(e -> save());

        footer.add(test);
        footer.add(cancel);
        footer.add(save);
        return footer;
    }

    private void fillPrinterList() {
        printerChoice.removeAllItems();
        printerChoice.addItem(SYSTEM_DEFAULT);
        for (PrintService service : PrinterJob.lookupPrintServices()) {
            printerChoice.addItem(service.getName());
        }
    }

    /** Shows what is in force now, so the screen opens on the truth rather than on a guess. */
    private void loadCurrentSettings() {
        String savedPrinter = PrintSettings.printerName();
        if (savedPrinter == null) {
            printerChoice.setSelectedItem(SYSTEM_DEFAULT);
        } else {
            printerChoice.setSelectedItem(savedPrinter);
            if (!savedPrinter.equals(printerChoice.getSelectedItem())) {
                // The saved printer is no longer installed. Say so instead of silently falling back,
                // because printing quietly moving to another printer is how a shop loses receipts.
                status.setText("'" + savedPrinter + "' is no longer installed. Pick another printer.");
                status.setForeground(Theme.DANGER);
            }
        }
        if (PrintSettings.paperWidthMm() <= PrintSettings.NARROW_WIDTH_MM) {
            narrow.setSelected(true);
        } else {
            standard.setSelected(true);
        }
    }

    /** @return the chosen printer name, or null for the system default */
    String chosenPrinter() {
        Object selected = printerChoice.getSelectedItem();
        if (selected == null || SYSTEM_DEFAULT.equals(selected)) {
            return null;
        }
        return selected.toString();
    }

    int chosenWidthMm() {
        return narrow.isSelected()
                ? PrintSettings.NARROW_WIDTH_MM : PrintSettings.STANDARD_WIDTH_MM;
    }

    /**
     * Prints a slip to the printer on screen.
     *
     * <p>Saves first, because the test has to exercise what was chosen rather than what was in force
     * a moment ago - otherwise it proves nothing about the setting being tried.
     */
    private void testPrint() {
        if (!persist()) {
            return;
        }
        status.setForeground(Theme.MUTED);
        status.setText("Printing a test slip…");
        String target = ReceiptPrinter.printTestPage(shopLabel());
        if (target == null) {
            status.setForeground(Theme.DANGER);
            status.setText("The printer refused the job. Check it is switched on and has paper.");
            return;
        }
        status.setForeground(Theme.SUCCESS);
        status.setText("Sent to " + target + ". If it is readable and not cut off, press Save.");
    }

    private void save() {
        if (persist()) {
            saved = true;
            dispose();
        }
    }

    private boolean persist() {
        try {
            PrintSettings.save(chosenPrinter(), chosenWidthMm());
            return true;
        } catch (Exception e) {
            status.setForeground(Theme.DANGER);
            status.setText("Could not save: " + e.getMessage());
            return false;
        }
    }

    /** The shop name for the test slip; the dialog only needs something to identify the till. */
    private String shopLabel() {
        Object title = getTitle();
        return title == null ? null : title.toString();
    }

    /** A label that wraps instead of being clipped at the dialog edge. */
    private static String wrap(String text) {
        return "<html><div style='width:400px;'>" + text + "</div></html>";
    }

    private static JLabel section(String text) {
        JLabel label = Theme.sectionLabel(text);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private static java.awt.Component space(int height) {
        return Box.createRigidArea(new Dimension(0, height));
    }
}

package Forms;

import api.PrintSettings;
import java.awt.Dimension;
import java.awt.print.PrinterJob;
import javax.print.PrintService;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import ui.Theme;
import utils.ReceiptPrinter;

/**
 * Choosing where receipts come out and how wide the paper is.
 *
 * <p>Shared by first-run onboarding and the Settings screen. Those are the same three controls, and
 * two copies of them would drift: a shop that sets its printer up during onboarding and later opens
 * Settings must not find a different set of choices, or a test button that behaves differently.
 *
 * <p>Deliberately not a dialog. Onboarding embeds it in a step and Settings embeds it in a dialog, so
 * the caller decides what to wrap it in.
 */
public class PrinterSetupPanel extends JPanel {

    private static final String SYSTEM_DEFAULT = "System default";

    private final JComboBox<String> printerChoice = new JComboBox<>();
    private final JRadioButton narrow = new JRadioButton("58 mm (small roll)");
    private final JRadioButton standard = new JRadioButton("80 mm (standard roll)");
    private final JLabel status = Theme.muted("", 11);
    private final JButton testPrint = Theme.secondary("Print test slip");

    /** Printed on the test slip so a shop with two tills can tell them apart. */
    private String shopName;

    public PrinterSetupPanel(String shopName) {
        this.shopName = shopName;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        add(section("Printer"));
        printerChoice.setFont(Theme.body(12));
        printerChoice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        printerChoice.setAlignmentX(LEFT_ALIGNMENT);
        fillPrinterList();
        add(printerChoice);
        add(space(4));
        add(hint("A receipt printer is usually the one with a roll. Leave this on System default if "
                + "you are not sure."));

        add(space(14));
        add(section("Paper width"));
        ButtonGroup widths = new ButtonGroup();
        widths.add(narrow);
        widths.add(standard);
        for (JRadioButton button : new JRadioButton[] {narrow, standard}) {
            button.setOpaque(false);
            button.setFont(Theme.body(12));
            button.setAlignmentX(LEFT_ALIGNMENT);
            button.setFocusPainted(false);
            add(button);
        }
        add(space(4));
        add(hint("Most thermal printers take 80 mm. The small cheap ones take 58 mm - choosing 80 on "
                + "those clips the right-hand side of every line."));

        add(space(12));
        testPrint.setAlignmentX(LEFT_ALIGNMENT);
        testPrint.setFont(Theme.strong(11));
        testPrint.addActionListener(e -> runTestPrint());
        add(testPrint);

        add(space(8));
        status.setAlignmentX(LEFT_ALIGNMENT);
        add(status);

        loadCurrentSettings();
    }

    /** Lets the caller name the till on the test slip once it knows which shop this is. */
    public void setShopName(String shopName) {
        this.shopName = shopName;
    }

    /** @return the chosen printer name, or null for the system default */
    public String chosenPrinter() {
        Object selected = printerChoice.getSelectedItem();
        if (selected == null || SYSTEM_DEFAULT.equals(selected)) {
            return null;
        }
        return selected.toString();
    }

    public int chosenWidthMm() {
        return narrow.isSelected()
                ? PrintSettings.NARROW_WIDTH_MM : PrintSettings.STANDARD_WIDTH_MM;
    }

    /**
     * Saves what is on screen.
     *
     * @return true when it was written; the reason for a failure is shown in the panel
     */
    public boolean persist() {
        try {
            PrintSettings.save(chosenPrinter(), chosenWidthMm());
            return true;
        } catch (Exception e) {
            say("Could not save: " + e.getMessage(), Theme.DANGER);
            return false;
        }
    }

    /** Human-readable description of the current choice, for a summary screen. */
    public String describeChoice() {
        String printer = chosenPrinter();
        String target = printer == null ? "the system default printer" : printer;
        return target + " · " + chosenWidthMm() + " mm roll";
    }

    /** Prints a slip to whatever is on screen, and says what happened. */
    public void runTestPrint() {
        // Saved first: the test must exercise what was chosen, not what was in force a moment ago.
        if (!persist()) {
            return;
        }
        say("Printing a test slip…", Theme.MUTED);
        String target = ReceiptPrinter.printTestPage(shopName);
        if (target == null) {
            say("The printer refused the job. Check it is switched on and has paper.", Theme.DANGER);
            return;
        }
        say("Sent to " + target + ". If it is readable and not cut off, you are ready.", Theme.SUCCESS);
    }

    private void fillPrinterList() {
        printerChoice.removeAllItems();
        printerChoice.addItem(SYSTEM_DEFAULT);
        for (PrintService service : PrinterJob.lookupPrintServices()) {
            printerChoice.addItem(service.getName());
        }
    }

    /** Opens on what is in force, so the panel never guesses. */
    private void loadCurrentSettings() {
        String saved = PrintSettings.printerName();
        if (saved == null) {
            printerChoice.setSelectedItem(SYSTEM_DEFAULT);
        } else {
            printerChoice.setSelectedItem(saved);
            if (!saved.equals(printerChoice.getSelectedItem())) {
                // Quietly falling back would move receipts to another printer without telling anyone.
                say("'" + saved + "' is no longer installed. Pick another printer.", Theme.DANGER);
            }
        }
        if (PrintSettings.paperWidthMm() <= PrintSettings.NARROW_WIDTH_MM) {
            narrow.setSelected(true);
        } else {
            standard.setSelected(true);
        }
    }

    private void say(String text, java.awt.Color colour) {
        status.setText(wrap(text, 380));
        status.setForeground(colour);
        revalidate();
    }

    /** See {@link Onboarding#wrap}: a div width is ignored, a table width is not. */
    static String wrap(String text, int width) {
        return "<html><body><table width='" + width + "'><tr><td>" + text
                + "</td></tr></table></body></html>";
    }

    private static JLabel section(String text) {
        JLabel label = Theme.sectionLabel(text);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private static JLabel hint(String text) {
        JLabel label = Theme.muted(wrap(text, 380), 10);
        label.setAlignmentX(LEFT_ALIGNMENT);
        return label;
    }

    private static java.awt.Component space(int height) {
        return Box.createRigidArea(new Dimension(0, height));
    }
}

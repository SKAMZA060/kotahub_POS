package Forms;

import api.HubShopProfile;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import ui.Theme;

/**
 * The terminal's one header: brand on the left, the shop it is serving on the right.
 *
 * <p>This replaced a bar that drew a fake window-control cluster (three coloured dots) inside an
 * already-decorated window, plus an Impact wordmark. The window controls are the operating system's
 * job, so they are gone; everything here is FlatLaf-styled and reads as one product.
 */
public class Header extends JPanel {

    private final JLabel shopName = Theme.title("", 14);
    private final JLabel shopLocation = Theme.muted("", 12);
    private final JLabel session = Theme.muted("Licence verified", 12);
    private final JPanel shopBlock = new JPanel();
    private final JButton signOff = Theme.secondary("Sign off");
    private final JButton settings = Theme.secondary("Settings");

    public Header() {
        setLayout(new BorderLayout());
        setBackground(Theme.CARD);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 18, 10, 18)));

        JPanel brand = new JPanel();
        brand.setOpaque(false);
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        JLabel wordmark = new JLabel("KOTAHUB");
        wordmark.setFont(Theme.strong(20));
        wordmark.setForeground(Theme.BRAND);
        JLabel tagline = Theme.muted("Kitchen point of sale", 11);
        brand.add(wordmark);
        brand.add(tagline);

        shopBlock.setOpaque(false);
        shopBlock.setLayout(new BoxLayout(shopBlock, BoxLayout.Y_AXIS));
        shopName.setAlignmentX(RIGHT_ALIGNMENT);
        shopLocation.setAlignmentX(RIGHT_ALIGNMENT);
        shopBlock.add(shopName);
        shopBlock.add(shopLocation);

        JPanel sessionChip = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        sessionChip.setOpaque(false);
        session.setForeground(Theme.SUCCESS);
        session.setFont(Theme.strong(11));
        sessionChip.add(session);

        signOff.setFont(Theme.strong(11));
        signOff.setVisible(false);
        signOff.setMargin(new java.awt.Insets(4, 10, 4, 10));

        // Printer and paper width. Reachable from every screen because it is needed the moment a
        // receipt comes out wrong, which is never a convenient time to hunt through menus.
        settings.setFont(Theme.strong(11));
        settings.setMargin(new java.awt.Insets(4, 10, 4, 10));

        JPanel chipRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        chipRow.setOpaque(false);
        chipRow.add(settings);
        chipRow.add(signOff);
        chipRow.add(session);

        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.Y_AXIS));
        shopBlock.setAlignmentX(RIGHT_ALIGNMENT);
        chipRow.setAlignmentX(RIGHT_ALIGNMENT);
        right.add(shopBlock);
        right.add(Box.createRigidArea(new Dimension(0, 2)));
        right.add(chipRow);

        add(brand, BorderLayout.WEST);
        add(right, BorderLayout.EAST);
    }

    /**
     * Offers a deliberate sign-off: the shop keeps its data, but this machine must be activated again
     * with a key (a new shop, or a key handed to a different till).
     */
    public void onSignOff(Runnable action) {
        signOff.setVisible(action != null);
        signOff.addActionListener(e -> {
            if (action != null) {
                action.run();
            }
        });
    }

    /**
     * Offers the till settings: receipt printer and paper width.
     *
     * <p>Enabled even before a licence is verified, because a shop setting up a new till needs to
     * know the printer works before it can take a sale.
     */
    public void onSettings(Runnable action) {
        settings.setVisible(action != null);
        settings.addActionListener(e -> {
            if (action != null) {
                action.run();
            }
        });
    }

    /** Fills the header with the shop this terminal is serving. */
    public void configure(HubShopProfile shop) {
        if (shop == null) {
            return;
        }
        shopName.setText(shop.shopName == null || shop.shopName.isBlank() ? "Your shop" : shop.shopName);
        String location = shop.displayLocation();
        shopLocation.setText(location);
        shopLocation.setVisible(location != null && !location.isBlank());
        session.setText("Licence verified · Session active");
        revalidate();
    }
}

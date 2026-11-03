package SwingItem;

import Models.CartItem;
import Models.Product;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.text.DecimalFormat;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import ui.Theme;

/**
 * One line of the order on the counter.
 *
 * <p>Rebuilt from the generated form: it used to hard-code the "Classic Kota" photo on every line,
 * print the name and price in red, and let the quantity float. This is a quiet row - name over unit
 * price on the left, line total on the right - so the total and the pay button stay the loudest
 * things in the cart.
 */
public class CartItems extends JPanel {
    private static final DecimalFormat CURRENCY = new DecimalFormat("R#,##0.00");

    private final JLabel name = new JLabel("Product");
    private final JLabel unitPrice = Theme.muted("", 11);
    private final JLabel quantity = Theme.muted("", 12);
    private final JLabel lineTotal = new JLabel("R0.00");

    private CartItem cartItem;

    public CartItems() {
        setLayout(new BorderLayout(8, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(6, 2, 6, 2));

        name.setFont(Theme.strong(13));
        name.setForeground(Theme.INK);
        lineTotal.setFont(Theme.strong(13));
        lineTotal.setForeground(Theme.INK);

        JPanel text = new JPanel(new BorderLayout(0, 2));
        text.setOpaque(false);
        text.add(name, BorderLayout.NORTH);
        text.add(unitPrice, BorderLayout.SOUTH);

        JPanel trailing = new JPanel(new BorderLayout(0, 2));
        trailing.setOpaque(false);
        trailing.add(lineTotal, BorderLayout.EAST);
        trailing.add(quantity, BorderLayout.SOUTH);

        add(text, BorderLayout.CENTER);
        add(trailing, BorderLayout.EAST);
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
    }

    public void setProductData(Product product, int quantity) {
        this.cartItem = new CartItem(product, quantity);
        refresh();
    }

    private void refresh() {
        if (cartItem == null || cartItem.getProduct() == null) {
            return;
        }
        Product product = cartItem.getProduct();
        name.setText(product.getProductName());
        unitPrice.setText(CURRENCY.format(product.getProductPrice()) + " each");
        quantity.setText("× " + cartItem.getQuantity());
        lineTotal.setText(CURRENCY.format(cartItem.getSubtotal()));
    }

    public CartItem getCartItem() {
        return cartItem;
    }
}

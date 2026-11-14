package utils;

import Models.CartItem;
import api.HubShopProfile;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import javax.print.PrintService;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Draws the receipt on 80mm thermal paper.
 *
 * <p>Carries two codes that mean different things:
 *
 * <ul>
 *   <li><b>Order code</b> at the top, before the shop details. This is not a payment code. A scanner
 *       gun reads it to take a finished order off the till's list, which lets the counter clear work
 *       without hunting for the right row on screen.
 *   <li><b>Payment code</b> under the total, and only when a gateway payment is attached. It is the
 *       paper record of what was charged and how to look it up.
 * </ul>
 *
 * <p>Keeping them separate matters: a customer holding a payment link must not be able to clear an
 * order just by scanning their own receipt at the counter, and an order code must never be mistaken
 * for something to charge.
 */
public class ReceiptPrinter implements Printable {

    private static final int ORDER_QR_PIXELS = 150;
    private static final int PAYMENT_QR_PIXELS = 170;

    private final Models.Cart cartModel;
    private final String orderNumber;
    private final HubShopProfile shopProfile;
    private final String customerName;
    private final String paymentMethod;
    private final boolean pendingSync;
    private final Double authoritativeTotal;

    /** Payload for the clearing code at the top. Null suppresses it. */
    private final String orderCode;

    /** Gateway link to draw under the total. Null when no gateway payment is attached. */
    private final String paymentLink;

    private boolean isKitchenCopy;

    public ReceiptPrinter(Models.Cart cartModel, String orderNumber, HubShopProfile shopProfile,
            String customerName, String paymentMethod, boolean pendingSync, Double authoritativeTotal) {
        this(cartModel, orderNumber, shopProfile, customerName, paymentMethod, pendingSync,
                authoritativeTotal, null, null);
    }

    /**
     * @param orderCode the payload a scanner gun reads back, built by {@link OrderQr#encode}
     * @param paymentLink the gateway link to print, or null for a sale with no gateway payment
     */
    public ReceiptPrinter(Models.Cart cartModel, String orderNumber, HubShopProfile shopProfile,
            String customerName, String paymentMethod, boolean pendingSync,
            Double authoritativeTotal, String orderCode, String paymentLink) {
        this.cartModel = cartModel;
        this.orderNumber = orderNumber;
        this.shopProfile = shopProfile;
        this.customerName = customerName;
        this.paymentMethod = paymentMethod;
        this.pendingSync = pendingSync;
        this.authoritativeTotal = authoritativeTotal;
        this.orderCode = orderCode;
        this.paymentLink = paymentLink;
        this.isKitchenCopy = false;
    }

    @Override
    public int print(Graphics g, PageFormat pf, int page) throws PrinterException {
        if (page > 0) {
            return NO_SUCH_PAGE;
        }

        Graphics2D g2d = (Graphics2D) g;
        g2d.translate(pf.getImageableX(), pf.getImageableY());
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int pageWidth = (int) pf.getImageableWidth();
        int y = 18;

        y = drawCopyHeader(g2d, pageWidth, y);

        // The clearing code goes first, before anything else, so it is the one thing a scanner finds
        // without the operator having to aim. Absent on a kitchen copy: a kitchen cannot clear a
        // counter order.
        if (!isKitchenCopy && orderCode != null) {
            y = drawOrderCode(g2d, pageWidth, y);
        }

        y = drawShopHeader(g2d, pageWidth, y);
        y = drawOrderInfo(g2d, pageWidth, y);
        y = drawItems(g2d, pageWidth, y);
        y = drawTotal(g2d, pageWidth, y);
        y = drawPayment(g2d, pageWidth, y);
        y = drawKitchenInstructions(g2d, pageWidth, y);
        drawFooter(g2d, pageWidth, y);

        return PAGE_EXISTS;
    }

    private int drawCopyHeader(Graphics2D g2d, int pageWidth, int y) {
        g2d.setFont(new Font("SansSerif", Font.BOLD, 14));
        if (isKitchenCopy) {
            g2d.setColor(Color.RED);
            drawCenteredString(g2d, "*** KITCHEN COPY ***", pageWidth, y);
        } else {
            g2d.setColor(Color.BLUE);
            drawCenteredString(g2d, pendingSync ? "*** CUSTOMER COPY - PENDING HUB SYNC ***"
                    : "*** CUSTOMER COPY ***", pageWidth, y);
        }
        g2d.setColor(Color.BLACK);
        return y + 18;
    }

    /** The clearing code and the instruction that explains it, at the very top of the receipt. */
    private int drawOrderCode(Graphics2D g2d, int pageWidth, int y) {
        BufferedImage image;
        try {
            image = QrImage.render(orderCode, ORDER_QR_PIXELS);
        } catch (IllegalArgumentException e) {
            return y;
        }
        g2d.drawImage(image, (pageWidth - image.getWidth()) / 2, y, null);
        y += image.getHeight() + 11;

        g2d.setFont(new Font("SansSerif", Font.BOLD, 9));
        drawCenteredString(g2d, "SCAN TO CLEAR ORDER", pageWidth, y);
        return y + 20;
    }

    private int drawShopHeader(Graphics2D g2d, int pageWidth, int y) {
        g2d.setFont(new Font("SansSerif", Font.BOLD, 12));
        drawCenteredString(g2d, shopProfile == null || shopProfile.shopName == null
                ? "SHOP" : shopProfile.shopName, pageWidth, y);
        y += 15;

        g2d.setFont(new Font("SansSerif", Font.PLAIN, 9));
        if (shopProfile != null && shopProfile.phone != null && !shopProfile.phone.isBlank()) {
            drawCenteredString(g2d, "Tel: " + shopProfile.phone, pageWidth, y);
            y += 12;
        }
        if (shopProfile != null && shopProfile.address != null && !shopProfile.address.isBlank()) {
            drawCenteredString(g2d, shopProfile.address, pageWidth, y);
            y += 12;
        }
        String location = shopProfile == null ? "" : shopProfile.displayLocation();
        if (!location.isBlank()) {
            drawCenteredString(g2d, location, pageWidth, y);
            y += 12;
        }
        drawCenteredString(g2d, new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()),
                pageWidth, y);
        return y + 18;
    }

    private int drawOrderInfo(Graphics2D g2d, int pageWidth, int y) {
        g2d.setFont(new Font("SansSerif", Font.BOLD, 16));
        drawCenteredString(g2d, "ORDER #" + orderNumber, pageWidth, y);
        y += 24;

        g2d.setFont(new Font("SansSerif", Font.PLAIN, 10));
        if (customerName != null && !customerName.isEmpty()) {
            g2d.drawString("Customer: " + customerName, 10, y);
            y += 15;
        }
        return y;
    }

    private int drawItems(Graphics2D g2d, int pageWidth, int y) {
        g2d.drawLine(10, y, pageWidth - 10, y);
        y += 12;
        g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
        g2d.drawString("QTY ITEM", 10, y);
        g2d.drawString("AMOUNT", pageWidth - 60, y);
        y += 15;
        g2d.drawLine(10, y, pageWidth - 10, y);
        y += 8;

        g2d.setFont(new Font("Monospaced", Font.PLAIN, 10));
        for (CartItem item : cartModel.getItems()) {
            String left = item.getQuantity() + " x " + item.getProduct().getProductName();
            String right = String.format("R%.2f",
                    item.getProduct().getProductPrice() * item.getQuantity());
            g2d.drawString(left, 10, y);
            g2d.drawString(right, pageWidth - g2d.getFontMetrics().stringWidth(right) - 10, y);
            y += 12;

            if (isKitchenCopy) {
                g2d.setFont(new Font("Monospaced", Font.ITALIC, 8));
                g2d.drawString("  -> Prepare immediately", 15, y);
                y += 10;
                g2d.setFont(new Font("Monospaced", Font.PLAIN, 10));
            }
        }
        g2d.drawLine(10, y, pageWidth - 10, y);
        return y + 15;
    }

    private int drawTotal(Graphics2D g2d, int pageWidth, int y) {
        g2d.setFont(new Font("SansSerif", Font.BOLD, 12));
        double totalAmount = authoritativeTotal == null ? cartModel.getTotalPrice() : authoritativeTotal;
        String total = String.format("TOTAL: R%.2f", totalAmount);
        g2d.drawString(total, pageWidth - g2d.getFontMetrics().stringWidth(total) - 10, y);
        return y + 25;
    }

    /**
     * The payment line, and the gateway code when the money went through a gateway.
     *
     * <p>Customer copy only: a kitchen ticket is about what to make, and a payment code on it would
     * be a live link in a place nobody is watching.
     */
    private int drawPayment(Graphics2D g2d, int pageWidth, int y) {
        if (isKitchenCopy) {
            return y;
        }
        g2d.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2d.drawString("Payment: " + paymentMethod, 10, y);
        y += 18;

        if (paymentLink == null || paymentLink.isBlank()) {
            return y;
        }
        BufferedImage image;
        try {
            image = QrImage.render(paymentLink, PAYMENT_QR_PIXELS);
        } catch (IllegalArgumentException e) {
            return y;
        }
        g2d.drawImage(image, (pageWidth - image.getWidth()) / 2, y, null);
        y += image.getHeight() + 11;

        g2d.setFont(new Font("SansSerif", Font.BOLD, 9));
        drawCenteredString(g2d, "PAYMENT CODE", pageWidth, y);
        y += 12;

        // Printed in full beneath the code, so the transaction can still be looked up when a phone
        // cannot read the symbol.
        g2d.setFont(new Font("SansSerif", Font.PLAIN, 7));
        for (String line : wrap(paymentLink, g2d.getFontMetrics(), pageWidth - 20)) {
            drawCenteredString(g2d, line, pageWidth, y);
            y += 9;
        }
        return y + 6;
    }

    private int drawKitchenInstructions(Graphics2D g2d, int pageWidth, int y) {
        if (!isKitchenCopy) {
            return y;
        }
        g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
        g2d.setColor(Color.RED);
        drawCenteredString(g2d, "*** KITCHEN INSTRUCTIONS ***", pageWidth, y);
        g2d.setColor(Color.BLACK);
        y += 15;

        g2d.setFont(new Font("SansSerif", Font.PLAIN, 9));
        g2d.drawString("- Prepare order immediately", 10, y);
        y += 12;
        g2d.drawString("- Check quality before serving", 10, y);
        y += 12;
        g2d.drawString("- Notify manager when ready", 10, y);
        return y + 18;
    }

    private void drawFooter(Graphics2D g2d, int pageWidth, int y) {
        if (!isKitchenCopy) {
            g2d.setFont(new Font("SansSerif", Font.ITALIC, 9));
            drawCenteredString(g2d, "Thank you for your order!", pageWidth, y);
            y += 12;
            drawCenteredString(g2d, "Please come again.", pageWidth, y);
            y += 18;
        }
        g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
        if (isKitchenCopy) {
            drawCenteredString(g2d, "KITCHEN ORDER REF: #" + orderNumber, pageWidth, y);
        } else {
            drawCenteredString(g2d, "ORDER REF: #" + orderNumber, pageWidth, y);
        }
    }

    private void drawCenteredString(Graphics2D g2d, String text, int pageWidth, int y) {
        FontMetrics fm = g2d.getFontMetrics();
        g2d.drawString(text, (pageWidth - fm.stringWidth(text)) / 2, y);
    }

    private static List<String> wrap(String text, FontMetrics metrics, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (char character : text.toCharArray()) {
            if (metrics.stringWidth(current.toString() + character) > maxWidth) {
                lines.add(current.toString());
                current.setLength(0);
            }
            current.append(character);
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    /** Prints the customer copy, then the kitchen copy. */
    /**
     * Finds a printer by the name that was saved.
     *
     * <p>Returns null when nothing was saved, and also when the saved name no longer exists - a
     * printer can be uninstalled or renamed between sessions. Printing then falls back to the system
     * default rather than failing, because a receipt on the wrong printer is a nuisance while no
     * receipt at all stops the queue.
     */
    static PrintService resolvePrinter(String savedName) {
        if (savedName == null || savedName.isBlank()) {
            return null;
        }
        String wanted = savedName.trim();
        for (PrintService service : PrinterJob.lookupPrintServices()) {
            if (wanted.equalsIgnoreCase(service.getName())) {
                return service;
            }
        }
        System.err.println("Saved printer '" + wanted + "' is not installed; using the default.");
        return null;
    }

    public void printReceipt() {
        printCopy(false, "Customer Copy");
        printCopy(true, "Kitchen Copy");
    }

    private void printCopy(boolean kitchenCopy, String copyName) {
        isKitchenCopy = kitchenCopy;
        try {
            PrinterJob job = printerJobForReceipts();
            job.setPrintable(this, receiptPageFormat(job));
            job.print();
            System.out.println(copyName + " printed successfully for order: " + orderNumber);
        } catch (PrinterException e) {
            // Continue with the other copy even if one fails.
            System.err.println("Failed to print " + copyName + ": " + e.getMessage());
        }
    }

    /**
     * A job aimed at the shop's chosen printer, falling back to the system default.
     *
     * <p>Extracted so the test page and a real receipt cannot disagree about which printer to use.
     */
    static PrinterJob printerJobForReceipts() {
        PrinterJob job = PrinterJob.getPrinterJob();
        PrintService chosen = resolvePrinter(api.PrintSettings.printerName());
        if (chosen != null) {
            try {
                job.setPrintService(chosen);
            } catch (PrinterException e) {
                // Not fatal: the default printer is still better than no receipt.
                System.err.println("Could not use the saved printer: " + e.getMessage());
            }
        }
        return job;
    }

    /**
     * The roll, in points.
     *
     * <p>The height stays generous because java.awt.print cannot ask a page how tall its content
     * turned out, and the printer stops at the cut. Shared by a receipt and the test page so a test
     * that fits on paper proves the real one will.
     */
    static PageFormat receiptPageFormat(PrinterJob job) {
        Paper paper = new Paper();
        double paperWidth = api.PrintSettings.paperWidthPoints();
        double paperHeight = 297 * api.PrintSettings.POINTS_PER_MM;
        paper.setSize(paperWidth, paperHeight);
        paper.setImageableArea(5, 5, paperWidth - 10, paperHeight - 10);

        PageFormat format = job.defaultPage();
        format.setPaper(paper);
        format.setOrientation(PageFormat.PORTRAIT);
        return format;
    }

    /**
     * Prints a short test slip to the chosen printer.
     *
     * <p>A shop cannot find out whether a printer works without making a sale, which is the worst
     * possible moment to discover it does not. This prints the two things that are usually wrong -
     * which printer it went to, and whether the text fits the roll - so both are answered before the
     * queue arrives.
     *
     * @return the printer it was sent to, or null when nothing was printed
     */
    public static String printTestPage(String shopName) {
        PrinterJob job = printerJobForReceipts();
        String target = job.getPrintService() == null ? "the default printer"
                : job.getPrintService().getName();
        try {
            job.setPrintable((graphics, format, pageIndex) -> {
                if (pageIndex > 0) {
                    return Printable.NO_SUCH_PAGE;
                }
                Graphics2D g = (Graphics2D) graphics;
                g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                int width = (int) Math.round(format.getImageableWidth());
                int y = 18;

                y = line(g, "KOTAHUB", width, y, 15, java.awt.Font.BOLD, java.awt.Color.BLACK);
                y = line(g, "Printer test", width, y, 9, java.awt.Font.PLAIN, java.awt.Color.DARK_GRAY);
                y += 6;
                y = line(g, shopName == null || shopName.isBlank() ? "Your shop" : shopName,
                        width, y, 11, java.awt.Font.BOLD, java.awt.Color.BLACK);
                y += 6;
                y = line(g, "Printer: " + target, width, y, 8, java.awt.Font.PLAIN,
                        java.awt.Color.DARK_GRAY);
                y = line(g, "Roll: " + api.PrintSettings.paperWidthMm() + " mm", width, y, 8,
                        java.awt.Font.PLAIN, java.awt.Color.DARK_GRAY);
                y += 8;
                // The widest line a receipt actually uses, so a clipped edge is visible here
                // instead of on a customer's slip.
                y = line(g, "1234567890 R1234.56 XXXXXXXX", width, y, 9, java.awt.Font.PLAIN,
                        java.awt.Color.BLACK);
                y += 8;
                line(g, "If this is readable and not cut off, you are ready.",
                        width, y, 9, java.awt.Font.PLAIN, java.awt.Color.BLACK);
                return Printable.PAGE_EXISTS;
            }, receiptPageFormat(job));
            job.print();
            return target;
        } catch (PrinterException e) {
            System.err.println("Test print failed: " + e.getMessage());
            return null;
        }
    }

    /** Centres one line of text and returns the next y. */
    private static int line(Graphics2D g, String text, int width, int y, int size, int style,
            java.awt.Color colour) {
        g.setFont(new java.awt.Font("SansSerif", style, size));
        g.setColor(colour);
        int textWidth = g.getFontMetrics().stringWidth(text);
        g.drawString(text, Math.max(0, (width - textWidth) / 2), y);
        return y + g.getFontMetrics().getHeight();
    }

    public void printReceiptWithDelay() {
        try {
            printCopy(false, "Customer Copy");
            Thread.sleep(1000);
            printCopy(true, "Kitchen Copy");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

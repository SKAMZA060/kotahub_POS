/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package utils;

import Models.CartItem;
import api.HubShopProfile;
import java.awt.*;
import java.awt.print.*;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 *
 * @author Kamogelo
 */
public class ReceiptPrinter implements Printable {

    private final Models.Cart cartModel;
    private final String orderNumber;
    private final HubShopProfile shopProfile;
    private final String customerName;
    private final String paymentMethod;
    private final boolean pendingSync;
    private final Double authoritativeTotal;
    private boolean isKitchenCopy;

    public ReceiptPrinter(Models.Cart cartModel, String orderNumber, HubShopProfile shopProfile,
            String customerName, String paymentMethod, boolean pendingSync, Double authoritativeTotal) {
        this.cartModel = cartModel;
        this.orderNumber = orderNumber;
        this.shopProfile = shopProfile;
        this.customerName = customerName;
        this.paymentMethod = paymentMethod;
        this.pendingSync = pendingSync;
        this.authoritativeTotal = authoritativeTotal;
        this.isKitchenCopy = false; // Default to customer copy
    }
@Override
public int print(Graphics g, PageFormat pf, int page) throws PrinterException {
    if (page > 0) return NO_SUCH_PAGE;

    Graphics2D g2d = (Graphics2D) g;
    g2d.translate(pf.getImageableX(), pf.getImageableY());
    g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

    int pageWidth = (int) pf.getImageableWidth();
    int y = 20;

    // === Copy Type Header ===
    if (isKitchenCopy) {
        g2d.setFont(new Font("SansSerif", Font.BOLD, 14));
        g2d.setColor(Color.RED);
        drawCenteredString(g2d, "*** KITCHEN COPY ***", pageWidth, y);
        g2d.setColor(Color.BLACK);
        y += 20;
    } else {
        g2d.setFont(new Font("SansSerif", Font.BOLD, 14));
        g2d.setColor(Color.BLUE);
        drawCenteredString(g2d, pendingSync ? "*** CUSTOMER COPY • PENDING HUB SYNC ***"
                : "*** CUSTOMER COPY ***", pageWidth, y);
        g2d.setColor(Color.BLACK);
        y += 20;
    }

    // === Store Header ===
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
    drawCenteredString(g2d, new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date()), pageWidth, y); 
    y += 20;

    // === Order Info ===
    g2d.setFont(new Font("SansSerif", Font.BOLD, 16)); // Larger font for order number
    drawCenteredString(g2d, "ORDER #" + orderNumber, pageWidth, y); 
    y += 25;

    g2d.setFont(new Font("SansSerif", Font.PLAIN, 10));
    if (customerName != null && !customerName.isEmpty()) {
        g2d.drawString("Customer: " + customerName, 10, y); 
        y += 15;
    }

    // === Items Header ===
    g2d.drawLine(10, y, pageWidth - 10, y); y += 12;
    g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
    g2d.drawString("QTY ITEM", 10, y);
    g2d.drawString("AMOUNT", pageWidth - 60, y);
    y += 15;
    g2d.drawLine(10, y, pageWidth - 10, y); y += 8;

    // === Items === USE cartModel INSTEAD of cartGUI ===
    g2d.setFont(new Font("Monospaced", Font.PLAIN, 10));
    for (CartItem item : cartModel.getItems()) { // FIXED: Use cartModel.getItems()
        String left = item.getQuantity() + " x " + item.getProduct().getProductName();
        String right = String.format("R%.2f", item.getProduct().getProductPrice() * item.getQuantity());
        g2d.drawString(left, 10, y);
        g2d.drawString(right, pageWidth - g2d.getFontMetrics().stringWidth(right) - 10, y);
        y += 12;
        
        // Add special instructions or notes for kitchen copy
        if (isKitchenCopy) {
            g2d.setFont(new Font("Monospaced", Font.ITALIC, 8));
            g2d.drawString("  → Prepare immediately", 15, y);
            y += 10;
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 10));
        }
    }
    g2d.drawLine(10, y, pageWidth - 10, y); y += 15;

    // === Total === USE cartModel INSTEAD of cartGUI ===
    g2d.setFont(new Font("SansSerif", Font.BOLD, 12));
    double totalAmount = authoritativeTotal == null ? cartModel.getTotalPrice() : authoritativeTotal;
    String total = String.format("TOTAL: R%.2f", totalAmount);
    g2d.drawString(total, pageWidth - g2d.getFontMetrics().stringWidth(total) - 10, y);
    y += 25;

    // === Payment (Customer Copy Only) ===
    if (!isKitchenCopy) {
        g2d.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2d.drawString("Payment: " + paymentMethod, 10, y);
        y += 20;
    }

    // === Kitchen Instructions (Kitchen Copy Only) ===
    if (isKitchenCopy) {
        g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
        g2d.setColor(Color.RED);
        drawCenteredString(g2d, "*** KITCHEN INSTRUCTIONS ***", pageWidth, y);
        g2d.setColor(Color.BLACK);
        y += 15;
        
        g2d.setFont(new Font("SansSerif", Font.PLAIN, 9));
        g2d.drawString("• Prepare order immediately", 10, y); y += 12;
        g2d.drawString("• Check quality before serving", 10, y); y += 12;
        g2d.drawString("• Notify manager when ready", 10, y); y += 20;
    }

    // === Footer ===
    if (!isKitchenCopy) {
        g2d.setFont(new Font("SansSerif", Font.ITALIC, 9));
        drawCenteredString(g2d, "Thank you for your order!", pageWidth, y); y += 12;
        drawCenteredString(g2d, "Please come again.", pageWidth, y); y += 18;
    }

    // === Order Reference ===
    g2d.setFont(new Font("SansSerif", Font.BOLD, 10));
    if (isKitchenCopy) {
        drawCenteredString(g2d, "KITCHEN ORDER REF: #" + orderNumber, pageWidth, y);
    } else {
        drawCenteredString(g2d, "ORDER REF: #" + orderNumber, pageWidth, y);
    }

    return PAGE_EXISTS;
}

    private void drawCenteredString(Graphics2D g2d, String text, int pageWidth, int y) {
        FontMetrics fm = g2d.getFontMetrics();
        int textWidth = fm.stringWidth(text);
        int x = (pageWidth - textWidth) / 2;
        g2d.drawString(text, x, y);
    }

    // === Method to trigger automatic printing ===
    public void printReceipt() {
        try {
            // Print Customer Copy
            printCopy(false, "Customer Copy");
            
            // Print Kitchen Copy
            printCopy(true, "Kitchen Copy");
            
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Failed to print receipt: " + e.getMessage());
        }
    }

    private void printCopy(boolean kitchenCopy, String copyName) {
        try {
            PrinterJob job = PrinterJob.getPrinterJob();
            
            isKitchenCopy = kitchenCopy;
            job.setPrintable(this);
            
            // Set paper size for receipt (80mm thermal paper)
            Paper paper = new Paper();
            double paperWidth = 80 * 72 / 25.4; // Convert mm to points (72 points per inch)
            double paperHeight = 297 * 72 / 25.4; // A4 height in points
            paper.setSize(paperWidth, paperHeight);
            paper.setImageableArea(5, 5, paperWidth - 10, paperHeight - 10);
            
            PageFormat format = job.defaultPage();
            format.setPaper(paper);
            format.setOrientation(PageFormat.PORTRAIT);
            
            job.setPrintable(this, format);
            
            // Print without dialog - AUTOMATIC PRINTING
            job.print();
            
            System.out.println(copyName + " printed successfully for order: " + orderNumber);
            
        } catch (PrinterException e) {
            System.err.println("Failed to print " + copyName + ": " + e.getMessage());
            // Continue with the other copy even if one fails
        }
    }

    // === Alternative method with delay between copies ===
    public void printReceiptWithDelay() {
        try {
            // Print Customer Copy
            printCopy(false, "Customer Copy");
            
            // Add a small delay to ensure proper printing sequence
            Thread.sleep(1000);
            
            // Print Kitchen Copy
            printCopy(true, "Kitchen Copy");
            
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Failed to print receipt: " + e.getMessage());
        }
    }
}
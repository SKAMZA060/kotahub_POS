/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Models;

/**
 *
 * @author Kamogelo
 */
import java.util.ArrayList;
import java.util.List;

public class Cart {
    
    private final List<CartItem> items;

    public Cart() {
        this.items = new ArrayList<>();
    }

    // Add a product to the cart. If it already exists, increase its quantity.
    public void addItem(Product product, int quantityToAdd) {
        for (CartItem item : items) {
            if (item.getProduct().getProductId() == product.getProductId()) {
                // Product exists in cart, update quantity
                int newQuantity = item.getQuantity() + quantityToAdd;
                item.setQuantity(newQuantity);
                return;
            }
        }
        // Product is new to the cart, add a new CartItem
        items.add(new CartItem(product, quantityToAdd));
    }

    public void removeItem(Product product, int quantityToRemove) {
        for (CartItem item : items) {
            if (item.getProduct().getProductId() == product.getProductId()) {
                int newQuantity = item.getQuantity() - quantityToRemove;
                if (newQuantity <= 0) {
                    // If quantity is zero or less, remove the item completely
                    items.remove(item);
                } else {
                    item.setQuantity(newQuantity);
                }
                break; 
            }
        }
    }

   
    public double getTotalPrice() {
        double total = 0.0;
        for (CartItem item : items) {
            total += item.getSubtotal();
        }
        return total;
    }

    
    public List<CartItem> getItems() {
        return new ArrayList<>(items);
    }

    public void clear() {
        items.clear();
    }

    public void displayCart() {
        if (items.isEmpty()) {
            System.out.println("The cart is empty.");
            return;
        }
        System.out.println("--- Your Cart ---");
        for (CartItem item : items) {
            System.out.println(item);
        }
        System.out.println("-------------------");
        System.out.printf("Total: $%.2f\n", getTotalPrice());
    }
}

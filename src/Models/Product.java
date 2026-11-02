/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Models;

import javax.swing.Icon;
/**
 *
 * @author Kamogelo
 */
public class Product {
    private  int productId;
    private String productName;
    private double productPrice;
    private String productDescription;
    private String productCategory;
    private Icon image;
    private String imageUrl;
    private String barcode;

    /**
     * True for a made-to-order meal.
     *
     * <p>A meal has no shelf quantity and is assembled from materials by the Hub at the moment of
     * sale, so the till must not offer "stock on hand" for it or block a sale on quantity. It is a
     * presentation distinction only - the Hub does all the ingredient work.
     */
    private boolean prepared;

    public boolean canBeMade(int quantity) {
        return quantity > 0;
    }
    
    public Product(int productId, String productName, double productPrice, String productDescription, String productCategory, Icon image) {
        this.productId = productId;
        this.productName = productName;
        this.productPrice = productPrice;
        this.productDescription = productDescription;
        this.productCategory = productCategory;
        this.image = image;
    }

    public Product(int productId, String productName, double productPrice, String productCategory, Icon image) {
        this.productId = productId;
        this.productName = productName;
        this.productPrice = productPrice;
        this.productCategory = productCategory;
        this.image = image;
    }

    public double getProductPrice() {
        return productPrice;
    }

    public void setProductPrice(double productPrice) {
        this.productPrice = productPrice;
    }

    public Product() {
    }

    public int getProductId() {
        return productId;
    }

    public void setProductId(int productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getProductDescription() {
        return productDescription;
    }

    public void setProductDescription(String productDescription) {
        this.productDescription = productDescription;
    }

    public String getProductCategory() {
        return productCategory;
    }

    public void setProductCategory(String productCategory) {
        this.productCategory = productCategory;
    }

    public Icon getImage() {
        return image;
    }

    public void setImage(Icon image) {
        this.image = image;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getBarcode() {
        return barcode;
    }

    public boolean isPrepared() {
        return prepared;
    }

    public void setPrepared(boolean prepared) {
        this.prepared = prepared;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }
  
}

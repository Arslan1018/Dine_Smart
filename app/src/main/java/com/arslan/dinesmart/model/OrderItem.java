package com.arslan.dinesmart.model;

public class OrderItem {
    public String dishId;
    public String name;
    public int qty;
    public double price;

    // Public no-argument constructor for Firestore
    public OrderItem() {}

    public OrderItem(String dishId, String name, int qty, double price) {
        this.dishId = dishId;
        this.name = name;
        this.qty = qty;
        this.price = price;
    }
}
package com.arslan.dinesmart.model;

import com.google.firebase.Timestamp;

import java.util.ArrayList;
import java.util.List;

public class Order {
    public String id;
    public String userId;
    public String status = "Received";
    public int tableNumber;
    public double total;
    public List<OrderItem> items;
    public Timestamp createdAt;
    public boolean demo = false;

    // Public no-argument constructor for Firestore
    public Order() {
        this.status = "Received";
        this.items = new ArrayList<>();
        this.demo = false;
    }

    public Order(String id, String userId, int tableNumber, double total, List<OrderItem> items, Timestamp createdAt) {
        this.id = id;
        this.userId = userId;
        this.status = "Received";
        this.tableNumber = tableNumber;
        this.total = total;
        this.items = items != null ? items : new ArrayList<>();
        this.createdAt = createdAt;
        this.demo = false;
    }
}
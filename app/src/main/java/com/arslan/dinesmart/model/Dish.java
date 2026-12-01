package com.arslan.dinesmart.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Dish {
    public String id;
    public String name;
    public String category;
    public String description;
    public String imageUrl;
    public double price;
    public int spiceLevel; // 0-3
    public boolean isVeg;
    public boolean available = true;
    public List<String> tags;

    // Public no-argument constructor for Firestore
    public Dish() {
        this.available = true;
        this.tags = new ArrayList<>();
    }

    // Convenience constructor
    public Dish(String name, String category, double price, String description, int spiceLevel, boolean isVeg, String... tags) {
        this.name = name;
        this.category = category;
        this.price = price;
        this.description = description;
        this.spiceLevel = spiceLevel;
        this.isVeg = isVeg;
        this.available = true;
        this.tags = tags != null ? Arrays.asList(tags) : new ArrayList<>();
    }
}
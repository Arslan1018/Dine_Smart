package com.arslan.dinesmart.model;

import java.util.ArrayList;
import java.util.List;

public class User {
    public String uid;
    public String name;
    public String email;
    public String role; // "customer" | "staff" | "owner"
    public List<String> favouriteCategories;

    // Public no-argument constructor for Firestore
    public User() {
        this.favouriteCategories = new ArrayList<>();
    }

    public User(String uid, String name, String email, String role, List<String> favouriteCategories) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.role = role;
        this.favouriteCategories = favouriteCategories != null ? favouriteCategories : new ArrayList<>();
    }
}
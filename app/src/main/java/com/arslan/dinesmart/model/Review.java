package com.arslan.dinesmart.model;

import com.google.firebase.Timestamp;

public class Review {
    public String id;
    public String dishId;
    public String dishName;
    public String userId;
    public int rating;
    public String text;
    public String sentiment = "";
    public Timestamp createdAt;
    public boolean demo = false;

    // Public no-argument constructor for Firestore
    public Review() {}

    public Review(String id, String dishId, String dishName, String userId, int rating, String text, String sentiment, Timestamp createdAt) {
        this.id = id;
        this.dishId = dishId;
        this.dishName = dishName;
        this.userId = userId;
        this.rating = rating;
        this.text = text;
        this.sentiment = sentiment != null ? sentiment : "";
        this.createdAt = createdAt;
        this.demo = false;
    }
}
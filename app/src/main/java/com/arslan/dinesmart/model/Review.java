package com.arslan.dinesmart.model;

import com.google.firebase.Timestamp;

public class Review {
    public String id;
    public String dishId;
    public String userId;
    public int rating;
    public String text;
    public String sentiment;
    public Timestamp createdAt;

    // Public no-argument constructor for Firestore
    public Review() {}

    public Review(String id, String dishId, String userId, int rating, String text, String sentiment, Timestamp createdAt) {
        this.id = id;
        this.dishId = dishId;
        this.userId = userId;
        this.rating = rating;
        this.text = text;
        this.sentiment = sentiment;
        this.createdAt = createdAt;
    }
}
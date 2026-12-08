package com.arslan.dinesmart.model;

import java.util.ArrayList;
import java.util.List;

public class ChatMessage {
    public static final int TYPE_USER = 1;
    public static final int TYPE_BOT = 2;

    private final String message;
    private final int type;
    private final List<Dish> recommendedDishes;
    private final long timestamp;

    public ChatMessage(String message, int type) {
        this(message, type, new ArrayList<>());
    }

    public ChatMessage(String message, int type, List<Dish> recommendedDishes) {
        this.message = message;
        this.type = type;
        this.recommendedDishes = recommendedDishes != null ? recommendedDishes : new ArrayList<>();
        this.timestamp = System.currentTimeMillis();
    }

    public String getMessage() {
        return message;
    }

    public int getType() {
        return type;
    }

    public List<Dish> getRecommendedDishes() {
        return recommendedDishes;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
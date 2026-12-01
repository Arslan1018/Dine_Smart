package com.arslan.dinesmart.util;

import android.util.Log;

import com.arslan.dinesmart.model.Dish;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class SeedData {

    private static final String TAG = "DineSmart";

    public static void seedMenu(Runnable onDone, Consumer<String> onError) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("menu").get().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult() != null) {
                if (!task.getResult().isEmpty()) {
                    Log.d(TAG, "Menu already seeded, skipping");
                    if (onError != null) {
                        onError.accept("Menu already seeded");
                    }
                    return;
                }

                // Prepare 20 dishes for demo restaurant "Spice Garden"
                List<Dish> dishes = new ArrayList<>();

                // Desi
                Dish d1 = new Dish("Chicken Biryani", "Desi", 650.0, "Traditional aromatic basmati rice cooked with tender chicken pieces and special spices.", 2, false, "chicken", "spicy", "rice", "desi");
                d1.imageUrl = "https://images.unsplash.com/photo-1563379091339-03b21ab4a4f8?w=500&auto=format&fit=crop";
                dishes.add(d1);

                Dish d2 = new Dish("Mutton Karahi", "Desi", 1450.0, "Fresh mutton cooked in a traditional iron karahi with tomatoes, green chillies, and ginger.", 3, false, "mutton", "spicy", "desi");
                d2.imageUrl = "https://images.unsplash.com/photo-1603894584373-5ac82b2ae398?w=500&auto=format&fit=crop";
                dishes.add(d2);

                Dish d3 = new Dish("Butter Chicken", "Desi", 950.0, "Juicy chicken tikka pieces simmered in a creamy tomato-butter gravy.", 1, false, "chicken", "creamy", "desi");
                d3.imageUrl = "https://images.unsplash.com/photo-1588166524941-3bf61a9c41db?w=500&auto=format&fit=crop";
                dishes.add(d3);

                Dish d4 = new Dish("Daal Makhani", "Desi", 450.0, "Slow-cooked black lentils enriched with butter, cream, and fragrant spices.", 1, true, "vegetarian", "desi", "lentils");
                d4.imageUrl = "https://images.unsplash.com/photo-1546833999-b9f581a1996d?w=500&auto=format&fit=crop";
                dishes.add(d4);

                Dish d5 = new Dish("Palak Paneer", "Desi", 520.0, "Cottage cheese cubes gently cooked in a smooth, spiced spinach gravy.", 1, true, "vegetarian", "desi", "paneer");
                d5.imageUrl = "https://images.unsplash.com/photo-1610192244261-3f33de3f55e4?w=500&auto=format&fit=crop";
                dishes.add(d5);

                // Burgers
                Dish d6 = new Dish("Zinger Burger", "Burgers", 550.0, "Crispy fried chicken breast fillet topped with mayo and fresh lettuce in a sesame bun.", 1, false, "chicken", "burger", "crispy");
                d6.imageUrl = "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=500&auto=format&fit=crop";
                dishes.add(d6);

                Dish d7 = new Dish("Smash Beef Burger", "Burgers", 750.0, "Double juicy smashed beef patties with melted cheddar cheese and house secret sauce.", 1, false, "beef", "burger");
                d7.imageUrl = "https://images.unsplash.com/photo-1586190848861-99aa4a171e90?w=500&auto=format&fit=crop";
                dishes.add(d7);

                Dish d8 = new Dish("Veggie Deluxe Burger", "Burgers", 480.0, "Crispy vegetable & potato patty topped with cheese, pickles, and tangy sauce.", 0, true, "vegetarian", "burger");
                d8.imageUrl = "https://images.unsplash.com/photo-1520072959219-c595dc870360?w=500&auto=format&fit=crop";
                dishes.add(d8);

                // Pizza
                Dish d9 = new Dish("Chicken Tikka Pizza", "Pizza", 1200.0, "Topped with spiced chicken tikka, red onions, capsicum, and mozzarella cheese.", 2, false, "chicken", "spicy", "pizza");
                d9.imageUrl = "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=500&auto=format&fit=crop";
                dishes.add(d9);

                Dish d10 = new Dish("Pepperoni Feast Pizza", "Pizza", 1400.0, "Loaded with beef pepperoni slices, rich tomato sauce, and double mozzarella cheese.", 1, false, "beef", "pizza");
                d10.imageUrl = "https://images.unsplash.com/photo-1628840042765-356cda07504e?w=500&auto=format&fit=crop";
                dishes.add(d10);

                Dish d11 = new Dish("Margherita Pizza", "Pizza", 950.0, "Classic Neapolitan style pizza with fresh tomato sauce, basil, and mozzarella.", 0, true, "vegetarian", "pizza", "cheese");
                d11.imageUrl = "https://images.unsplash.com/photo-1604382355076-af4b0eb60143?w=500&auto=format&fit=crop";
                dishes.add(d11);

                // Sides
                Dish d12 = new Dish("Garlic Naan", "Sides", 120.0, "Freshly baked tandoori naan brushed with garlic butter and cilantro.", 0, true, "vegetarian", "sides", "bread");
                d12.imageUrl = "https://images.unsplash.com/photo-1626074353765-517a681e40be?w=500&auto=format&fit=crop";
                dishes.add(d12);

                Dish d13 = new Dish("French Fries", "Sides", 250.0, "Golden crispy potato fries seasoned with salt and spices.", 0, true, "vegetarian", "sides", "snack");
                d13.imageUrl = "https://images.unsplash.com/photo-1573080496219-bb080dd4f877?w=500&auto=format&fit=crop";
                dishes.add(d13);

                Dish d14 = new Dish("Chicken Wings", "Sides", 450.0, "Spicy buffalo glazed chicken wings served with dip.", 3, false, "chicken", "spicy", "sides");
                d14.imageUrl = "https://images.unsplash.com/photo-1567620832903-9fc6debc209f?w=500&auto=format&fit=crop";
                dishes.add(d14);

                // Drinks
                Dish d15 = new Dish("Mango Lassi", "Drinks", 220.0, "Refreshing yogurt-based drink blended with sweet mango pulp.", 0, true, "vegetarian", "drink", "sweet");
                d15.imageUrl = "https://images.unsplash.com/photo-1546173159-315724a31696?w=500&auto=format&fit=crop";
                dishes.add(d15);

                Dish d16 = new Dish("Mint Margaritta", "Drinks", 200.0, "Chilled sparkling drink blended with fresh mint leaves and lemon juice.", 0, true, "vegetarian", "drink");
                d16.imageUrl = "https://images.unsplash.com/photo-1513558161293-cdaf765ed2fd?w=500&auto=format&fit=crop";
                dishes.add(d16);

                Dish d17 = new Dish("Fresh Soft Drink", "Drinks", 100.0, "Chilled canned soda of your choice.", 0, true, "vegetarian", "drink");
                d17.imageUrl = "https://images.unsplash.com/photo-1622483767028-3f66f32aef97?w=500&auto=format&fit=crop";
                dishes.add(d17);

                // Desserts
                Dish d18 = new Dish("Gulab Jamun (2 pcs)", "Desserts", 200.0, "Warm, soft milk dumplings soaked in cardamom-flavored sugar syrup.", 0, true, "vegetarian", "dessert", "sweet");
                d18.imageUrl = "https://images.unsplash.com/photo-1601050690597-df0568f70950?w=500&auto=format&fit=crop";
                dishes.add(d18);

                Dish d19 = new Dish("Kheer", "Desserts", 250.0, "Traditional rice pudding garnished with almonds and pistachios.", 0, true, "vegetarian", "dessert", "sweet");
                d19.imageUrl = "https://images.unsplash.com/photo-1578985545062-69928b1d9587?w=500&auto=format&fit=crop";
                dishes.add(d19);

                Dish d20 = new Dish("Chocolate Lava Cake", "Desserts", 450.0, "Warm chocolate cake with a molten chocolate center served with vanilla ice cream.", 0, true, "vegetarian", "dessert", "sweet");
                d20.imageUrl = "https://images.unsplash.com/photo-1606313564200-e75d5e30476c?w=500&auto=format&fit=crop";
                dishes.add(d20);

                WriteBatch batch = db.batch();
                for (Dish dish : dishes) {
                    DocumentReference docRef = db.collection("menu").document();
                    dish.id = docRef.getId();
                    batch.set(docRef, dish);
                }

                batch.commit()
                        .addOnSuccessListener(aVoid -> {
                            Log.d(TAG, "Menu successfully seeded with " + dishes.size() + " items!");
                            if (onDone != null) onDone.run();
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "Firestore error seeding menu: " + e.getMessage());
                            if (onError != null) onError.accept("Error: " + e.getMessage());
                        });
            } else {
                String err = task.getException() != null ? task.getException().getMessage() : "Firestore error reading menu collection";
                Log.e(TAG, err);
                if (onError != null) onError.accept(err);
            }
        });
    }
}
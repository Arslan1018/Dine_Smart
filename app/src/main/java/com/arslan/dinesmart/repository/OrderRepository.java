package com.arslan.dinesmart.repository;

import android.util.Log;

import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.util.Cart;
import com.arslan.dinesmart.util.Session;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;

public class OrderRepository {

    private static final String TAG = "DineSmart";

    public interface OrderCallback {
        void onSuccess(String orderId);
        void onFailure(String errorMessage);
    }

    public static void placeOrder(OrderCallback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (callback != null) callback.onFailure("User not logged in");
            return;
        }

        int tableNumber = Session.getInstance().tableNumber;

        List<OrderItem> items = Cart.getInstance().getItems();
        if (items == null || items.isEmpty()) {
            if (callback != null) callback.onFailure("Cart is empty");
            return;
        }

        double total = Cart.getInstance().getTotal();

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference docRef = db.collection("orders").document();
        String orderId = docRef.getId();

        Order order = new Order(
                orderId,
                user.getUid(),
                tableNumber,
                total,
                items,
                Timestamp.now()
        );

        docRef.set(order)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Order placed successfully with ID: " + orderId);
                    Cart.getInstance().clear();
                    if (callback != null) callback.onSuccess(orderId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore error placing order: " + e.getMessage());
                    if (callback != null) callback.onFailure(e.getMessage());
                });
    }
}
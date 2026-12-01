package com.arslan.dinesmart.util;

import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.OrderItem;

import java.util.ArrayList;
import java.util.List;

public class Session {
    private static Session instance;

    public int tableNumber = 0;
    public String userId = "";
    public String userName = "";
    public List<OrderItem> cartItems = new ArrayList<>();

    private Session() {}

    public static synchronized Session getInstance() {
        if (instance == null) {
            instance = new Session();
        }
        return instance;
    }

    public void addToCart(Dish dish) {
        if (dish == null) return;

        for (OrderItem item : cartItems) {
            if (item.dishId != null && item.dishId.equals(dish.id)) {
                item.qty++;
                return;
            }
        }

        OrderItem newItem = new OrderItem(dish.id, dish.name, 1, dish.price);
        cartItems.add(newItem);
    }

    public int getCartCount() {
        int count = 0;
        for (OrderItem item : cartItems) {
            count += item.qty;
        }
        return count;
    }

    public double getCartTotal() {
        double total = 0;
        for (OrderItem item : cartItems) {
            total += (item.price * item.qty);
        }
        return total;
    }

    public void clear() {
        tableNumber = 0;
        userId = "";
        userName = "";
        cartItems.clear();
    }
}
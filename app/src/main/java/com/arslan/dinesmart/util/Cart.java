package com.arslan.dinesmart.util;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.OrderItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Cart {

    private static Cart instance;

    private final Map<String, OrderItem> items = new LinkedHashMap<>();
    private final MutableLiveData<Integer> cartCountLiveData = new MutableLiveData<>(0);

    private Cart() {}

    public static synchronized Cart getInstance() {
        if (instance == null) {
            instance = new Cart();
        }
        return instance;
    }

    public LiveData<Integer> getCartCountLiveData() {
        return cartCountLiveData;
    }

    public synchronized void add(Dish dish) {
        if (dish == null || dish.id == null) return;

        if (items.containsKey(dish.id)) {
            OrderItem item = items.get(dish.id);
            if (item != null) {
                item.qty++;
            }
        } else {
            OrderItem newItem = new OrderItem(dish.id, dish.name, 1, dish.price);
            items.put(dish.id, newItem);
        }
        notifyChanges();
    }

    public synchronized void increase(String dishId) {
        if (dishId == null) return;
        if (items.containsKey(dishId)) {
            OrderItem item = items.get(dishId);
            if (item != null) {
                item.qty++;
                notifyChanges();
            }
        }
    }

    public synchronized void decrease(String dishId) {
        if (dishId == null) return;
        if (items.containsKey(dishId)) {
            OrderItem item = items.get(dishId);
            if (item != null) {
                item.qty--;
                if (item.qty <= 0) {
                    items.remove(dishId);
                }
                notifyChanges();
            }
        }
    }

    public synchronized void remove(String dishId) {
        if (dishId == null) return;
        if (items.containsKey(dishId)) {
            items.remove(dishId);
            notifyChanges();
        }
    }

    public synchronized void clear() {
        items.clear();
        notifyChanges();
    }

    public synchronized List<OrderItem> getItems() {
        return new ArrayList<>(items.values());
    }

    public synchronized double getTotal() {
        double total = 0;
        for (OrderItem item : items.values()) {
            total += (item.price * item.qty);
        }
        return total;
    }

    public synchronized int getCount() {
        int count = 0;
        for (OrderItem item : items.values()) {
            count += item.qty;
        }
        return count;
    }

    private void notifyChanges() {
        cartCountLiveData.postValue(getCount());
    }
}
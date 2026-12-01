package com.arslan.dinesmart.repository;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.arslan.dinesmart.model.Dish;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class MenuRepository {

    private static final String TAG = "DineSmart";
    private final FirebaseFirestore db;
    private final MutableLiveData<List<Dish>> menuLiveData;
    private ListenerRegistration listenerRegistration;

    public MenuRepository() {
        db = FirebaseFirestore.getInstance();
        menuLiveData = new MutableLiveData<>();
    }

    public LiveData<List<Dish>> getMenuLiveData() {
        if (listenerRegistration == null) {
            listenerRegistration = db.collection("menu")
                    .addSnapshotListener((snapshots, error) -> {
                        if (error != null) {
                            Log.e(TAG, "Firestore menu listen failed: " + error.getMessage());
                            return;
                        }

                        if (snapshots != null) {
                            List<Dish> dishList = new ArrayList<>();
                            for (QueryDocumentSnapshot doc : snapshots) {
                                Dish dish = doc.toObject(Dish.class);
                                dish.id = doc.getId();
                                dishList.add(dish);
                            }
                            menuLiveData.setValue(dishList);
                        }
                    });
        }
        return menuLiveData;
    }

    public void removeListener() {
        if (listenerRegistration != null) {
            listenerRegistration.remove();
            listenerRegistration = null;
        }
    }
}
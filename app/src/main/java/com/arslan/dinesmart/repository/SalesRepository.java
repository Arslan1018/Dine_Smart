package com.arslan.dinesmart.repository;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.Calendar;

public class SalesRepository {

    private final FirebaseFirestore db;

    public SalesRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    public Task<QuerySnapshot> fetchOrdersLast180Days() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -180);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        Timestamp oneEightyDaysAgo = new Timestamp(cal.getTime());

        return db.collection("orders")
                .whereGreaterThan("createdAt", oneEightyDaysAgo)
                .get();
    }
}
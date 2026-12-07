package com.arslan.dinesmart.view;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Order;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class OrderHistoryActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";

    private RecyclerView rvOrderHistory;
    private View layoutEmptyHistory;
    private ProgressBar progressBar;

    private OrderHistoryAdapter adapter;
    private FirebaseFirestore db;
    private ListenerRegistration historyListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_history);

        db = FirebaseFirestore.getInstance();

        rvOrderHistory = findViewById(R.id.rvOrderHistory);
        layoutEmptyHistory = findViewById(R.id.layoutEmptyHistory);
        progressBar = findViewById(R.id.progressBar);

        rvOrderHistory.setLayoutManager(new LinearLayoutManager(this));
        adapter = new OrderHistoryAdapter(new OrderHistoryAdapter.OnOrderClickListener() {
            @Override
            public void onOrderClick(Order order) {
                Intent intent = new Intent(OrderHistoryActivity.this, OrderStatusActivity.class);
                intent.putExtra("orderId", order.id);
                startActivity(intent);
            }

            @Override
            public void onRateClick(Order order) {
                Intent intent = new Intent(OrderHistoryActivity.this, ReviewActivity.class);
                intent.putExtra("orderId", order.id);
                startActivity(intent);
            }
        });
        rvOrderHistory.setAdapter(adapter);

        loadOrderHistory();
    }

    private void loadOrderHistory() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        // Query by userId (no composite index required), sort in Java
        historyListener = db.collection("orders")
                .whereEqualTo("userId", uid)
                .addSnapshotListener((snapshots, e) -> {
                    progressBar.setVisibility(View.GONE);

                    if (e != null) {
                        Log.e(TAG, "Error loading order history: " + e.getMessage(), e);
                        Toast.makeText(OrderHistoryActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        if (adapter.getItemCount() == 0) {
                            rvOrderHistory.setVisibility(View.GONE);
                            layoutEmptyHistory.setVisibility(View.VISIBLE);
                        }
                        return;
                    }

                    if (snapshots != null) {
                        List<Order> orderList = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : snapshots) {
                            try {
                                Order order = doc.toObject(Order.class);
                                order.id = doc.getId();
                                orderList.add(order);
                            } catch (Exception ex) {
                                Log.e(TAG, "Error parsing order doc: " + ex.getMessage(), ex);
                            }
                        }

                        // Sort newest first (createdAt descending)
                        Collections.sort(orderList, (o1, o2) -> {
                            if (o1.createdAt == null && o2.createdAt == null) return 0;
                            if (o1.createdAt == null) return 1;
                            if (o2.createdAt == null) return -1;
                            return o2.createdAt.compareTo(o1.createdAt);
                        });

                        if (orderList.isEmpty()) {
                            rvOrderHistory.setVisibility(View.GONE);
                            layoutEmptyHistory.setVisibility(View.VISIBLE);
                        } else {
                            layoutEmptyHistory.setVisibility(View.GONE);
                            rvOrderHistory.setVisibility(View.VISIBLE);
                            adapter.setOrders(orderList);
                        }
                    }
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (historyListener != null) {
            historyListener.remove();
            historyListener = null;
        }
    }
}
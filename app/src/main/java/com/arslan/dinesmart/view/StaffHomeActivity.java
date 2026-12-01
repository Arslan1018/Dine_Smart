package com.arslan.dinesmart.view;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Order;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class StaffHomeActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";
    private TextView tvWelcomeName, tvOrderCount;
    private Button btnLogout;
    private RecyclerView rvStaffOrders;
    private View layoutEmptyOrders;
    private ProgressBar progressBar;

    private StaffOrderAdapter adapter;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private ListenerRegistration ordersListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_staff_home);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        tvWelcomeName = findViewById(R.id.tvWelcomeName);
        tvOrderCount = findViewById(R.id.tvOrderCount);
        btnLogout = findViewById(R.id.btnLogout);
        rvStaffOrders = findViewById(R.id.rvStaffOrders);
        layoutEmptyOrders = findViewById(R.id.layoutEmptyOrders);
        progressBar = findViewById(R.id.progressBar);

        btnLogout.setOnClickListener(v -> logout());

        // Setup RecyclerView & Adapter
        rvStaffOrders.setLayoutManager(new LinearLayoutManager(this));
        adapter = new StaffOrderAdapter(
                order -> {
                    // Track Live Order
                    Intent intent = new Intent(StaffHomeActivity.this, OrderStatusActivity.class);
                    intent.putExtra("orderId", order.id);
                    startActivity(intent);
                },
                (order, nextStatus) -> updateOrderStatus(order, nextStatus)
        );
        rvStaffOrders.setAdapter(adapter);

        loadUserData();
        listenToPendingOrders();
    }

    private void loadUserData() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            logout();
            return;
        }

        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("name");
                        String role = documentSnapshot.getString("role");
                        tvWelcomeName.setText("Welcome, " + (name != null ? name : "Staff Member") + " (" + (role != null ? role : "staff") + ")!");
                    } else {
                        tvWelcomeName.setText("Welcome, Staff Member!");
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore error fetching staff data: " + e.getMessage());
                    tvWelcomeName.setText("Welcome, Staff Member!");
                });
    }

    private void listenToPendingOrders() {
        progressBar.setVisibility(View.VISIBLE);

        ordersListener = db.collection("orders")
                .addSnapshotListener((snapshots, e) -> {
                    progressBar.setVisibility(View.GONE);

                    if (e != null) {
                        Log.e(TAG, "Error loading staff orders: " + e.getMessage(), e);
                        Toast.makeText(StaffHomeActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        return;
                    }

                    if (snapshots != null) {
                        List<Order> orderList = new ArrayList<>();
                        int pendingCount = 0;

                        for (QueryDocumentSnapshot doc : snapshots) {
                            try {
                                Order order = doc.toObject(Order.class);
                                order.id = doc.getId();
                                orderList.add(order);

                                String status = order.status != null ? order.status.trim() : "Received";
                                if (!status.equalsIgnoreCase("Served")) {
                                    pendingCount++;
                                }
                            } catch (Exception ex) {
                                Log.e(TAG, "Error parsing order doc: " + ex.getMessage(), ex);
                            }
                        }

                        // Sort: Active pending orders first (Received/Preparing/Ready), newest first
                        Collections.sort(orderList, (o1, o2) -> {
                            boolean o1Served = "Served".equalsIgnoreCase(o1.status);
                            boolean o2Served = "Served".equalsIgnoreCase(o2.status);

                            if (o1Served != o2Served) {
                                return o1Served ? 1 : -1;
                            }

                            if (o1.createdAt == null && o2.createdAt == null) return 0;
                            if (o1.createdAt == null) return 1;
                            if (o2.createdAt == null) return -1;
                            return o2.createdAt.compareTo(o1.createdAt);
                        });

                        tvOrderCount.setText(pendingCount + (pendingCount == 1 ? " Pending Order" : " Pending Orders"));

                        if (orderList.isEmpty()) {
                            rvStaffOrders.setVisibility(View.GONE);
                            layoutEmptyOrders.setVisibility(View.VISIBLE);
                        } else {
                            layoutEmptyOrders.setVisibility(View.GONE);
                            rvStaffOrders.setVisibility(View.VISIBLE);
                            adapter.setOrders(orderList);
                        }
                    }
                });
    }

    private void updateOrderStatus(Order order, String nextStatus) {
        if (order == null || order.id == null) return;

        db.collection("orders").document(order.id)
                .update("status", nextStatus)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(StaffHomeActivity.this, "Order #" + order.id.substring(0, Math.min(6, order.id.length())) + " updated to " + nextStatus, Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating status: " + e.getMessage());
                    Toast.makeText(StaffHomeActivity.this, "Failed to update status: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void logout() {
        mAuth.signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ordersListener != null) {
            ordersListener.remove();
            ordersListener = null;
        }
    }
}
package com.arslan.dinesmart.view;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class OrderStatusActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";

    private TextView tvStatusTable, tvOrderId, tvOrderDate, tvOrderItemsList, tvOrderTotal;
    private TextView tvStep1Num, tvStep1Text;
    private TextView tvStep2Num, tvStep2Text;
    private TextView tvStep3Num, tvStep3Text;
    private TextView tvStep4Num, tvStep4Text;

    private String orderId;
    private ListenerRegistration orderListener;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_order_status);

        db = FirebaseFirestore.getInstance();

        orderId = getIntent().getStringExtra("orderId");

        tvStatusTable = findViewById(R.id.tvStatusTable);
        tvOrderId = findViewById(R.id.tvOrderId);
        tvOrderDate = findViewById(R.id.tvOrderDate);
        tvOrderItemsList = findViewById(R.id.tvOrderItemsList);
        tvOrderTotal = findViewById(R.id.tvOrderTotal);

        tvStep1Num = findViewById(R.id.tvStep1Num);
        tvStep1Text = findViewById(R.id.tvStep1Text);
        tvStep2Num = findViewById(R.id.tvStep2Num);
        tvStep2Text = findViewById(R.id.tvStep2Text);
        tvStep3Num = findViewById(R.id.tvStep3Num);
        tvStep3Text = findViewById(R.id.tvStep3Text);
        tvStep4Num = findViewById(R.id.tvStep4Num);
        tvStep4Text = findViewById(R.id.tvStep4Text);

        Button btnBackToMenu = findViewById(R.id.btnBackToMenu);
        Button btnRateMeal = findViewById(R.id.btnRateMeal);

        btnBackToMenu.setOnClickListener(v -> {
            Intent intent = new Intent(OrderStatusActivity.this, MenuActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        if (btnRateMeal != null) {
            btnRateMeal.setOnClickListener(v -> {
                Intent intent = new Intent(OrderStatusActivity.this, ReviewActivity.class);
                intent.putExtra("orderId", orderId);
                startActivity(intent);
            });
        }

        if (orderId == null || orderId.isEmpty()) {
            Toast.makeText(this, "Order ID missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        listenToOrder();
    }

    private void listenToOrder() {
        orderListener = db.collection("orders").document(orderId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Snapshot listener error: " + error.getMessage());
                        return;
                    }

                    if (snapshot != null && snapshot.exists()) {
                        Order order = snapshot.toObject(Order.class);
                        if (order != null) {
                            updateUI(order);
                        }
                    } else {
                        Log.e(TAG, "Order snapshot does not exist");
                    }
                });
    }

    private void updateUI(Order order) {
        if (order.tableNumber > 0) {
            tvStatusTable.setText("Table #" + order.tableNumber);
        } else {
            tvStatusTable.setText("Menu Order");
        }
        tvOrderId.setText("Order ID: #" + order.id);

        if (order.createdAt != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());
            tvOrderDate.setText("Placed: " + sdf.format(order.createdAt.toDate()));
        }

        tvOrderTotal.setText("Rs " + (int) order.total);

        // Build Items Summary
        StringBuilder sb = new StringBuilder();
        if (order.items != null) {
            for (OrderItem item : order.items) {
                sb.append("• ").append(item.name)
                        .append(" x").append(item.qty)
                        .append("  (Rs ").append((int) (item.price * item.qty)).append(")\n");
            }
        }
        tvOrderItemsList.setText(sb.toString().trim());

        // Update 4-Step Progress Indicator
        String status = order.status != null ? order.status.trim() : "Received";
        updateProgressSteps(status);

        Button btnRateMeal = findViewById(R.id.btnRateMeal);
        if (btnRateMeal != null) {
            if ("Served".equalsIgnoreCase(status)) {
                btnRateMeal.setVisibility(View.VISIBLE);
            } else {
                btnRateMeal.setVisibility(View.GONE);
            }
        }
    }

    private void updateProgressSteps(String status) {
        int step = 1;
        if (status.equalsIgnoreCase("Preparing")) {
            step = 2;
        } else if (status.equalsIgnoreCase("Ready")) {
            step = 3;
        } else if (status.equalsIgnoreCase("Served")) {
            step = 4;
        }

        setStepStyle(tvStep1Num, tvStep1Text, step >= 1);
        setStepStyle(tvStep2Num, tvStep2Text, step >= 2);
        setStepStyle(tvStep3Num, tvStep3Text, step >= 3);
        setStepStyle(tvStep4Num, tvStep4Text, step >= 4);
    }

    private void setStepStyle(TextView numView, TextView textView, boolean active) {
        if (active) {
            numView.setBackgroundColor(Color.parseColor("#4CAF50")); // Active Green
            numView.setTextColor(Color.WHITE);
            textView.setTextColor(Color.parseColor("#4CAF50"));
            textView.setTypeface(null, Typeface.BOLD);
        } else {
            numView.setBackgroundColor(Color.parseColor("#9E9E9E")); // Inactive Gray
            numView.setTextColor(Color.WHITE);
            textView.setTextColor(Color.parseColor("#9CA3AF"));
            textView.setTypeface(null, Typeface.NORMAL);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (orderListener != null) {
            orderListener.remove();
            orderListener = null;
        }
    }
}
package com.arslan.dinesmart.view;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.model.Review;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class ReviewActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";

    private ImageButton btnBack;
    private ProgressBar progressBarLoading;
    private View layoutAlreadyReviewed, layoutContent;
    private RecyclerView rvDishReviews;
    private Button btnSubmitReviews;

    private String orderId;
    private Order currentOrder;
    private DishReviewAdapter adapter;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_review);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        orderId = getIntent().getStringExtra("orderId");

        btnBack = findViewById(R.id.btnBack);
        progressBarLoading = findViewById(R.id.progressBarLoading);
        layoutAlreadyReviewed = findViewById(R.id.layoutAlreadyReviewed);
        layoutContent = findViewById(R.id.layoutContent);
        rvDishReviews = findViewById(R.id.rvDishReviews);
        btnSubmitReviews = findViewById(R.id.btnSubmitReviews);

        btnBack.setOnClickListener(v -> finish());

        rvDishReviews.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DishReviewAdapter();
        rvDishReviews.setAdapter(adapter);

        btnSubmitReviews.setOnClickListener(v -> submitReviews());

        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (orderId == null || orderId.isEmpty()) {
            Toast.makeText(this, "Order ID missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadOrderAndCheckReviews();
    }

    private void loadOrderAndCheckReviews() {
        progressBarLoading.setVisibility(View.VISIBLE);
        layoutAlreadyReviewed.setVisibility(View.GONE);
        layoutContent.setVisibility(View.GONE);

        db.collection("orders").document(orderId).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        currentOrder = doc.toObject(Order.class);
                        if (currentOrder != null) {
                            currentOrder.id = doc.getId();
                            checkIfAlreadyReviewed();
                        } else {
                            showError("Failed to parse order details");
                        }
                    } else {
                        showError("Order not found");
                    }
                })
                .addOnFailureListener(e -> showError("Error loading order: " + e.getMessage()));
    }

    private void checkIfAlreadyReviewed() {
        if (currentOrder == null || currentOrder.items == null || currentOrder.items.isEmpty()) {
            showError("Order has no items");
            return;
        }

        List<OrderItem> items = currentOrder.items;
        AtomicBoolean hasReview = new AtomicBoolean(false);
        AtomicInteger checksDone = new AtomicInteger(0);

        for (OrderItem item : items) {
            String docId = orderId + "_" + item.dishId;
            db.collection("reviews").document(docId).get()
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                            hasReview.set(true);
                        }

                        int done = checksDone.incrementAndGet();
                        if (done == items.size()) {
                            progressBarLoading.setVisibility(View.GONE);
                            if (hasReview.get()) {
                                Toast.makeText(ReviewActivity.this, "Already reviewed", Toast.LENGTH_SHORT).show();
                                layoutAlreadyReviewed.setVisibility(View.VISIBLE);
                                layoutContent.setVisibility(View.GONE);
                            } else {
                                layoutAlreadyReviewed.setVisibility(View.GONE);
                                layoutContent.setVisibility(View.VISIBLE);
                                adapter.setItems(items);
                            }
                        }
                    });
        }
    }

    private void submitReviews() {
        if (currentOrder == null || currentOrder.items == null || currentOrder.items.isEmpty()) {
            return;
        }

        btnSubmitReviews.setEnabled(false);
        progressBarLoading.setVisibility(View.VISIBLE);

        WriteBatch batch = db.batch();
        String uid = currentUser != null ? currentUser.getUid() : "anonymous";
        Timestamp now = Timestamp.now();

        for (OrderItem item : currentOrder.items) {
            String docId = orderId + "_" + item.dishId;
            int rating = Math.round(adapter.getRatingForDish(item.dishId));
            String text = adapter.getCommentForDish(item.dishId);

            Review review = new Review(
                    docId,
                    item.dishId,
                    item.name,
                    uid,
                    rating,
                    text,
                    "",
                    now
            );

            batch.set(db.collection("reviews").document(docId), review);
        }

        batch.commit()
                .addOnSuccessListener(aVoid -> {
                    progressBarLoading.setVisibility(View.GONE);
                    Toast.makeText(ReviewActivity.this, "Thank you for your review!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    progressBarLoading.setVisibility(View.GONE);
                    btnSubmitReviews.setEnabled(true);
                    Log.e(TAG, "Error submitting reviews: " + e.getMessage());
                    Toast.makeText(ReviewActivity.this, "Failed to submit reviews: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void showError(String message) {
        progressBarLoading.setVisibility(View.GONE);
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        finish();
    }
}
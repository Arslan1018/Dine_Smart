package com.arslan.dinesmart.view;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.util.ChatbotSelfTest;
import com.arslan.dinesmart.util.DemoDataGenerator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OwnerHomeActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";

    private TextView tvWelcomeName;
    private TextView tvTotalRevenue, tvTotalOrders, tvPendingOrders, tvCompletedOrders, tvTotalMenuItems;
    private Button btnAddDish, btnViewMenu, btnLogout, btnGenerateDemo, btnDeleteDemo, btnSalesDashboard, btnAiInsights;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private ListenerRegistration ordersListener;
    private ListenerRegistration dishesListener;

    private ActivityResultLauncher<String> imagePickerLauncher;
    private String selectedImageBase64 = null;
    private ImageView activeIvDishPreview = null;
    private View activeCardImagePreview = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_owner_home);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        processSelectedImageUri(uri);
                    }
                }
        );

        tvWelcomeName = findViewById(R.id.tvWelcomeName);
        tvTotalRevenue = findViewById(R.id.tvTotalRevenue);
        tvTotalOrders = findViewById(R.id.tvTotalOrders);
        tvPendingOrders = findViewById(R.id.tvPendingOrders);
        tvCompletedOrders = findViewById(R.id.tvCompletedOrders);
        tvTotalMenuItems = findViewById(R.id.tvTotalMenuItems);

        btnAddDish = findViewById(R.id.btnAddDish);
        btnViewMenu = findViewById(R.id.btnViewMenu);
        btnLogout = findViewById(R.id.btnLogout);
        btnSalesDashboard = findViewById(R.id.btnSalesDashboard);
        btnAiInsights = findViewById(R.id.btnAiInsights);
        btnGenerateDemo = findViewById(R.id.btnGenerateDemo);
        btnDeleteDemo = findViewById(R.id.btnDeleteDemo);

        btnLogout.setOnClickListener(v -> logout());

        btnAddDish.setOnClickListener(v -> showAddDishDialog());

        btnViewMenu.setOnClickListener(v -> {
            startActivity(new Intent(OwnerHomeActivity.this, MenuActivity.class));
        });

        if (btnSalesDashboard != null) {
            btnSalesDashboard.setOnClickListener(v -> {
                startActivity(new Intent(OwnerHomeActivity.this, SalesDashboardActivity.class));
            });
        }

        if (btnAiInsights != null) {
            btnAiInsights.setOnClickListener(v -> {
                startActivity(new Intent(OwnerHomeActivity.this, AiInsightsActivity.class));
            });
        }

        if (btnGenerateDemo != null) {
            btnGenerateDemo.setOnClickListener(v -> showGenerateDemoConfirmation());
        }

        if (btnDeleteDemo != null) {
            btnDeleteDemo.setOnClickListener(v -> showDeleteDemoConfirmation());
        }

        Button btnRunSelfTest = findViewById(R.id.btnRunSelfTest);
        if (btnRunSelfTest != null) {
            btnRunSelfTest.setOnClickListener(v -> runChatbotSelfTest());
        }

        loadUserData();
        listenToAnalytics();
    }

    private void runChatbotSelfTest() {
        Toast.makeText(this, "Running Chatbot Self-Test...", Toast.LENGTH_SHORT).show();
        db.collection("menu").get().addOnSuccessListener(querySnapshot -> {
            List<Dish> dishes = new ArrayList<>();
            if (querySnapshot != null) {
                for (QueryDocumentSnapshot doc : querySnapshot) {
                    Dish d = doc.toObject(Dish.class);
                    d.id = doc.getId();
                    if (d.available) dishes.add(d);
                }
            }

            ChatbotSelfTest.TestResult res = ChatbotSelfTest.runSelfTest(dishes, null);

            StringBuilder msg = new StringBuilder();
            msg.append("Passed: ").append(res.passed).append("/").append(res.total).append("\n\n");
            if (res.failures.isEmpty()) {
                msg.append("All test cases passed successfully!");
            } else {
                msg.append("Failing cases:\n");
                for (int i = 0; i < Math.min(8, res.failures.size()); i++) {
                    msg.append("• ").append(res.failures.get(i)).append("\n");
                }
                if (res.failures.size() > 8) {
                    msg.append("... and ").append(res.failures.size() - 8).append(" more (see Logcat).");
                }
            }

            new AlertDialog.Builder(this)
                    .setTitle("Chatbot Self-Test Results")
                    .setMessage(msg.toString())
                    .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                    .show();
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Error running self-test: " + e.getMessage(), Toast.LENGTH_LONG).show();
        });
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
                        tvWelcomeName.setText("Welcome, " + (name != null ? name : "Owner") + " (" + (role != null ? role : "owner") + ")!");
                    } else {
                        tvWelcomeName.setText("Welcome, Owner!");
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore error fetching owner data: " + e.getMessage());
                    tvWelcomeName.setText("Welcome, Owner!");
                });
    }

    private void listenToAnalytics() {
        // Real-time Order Analytics
        ordersListener = db.collection("orders")
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        Log.e(TAG, "Error fetching order analytics: " + e.getMessage());
                        return;
                    }

                    if (snapshots != null) {
                        double totalRevenue = 0;
                        int totalOrders = 0;
                        int pendingOrders = 0;
                        int completedOrders = 0;

                        for (QueryDocumentSnapshot doc : snapshots) {
                            try {
                                Order order = doc.toObject(Order.class);
                                if (order == null || Double.isNaN(order.total) || Double.isInfinite(order.total) || order.total < 0) {
                                    continue;
                                }

                                totalOrders++;
                                totalRevenue += order.total;

                                String status = order.status != null ? order.status.trim() : "Received";
                                if ("Served".equalsIgnoreCase(status)) {
                                    completedOrders++;
                                } else {
                                    pendingOrders++;
                                }
                            } catch (Exception ex) {
                                Log.e(TAG, "Error parsing order for analytics: " + ex.getMessage());
                            }
                        }

                        tvTotalRevenue.setText(String.format(Locale.US, "Rs %,d", Math.round(totalRevenue)));
                        tvTotalOrders.setText(String.valueOf(totalOrders));
                        tvPendingOrders.setText(String.valueOf(pendingOrders));
                        tvCompletedOrders.setText(String.valueOf(completedOrders));
                    }
                });

        // Real-time Menu Items Count
        dishesListener = db.collection("menu")
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        Log.e(TAG, "Error fetching menu items count: " + e.getMessage());
                        return;
                    }

                    if (snapshots != null) {
                        tvTotalMenuItems.setText(String.valueOf(snapshots.size()));
                    }
                });
    }

    private void processSelectedImageUri(Uri uri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            Bitmap originalBitmap = BitmapFactory.decodeStream(inputStream);
            if (inputStream != null) inputStream.close();

            if (originalBitmap != null) {
                Bitmap scaledBitmap = scaleDownBitmap(originalBitmap, 600);
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream);
                byte[] imageBytes = outputStream.toByteArray();
                selectedImageBase64 = "data:image/jpeg;base64," + Base64.encodeToString(imageBytes, Base64.NO_WRAP);

                if (activeIvDishPreview != null && activeCardImagePreview != null) {
                    activeIvDishPreview.setImageBitmap(scaledBitmap);
                    activeCardImagePreview.setVisibility(View.VISIBLE);
                }
                Toast.makeText(this, "Image selected from gallery!", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error processing selected image: " + e.getMessage());
            Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap scaleDownBitmap(Bitmap realImage, float maxImageSize) {
        float ratio = Math.min(
                maxImageSize / realImage.getWidth(),
                maxImageSize / realImage.getHeight());
        if (ratio >= 1.0f) {
            return realImage;
        }
        int width = Math.round(ratio * realImage.getWidth());
        int height = Math.round(ratio * realImage.getHeight());
        return Bitmap.createScaledBitmap(realImage, width, height, true);
    }

    private void showAddDishDialog() {
        selectedImageBase64 = null;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_dish, null);
        builder.setView(dialogView);

        EditText etDishName = dialogView.findViewById(R.id.etDishName);
        EditText etDishCategory = dialogView.findViewById(R.id.etDishCategory);
        EditText etDishPrice = dialogView.findViewById(R.id.etDishPrice);
        EditText etDishDescription = dialogView.findViewById(R.id.etDishDescription);
        EditText etDishImageUrl = dialogView.findViewById(R.id.etDishImageUrl);
        CheckBox cbIsVeg = dialogView.findViewById(R.id.cbIsVeg);
        CheckBox cbIsSpicy = dialogView.findViewById(R.id.cbIsSpicy);
        Button btnSelectImage = dialogView.findViewById(R.id.btnSelectImage);
        activeIvDishPreview = dialogView.findViewById(R.id.ivDishPreview);
        activeCardImagePreview = dialogView.findViewById(R.id.cardImagePreview);

        if (btnSelectImage != null) {
            btnSelectImage.setOnClickListener(v -> imagePickerLauncher.launch("image/*"));
        }

        builder.setPositiveButton("Add Item", (dialog, which) -> {
            String name = etDishName.getText().toString().trim();
            String category = etDishCategory.getText().toString().trim();
            String priceStr = etDishPrice.getText().toString().trim();
            String description = etDishDescription.getText().toString().trim();
            String imageUrl = etDishImageUrl != null ? etDishImageUrl.getText().toString().trim() : "";
            boolean isVeg = cbIsVeg.isChecked();
            boolean isSpicy = cbIsSpicy.isChecked();

            if (name.isEmpty()) {
                Toast.makeText(OwnerHomeActivity.this, "Dish name is required", Toast.LENGTH_SHORT).show();
                return;
            }

            if (category.isEmpty()) {
                category = "General";
            }

            double price = 0;
            if (!priceStr.isEmpty()) {
                try {
                    price = Double.parseDouble(priceStr);
                } catch (NumberFormatException e) {
                    Toast.makeText(OwnerHomeActivity.this, "Invalid price", Toast.LENGTH_SHORT).show();
                    return;
                }
            }

            if (imageUrl.isEmpty() && selectedImageBase64 != null) {
                imageUrl = selectedImageBase64;
            }

            DocumentReference docRef = db.collection("menu").document();
            String dishId = docRef.getId();

            Dish newDish = new Dish(name, category, price, description, isSpicy ? 2 : 0, isVeg);
            newDish.id = dishId;
            newDish.imageUrl = imageUrl;

            docRef.set(newDish)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(OwnerHomeActivity.this, "Item '" + name + "' added to menu!", Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error adding dish: " + e.getMessage());
                        Toast.makeText(OwnerHomeActivity.this, "Failed to add dish: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private void showGenerateDemoConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Generate Demo Data")
                .setMessage("Generate ~26 weeks (6 months) of historical orders and ~300 reviews for analytics and AI testing?")
                .setPositiveButton("Generate", (dialog, which) -> {
                    setDemoButtonsEnabled(false);
                    Toast.makeText(this, "Generating demo data in batches...", Toast.LENGTH_SHORT).show();
                    DemoDataGenerator.generate(
                            this,
                            () -> {
                                setDemoButtonsEnabled(true);
                                Log.d(TAG, "Demo data generation completed successfully");
                            },
                            error -> {
                                setDemoButtonsEnabled(true);
                                Toast.makeText(this, "Error: " + error, Toast.LENGTH_LONG).show();
                            }
                    );
                })
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showDeleteDemoConfirmation() {
        new AlertDialog.Builder(this)
                .setTitle("Delete Demo Data")
                .setMessage("Are you sure you want to delete all generated demo orders and reviews?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    setDemoButtonsEnabled(false);
                    Toast.makeText(this, "Deleting demo data in batches...", Toast.LENGTH_SHORT).show();
                    DemoDataGenerator.deleteDemoData(
                            this,
                            () -> {
                                setDemoButtonsEnabled(true);
                                Log.d(TAG, "Demo data deletion completed successfully");
                            },
                            error -> {
                                setDemoButtonsEnabled(true);
                                Toast.makeText(this, "Error: " + error, Toast.LENGTH_LONG).show();
                            }
                    );
                })
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void setDemoButtonsEnabled(boolean enabled) {
        if (btnGenerateDemo != null) btnGenerateDemo.setEnabled(enabled);
        if (btnDeleteDemo != null) btnDeleteDemo.setEnabled(enabled);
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
        if (dishesListener != null) {
            dishesListener.remove();
            dishesListener = null;
        }
    }
}
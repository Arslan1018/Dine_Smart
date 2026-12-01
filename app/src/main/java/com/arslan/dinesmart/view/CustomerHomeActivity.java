package com.arslan.dinesmart.view;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.util.Session;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class CustomerHomeActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";
    private TextView tvWelcomeName;
    private Button btnScanQR, btnEnterManual, btnOrderHistory, btnLogout;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_home);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        tvWelcomeName = findViewById(R.id.tvWelcomeName);
        btnScanQR = findViewById(R.id.btnScanQR);
        btnEnterManual = findViewById(R.id.btnEnterManual);
        btnOrderHistory = findViewById(R.id.btnOrderHistory);
        btnLogout = findViewById(R.id.btnLogout);

        btnLogout.setOnClickListener(v -> logout());

        btnScanQR.setOnClickListener(v -> {
            startActivity(new Intent(CustomerHomeActivity.this, ScanActivity.class));
        });

        btnEnterManual.setOnClickListener(v -> showManualTableInputDialog());

        btnOrderHistory.setOnClickListener(v -> {
            startActivity(new Intent(CustomerHomeActivity.this, OrderHistoryActivity.class));
        });

        loadUserData();
    }

    private void loadUserData() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            logout();
            return;
        }

        Session.getInstance().userId = user.getUid();

        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String name = documentSnapshot.getString("name");
                        String role = documentSnapshot.getString("role");
                        String displayName = name != null ? name : "Customer";
                        Session.getInstance().userName = displayName;
                        tvWelcomeName.setText("Welcome, " + displayName + " (" + (role != null ? role : "customer") + ")!");
                    } else {
                        tvWelcomeName.setText("Welcome, Customer!");
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore error fetching user: " + e.getMessage());
                    tvWelcomeName.setText("Welcome, Customer!");
                });
    }

    private void showManualTableInputDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Enter Table Number");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setHint("e.g. 5");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        input.setLayoutParams(lp);

        builder.setView(input);

        builder.setPositiveButton("OK", (dialog, which) -> {
            String text = input.getText().toString().trim();
            if (!text.isEmpty()) {
                try {
                    int tableNum = Integer.parseInt(text);
                    if (tableNum > 0) {
                        Session.getInstance().tableNumber = tableNum;
                        startActivity(new Intent(CustomerHomeActivity.this, MenuActivity.class));
                    } else {
                        Toast.makeText(CustomerHomeActivity.this, "Please enter a valid table number", Toast.LENGTH_SHORT).show();
                    }
                } catch (NumberFormatException e) {
                    Toast.makeText(CustomerHomeActivity.this, "Invalid number", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(CustomerHomeActivity.this, "Table number cannot be empty", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void logout() {
        Session.getInstance().clear();
        mAuth.signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
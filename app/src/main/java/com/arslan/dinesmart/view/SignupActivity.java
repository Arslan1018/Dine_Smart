package com.arslan.dinesmart.view;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.User;
import com.arslan.dinesmart.util.RoleRouter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;

public class SignupActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";

    private EditText etName, etEmail, etPassword;
    private Button btnSignup;
    private TextView tvGoToLogin;
    private ProgressBar progressBar;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnSignup = findViewById(R.id.btnSignup);
        tvGoToLogin = findViewById(R.id.tvGoToLogin);
        progressBar = findViewById(R.id.progressBar);

        tvGoToLogin.setOnClickListener(v -> finish());

        btnSignup.setOnClickListener(v -> performSignup());
    }

    private void performSignup() {
        String name = etName.getText() != null ? etName.getText().toString().trim() : "";
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (name.isEmpty()) {
            etName.setError("Name is required");
            etName.requestFocus();
            return;
        }

        if (email.isEmpty()) {
            etEmail.setError("Email is required");
            etEmail.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            etPassword.requestFocus();
            return;
        }

        showLoading();

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();
                        if (firebaseUser != null) {
                            String uid = firebaseUser.getUid();
                            User user = new User(uid, name, email, "customer", new ArrayList<>());

                            db.collection("users").document(uid).set(user)
                                    .addOnSuccessListener(aVoid -> {
                                        Log.d(TAG, "User created - uid: " + uid);
                                        Toast.makeText(SignupActivity.this, "Account created successfully", Toast.LENGTH_SHORT).show();
                                        RoleRouter.go(SignupActivity.this, "customer");
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Firestore error creating user doc: " + e.getMessage());
                                        Toast.makeText(SignupActivity.this, "Failed to create user profile: " + e.getMessage(), Toast.LENGTH_LONG).show();
                                        showForm();
                                    });
                        }
                    } else {
                        String errorMsg = task.getException() != null ? task.getException().getMessage() : "Registration failed";
                        Log.e(TAG, "Auth error: " + errorMsg);
                        Toast.makeText(SignupActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                        showForm();
                    }
                });
    }

    private void showLoading() {
        progressBar.setVisibility(View.VISIBLE);
        btnSignup.setEnabled(false);
    }

    private void showForm() {
        progressBar.setVisibility(View.GONE);
        btnSignup.setEnabled(true);
    }
}
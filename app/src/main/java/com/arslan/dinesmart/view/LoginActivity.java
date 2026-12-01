package com.arslan.dinesmart.view;

import android.content.Intent;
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
import com.arslan.dinesmart.util.RoleRouter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private static final String TAG = "DineSmart";

    private EditText etEmail, etPassword;
    private Button btnLogin;
    private TextView tvGoToSignup;
    private ProgressBar progressBar;
    private View formLayout;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvGoToSignup = findViewById(R.id.tvGoToSignup);
        progressBar = findViewById(R.id.progressBar);
        formLayout = findViewById(R.id.formLayout);

        tvGoToSignup.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, SignupActivity.class));
        });

        btnLogin.setOnClickListener(v -> performLogin());

        checkAutoLogin();
    }

    private void checkAutoLogin() {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            showLoading();
            db.collection("users").document(currentUser.getUid()).get()
                    .addOnSuccessListener(doc -> {
                        if (doc.exists()) {
                            String role = doc.getString("role");
                            Log.d(TAG, "Login success - uid: " + currentUser.getUid() + ", role: " + role);
                            RoleRouter.go(LoginActivity.this, role);
                        } else {
                            Log.e(TAG, "Profile missing for uid: " + currentUser.getUid());
                            mAuth.signOut();
                            Toast.makeText(LoginActivity.this, "Profile not found", Toast.LENGTH_SHORT).show();
                            showForm();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Firestore error: " + e.getMessage());
                        mAuth.signOut();
                        Toast.makeText(LoginActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        showForm();
                    });
        } else {
            showForm();
        }
    }

    private void performLogin() {
        String email = etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (email.isEmpty()) {
            etEmail.setError("Email is required");
            etEmail.requestFocus();
            return;
        }

        if (password.isEmpty()) {
            etPassword.setError("Password is required");
            etPassword.requestFocus();
            return;
        }

        showLoading();

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            db.collection("users").document(user.getUid()).get()
                                    .addOnSuccessListener(doc -> {
                                        if (doc.exists()) {
                                            String role = doc.getString("role");
                                            Log.d(TAG, "Login success - uid: " + user.getUid() + ", role: " + role);
                                            RoleRouter.go(LoginActivity.this, role);
                                        } else {
                                            Log.e(TAG, "Profile missing for uid: " + user.getUid());
                                            mAuth.signOut();
                                            Toast.makeText(LoginActivity.this, "Profile not found", Toast.LENGTH_SHORT).show();
                                            showForm();
                                        }
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Firestore error: " + e.getMessage());
                                        mAuth.signOut();
                                        Toast.makeText(LoginActivity.this, "Error fetching profile: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                        showForm();
                                    });
                        }
                    } else {
                        String errorMsg = task.getException() != null ? task.getException().getMessage() : "Authentication failed";
                        Log.e(TAG, "Auth error: " + errorMsg);
                        Toast.makeText(LoginActivity.this, errorMsg, Toast.LENGTH_LONG).show();
                        showForm();
                    }
                });
    }

    private void showLoading() {
        progressBar.setVisibility(View.VISIBLE);
        btnLogin.setEnabled(false);
    }

    private void showForm() {
        progressBar.setVisibility(View.GONE);
        btnLogin.setEnabled(true);
    }
}
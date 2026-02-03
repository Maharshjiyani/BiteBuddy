package com.example.recipeapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.animation.OvershootInterpolator;
import android.transition.ChangeBounds;
import android.transition.ChangeTransform;
import android.transition.ChangeClipBounds;
import android.transition.TransitionSet;
import android.transition.ArcMotion;
import com.example.recipeapp.util.AppUtils;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.recipeapp.R;
import com.example.recipeapp.databinding.ActivityRegisterBinding;
import com.example.recipeapp.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import androidx.core.app.ActivityOptionsCompat;

public class RegisterActivity extends AppCompatActivity {

    private ActivityRegisterBinding binding;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Setup Window Transitions in code for minimalist project
        ChangeBounds changeBounds = new ChangeBounds();
        changeBounds.setPathMotion(new ArcMotion());

        getWindow().setSharedElementEnterTransition(new TransitionSet()
                .addTransition(changeBounds)
                .addTransition(new ChangeTransform())
                .addTransition(new ChangeClipBounds())
                .setDuration(500)
                .setInterpolator(new OvershootInterpolator()));

        super.onCreate(savedInstanceState);
        
        binding = ActivityRegisterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        applyStaggeredAnimations();

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        binding.btnRegister.setOnClickListener(v -> registerUser());
        binding.tvLogin.setOnClickListener(v -> {
            Intent intent = new Intent(RegisterActivity.this, LoginActivity.class);
            ActivityOptionsCompat options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                    RegisterActivity.this, binding.cardContainer, "auth_card");
            startActivity(intent, options.toBundle());
            overridePendingTransition(0, 0); // Remove default activity animation
        });

        binding.tvForgotPassword.setOnClickListener(v -> showForgotPasswordDialog());
    }

    private void showForgotPasswordDialog() {
        android.widget.EditText emailInput = new android.widget.EditText(this);
        emailInput.setHint("Enter your email");
        emailInput.setPadding(60, 40, 60, 40);

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Reset Password")
                .setMessage("We will send a password reset link to your email.")
                .setView(emailInput)
                .setPositiveButton("Send", (dialog, which) -> {
                    String email = emailInput.getText().toString().trim();
                    if (TextUtils.isEmpty(email)) {
                        Toast.makeText(this, "Email is required", Toast.LENGTH_SHORT).show();
                    } else {
                        mAuth.sendPasswordResetEmail(email)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toast.makeText(this, "Reset email sent!", Toast.LENGTH_SHORT).show();
                                    } else {
                                        Toast.makeText(this, "Error: " + task.getException().getMessage(), Toast.LENGTH_LONG).show();
                                    }
                                });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void registerUser() {
        String email = binding.etEmail.getText().toString().trim();
        String password = binding.etPassword.getText().toString().trim();

        if (TextUtils.isEmpty(email)) {
            binding.tilEmail.setError("Email is required");
            return;
        } else {
            binding.tilEmail.setError(null);
        }

        if (TextUtils.isEmpty(password)) {
            binding.tilPassword.setError("Password is required");
            return;
        } else {
            binding.tilPassword.setError(null);
        }

        if (password.length() < 6) {
            binding.tilPassword.setError("Password must be at least 6 characters");
            return;
        }

        binding.btnRegister.setEnabled(false);

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();
                        if (firebaseUser != null) {
                            firebaseUser.sendEmailVerification()
                                    .addOnCompleteListener(verificationTask -> {
                                        if (verificationTask.isSuccessful()) {
                                            saveUserToFirestore(firebaseUser);
                                        } else {
                                            binding.btnRegister.setEnabled(true);
                                            Toast.makeText(RegisterActivity.this, "Failed to send verification email.", Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        }
                    } else {
                        binding.btnRegister.setEnabled(true);
                        Toast.makeText(RegisterActivity.this,
                                "Registration Failed: " + task.getException().getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void saveUserToFirestore(FirebaseUser firebaseUser) {
        if (firebaseUser == null)
            return;

        User user = new User(firebaseUser.getUid(), firebaseUser.getEmail());

        db.collection("users").document(user.getUid())
                .set(user)
                .addOnSuccessListener(aVoid -> {
                    // Sign out the user after registration
                    mAuth.signOut();
                    
                    Toast.makeText(RegisterActivity.this, "Registration Successful! Please verify your email and then login.", Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(RegisterActivity.this, LoginActivity.class);
                    ActivityOptionsCompat options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                            RegisterActivity.this, binding.cardContainer, "auth_card");
                    startActivity(intent, options.toBundle());
                    supportFinishAfterTransition();
                })
                .addOnFailureListener(e -> {
                    binding.btnRegister.setEnabled(true);
                    Toast.makeText(RegisterActivity.this, "Failed to save user data: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
    }

    private void applyStaggeredAnimations() {
        // Use programmatic animations from AppUtils
        AppUtils.revealView(binding.tvTitle, 0);
        AppUtils.revealView(binding.tilEmail, 100);
        AppUtils.revealView(binding.tilPassword, 200);
        AppUtils.revealView(binding.btnRegister, 300);
        AppUtils.revealView(binding.tvForgotPassword, 350);
        AppUtils.revealView(binding.tvLogin, 400);
    }
}

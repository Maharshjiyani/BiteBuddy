package com.example.recipeapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.recipeapp.databinding.ActivityPinBinding;
import com.example.recipeapp.util.AppUtils;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class PinActivity extends AppCompatActivity {

    private ActivityPinBinding binding;
    private String mode = "verify"; // or "set"

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPinBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "verify";

        setupUI();
    }

    private void setupUI() {
        if (mode.equals("set")) {
            binding.tvPinHint.setText("Set 4-Digit PIN");
            binding.btnSubmit.setText("Save PIN");
            binding.btnReset.setVisibility(View.GONE);
        }

        binding.btnSubmit.setOnClickListener(v -> handlePinAction());
        binding.btnReset.setOnClickListener(v -> showResetDialog());
    }

    private void handlePinAction() {
        String pin = binding.etPin.getText().toString();
        if (pin.length() != 4) {
            Toast.makeText(this, "Enter 4 digits", Toast.LENGTH_SHORT).show();
            return;
        }

        if (mode.equals("set")) {
            AppUtils.setPin(this, pin);
            AppUtils.setLockEnabled(this, true);
            Toast.makeText(this, "PIN Set Successfully", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            if (AppUtils.checkPin(this, pin)) {
                setResult(RESULT_OK);
                finish();
            } else {
                Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show();
                binding.etPin.setText("");
            }
        }
    }

    private void showResetDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Verify Identity to Reset PIN");
        
        View view = getLayoutInflater().inflate(com.example.recipeapp.R.layout.dialog_reauth, null);
        TextInputEditText etPassword = view.findViewById(com.example.recipeapp.R.id.etConfirmPassword);
        
        builder.setView(view);
        builder.setPositiveButton("Reset PIN", (dialog, which) -> {
            String password = etPassword.getText().toString();
            if (!TextUtils.isEmpty(password)) {
                resetPinWithReauth(password);
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void resetPinWithReauth(String password) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getEmail() != null) {
            AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), password);
            user.reauthenticate(credential).addOnSuccessListener(aVoid -> {
                AppUtils.clearPin(this);
                Toast.makeText(this, "PIN Reset. Please set a new one.", Toast.LENGTH_SHORT).show();
                mode = "set";
                setupUI();
            }).addOnFailureListener(e -> {
                Toast.makeText(this, "Re-authentication failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (mode.equals("verify")) {
            finishAffinity(); // Exit app if PIN not verified
        } else {
            super.onBackPressed();
        }
    }
}

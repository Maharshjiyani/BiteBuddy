package com.example.recipeapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityOptionsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import com.example.recipeapp.R;
import com.example.recipeapp.adapter.RecipeAdapter;
import com.example.recipeapp.databinding.FragmentProfileBinding;
import com.example.recipeapp.model.Recipe;
import com.example.recipeapp.util.AppUtils;
import com.example.recipeapp.util.LocalDataManager;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import androidx.appcompat.app.AlertDialog;
import android.text.TextUtils;

public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private LocalDataManager dataManager;
    private RecipeAdapter savedAdapter;
    private List<Recipe> savedRecipes = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        dataManager = new LocalDataManager(requireContext());
        FirebaseUser currentUser = mAuth.getCurrentUser();

        // Navigation Logic
        binding.cardMyProfile.setOnClickListener(v -> showSubMenu("profile"));
        binding.cardSettings.setOnClickListener(v -> showSubMenu("settings"));
        binding.cardSavedRecipes.setOnClickListener(v -> {
            showSubMenu("saved");
            loadSavedRecipes();
        });
        
        binding.btnBackProfile.setOnClickListener(v -> showSubMenu("main"));
        binding.btnBackSettings.setOnClickListener(v -> showSubMenu("main"));
        binding.btnBackSaved.setOnClickListener(v -> showSubMenu("main"));

        setupSavedRecyclerView();

        // My Profile Sub-Menu
        if (currentUser != null) {
            binding.tvProfileEmail.setText(currentUser.getEmail());
        }
        binding.btnLogout.setOnClickListener(v -> handleLogout());
        binding.btnDeleteAccount.setOnClickListener(v -> showDeleteConfirmation());

        // Settings Sub-Menu - App Lock
        updateLockStatus();
        binding.switchLock.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked && !AppUtils.isLockEnabled(requireContext())) {
                Intent intent = new Intent(getActivity(), PinActivity.class);
                intent.putExtra("mode", "set");
                startActivity(intent);
            } else if (!isChecked && AppUtils.isLockEnabled(requireContext())) {
                showPinDisableConfirmation();
            }
        });

    }

    private void showSubMenu(String menu) {
        binding.layoutMainMenu.setVisibility(View.GONE);
        binding.layoutProfileSub.setVisibility(View.GONE);
        binding.layoutSettingsSub.setVisibility(View.GONE);
        binding.layoutSavedSub.setVisibility(View.GONE);

        switch (menu) {
            case "profile":
                binding.layoutProfileSub.setVisibility(View.VISIBLE);
                break;
            case "settings":
                binding.layoutSettingsSub.setVisibility(View.VISIBLE);
                break;
            case "saved":
                binding.layoutSavedSub.setVisibility(View.VISIBLE);
                break;
            default:
                binding.layoutMainMenu.setVisibility(View.VISIBLE);
                break;
        }
    }

    private void setupSavedRecyclerView() {
        savedAdapter = new RecipeAdapter(requireContext(), savedRecipes, new RecipeAdapter.OnRecipeActionListener() {
            @Override
            public void onRecipeClick(Recipe recipe, View recipeImage, View recipeName) {
                Intent intent = new Intent(requireActivity(), RecipeDetailActivity.class);
                intent.putExtra("recipe", recipe);
                
                startActivity(intent);
            }
        });
        binding.rvSavedRecipes.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvSavedRecipes.setAdapter(savedAdapter);
    }

    private void loadSavedRecipes() {
        String userId = FirebaseAuth.getInstance().getUid();
        Set<String> savedIds = dataManager.getSavedRecipeIds(userId);
        if (savedIds.isEmpty()) {
            binding.tvNoSaved.setVisibility(View.VISIBLE);
            binding.rvSavedRecipes.setVisibility(View.GONE);
            return;
        }

        binding.tvNoSaved.setVisibility(View.GONE);
        binding.rvSavedRecipes.setVisibility(View.VISIBLE);
        
        savedRecipes.clear();
        for (String id : savedIds) {
            if (id.startsWith("asset_")) {
                // Load from assets
                List<Recipe> assets = AppUtils.loadRecipesFromAssets(requireContext());
                for (Recipe r : assets) {
                    if (r.getId().equals(id)) {
                        savedRecipes.add(r);
                        break;
                    }
                }
                savedAdapter.notifyDataSetChanged();
            } else {
                // Load from Firestore
                db.collection("recipes").document(id).get().addOnSuccessListener(documentSnapshot -> {
                    Recipe recipe = documentSnapshot.toObject(Recipe.class);
                    if (recipe != null) {
                        recipe.setId(documentSnapshot.getId());
                        savedRecipes.add(recipe);
                        savedAdapter.notifyDataSetChanged();
                    }
                });
            }
        }
    }

    private void handleLogout() {
        mAuth.signOut();
        Toast.makeText(getContext(), "Logged out successfully", Toast.LENGTH_SHORT).show();
        startActivity(new Intent(getActivity(), LoginActivity.class));
        if (getActivity() != null) {
            getActivity().finishAffinity();
        }
    }

    private void showDeleteConfirmation() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Account")
                .setMessage("Are you sure? This will permanently delete your account and all recipes. You will need to re-enter your password.")
                .setPositiveButton("Continue", (dialog, which) -> showReauthDialog(true))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showReauthDialog(boolean isForDelete) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Verify Password");
        View view = getLayoutInflater().inflate(R.layout.dialog_reauth, null);
        TextInputEditText etPassword = view.findViewById(R.id.etConfirmPassword);
        builder.setView(view);
        
        builder.setPositiveButton("Verify", (dialog, which) -> {
            String password = etPassword.getText().toString();
            if (!TextUtils.isEmpty(password)) {
                performReauthAction(password, isForDelete);
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void performReauthAction(String password, boolean isForDelete) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null && user.getEmail() != null) {
            AuthCredential credential = EmailAuthProvider.getCredential(user.getEmail(), password);
            user.reauthenticate(credential).addOnSuccessListener(aVoid -> {
                if (isForDelete) {
                    deleteUserPermanently(user);
                } else {
                    // Disable PIN case
                    AppUtils.clearPin(requireContext());
                    updateLockStatus();
                    Toast.makeText(requireContext(), "App Lock Disabled", Toast.LENGTH_SHORT).show();
                }
            }).addOnFailureListener(e -> {
                Toast.makeText(requireContext(), "Verification failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void deleteUserPermanently(FirebaseUser user) {
        user.delete().addOnSuccessListener(aVoid -> {
            Toast.makeText(requireContext(), "Account Deleted successfully", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(getActivity(), LoginActivity.class));
            if (getActivity() != null) getActivity().finishAffinity();
        }).addOnFailureListener(e -> {
            Toast.makeText(requireContext(), "Error deleting account: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void updateLockStatus() {
        boolean enabled = AppUtils.isLockEnabled(requireContext());
        binding.switchLock.setChecked(enabled);
        binding.tvLockStatus.setText(enabled ? "Protected by PIN" : "Not set");
    }

    private void showPinDisableConfirmation() {
        new AlertDialog.Builder(requireContext())
                .setTitle("Disable App Lock")
                .setMessage("Please verify your password to disable PIN protection.")
                .setPositiveButton("Verify", (dialog, which) -> showReauthDialog(false))
                .setNegativeButton("Cancel", (dialog, which) -> updateLockStatus())
                .setOnCancelListener(dialog -> updateLockStatus())
                .show();
    }


    @Override
    public void onResume() {
        super.onResume();
        updateLockStatus();
        if (binding.layoutSavedSub.getVisibility() == View.VISIBLE) {
            loadSavedRecipes();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

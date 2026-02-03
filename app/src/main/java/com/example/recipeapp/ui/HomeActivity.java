package com.example.recipeapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityOptionsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import com.example.recipeapp.util.AppUtils;
import com.example.recipeapp.util.LocalDataManager;

import com.example.recipeapp.R;
import com.example.recipeapp.adapter.RecipeAdapter;
import com.example.recipeapp.databinding.ActivityHomeBinding;
import com.example.recipeapp.model.Recipe;
import android.text.Editable;
import android.text.TextWatcher;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import androidx.appcompat.app.AlertDialog;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;

import java.util.ArrayList;
import java.util.List;

public class HomeActivity extends AppCompatActivity {

    private ActivityHomeBinding binding;
    private RecipeAdapter adapter;
    private List<Recipe> allRecipes = new ArrayList<>();
    private List<Recipe> displayedRecipes = new ArrayList<>();
    private List<Recipe> localRecipes = new ArrayList<>();
    private boolean isPinVerified = false;
    private FirebaseFirestore db;
    private Set<String> deletedAssetIds = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityHomeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        db = FirebaseFirestore.getInstance();

        // Check authentication
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            startActivity(new Intent(HomeActivity.this, LoginActivity.class));
            finish();
            return;
        }

        // Check for App Lock
        if (AppUtils.isLockEnabled(this) && !isPinVerified) {
            binding.getRoot().setVisibility(View.INVISIBLE); // Hide until verified
            Intent intent = new Intent(this, PinActivity.class);
            intent.putExtra("mode", "verify");
            startActivityForResult(intent, 1234);
        }

        // Initialize local data once
        localRecipes = AppUtils.loadRecipesFromAssets(this);
        allRecipes.addAll(localRecipes);
        displayedRecipes.addAll(allRecipes);

        setupRecyclerView();
        setupSearch();
        setupSwipeRefresh();
        listenToDeletedAssets(); // Listen to global asset deletions
        hydrateUserData(); // Sync personal likes/saves
        listenToUserRecipes();

        // Setup bottom navigation
        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            
            if (itemId == R.id.navigation_home) {
                showHomeContent();
                return true;
            } else if (itemId == R.id.navigation_add) {
                startActivity(new Intent(HomeActivity.this, AddRecipeActivity.class));
                return false; 
            } else if (itemId == R.id.navigation_edit) {
                loadFragment(new MyRecipesFragment());
                return true;
            } else if (itemId == R.id.navigation_recommended) {
                loadFragment(new RecommendedFragment());
                return true;
            } else if (itemId == R.id.navigation_profile) {
                loadFragment(new ProfileFragment());
                return true;
            }
            return false;
        });

        // Set home as default
        binding.bottomNavigation.setSelectedItemId(R.id.navigation_home);
    }

    private void listenToUserRecipes() {
        db.collection("recipes")
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Toast.makeText(this, "Sync Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Filter and merge recipes
                    allRecipes.clear();
                    
                    if (value != null) {
                        LocalDataManager dm = new LocalDataManager(this);
                        List<Recipe> firestoreRecipes = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : value) {
                            Recipe recipe = doc.toObject(Recipe.class);
                            recipe.setId(doc.getId());
                            dm.setLikesCount(recipe.getId(), recipe.getLikesCount());
                            if (recipe.getImageUrl() != null && !recipe.getImageUrl().isEmpty()) {
                                firestoreRecipes.add(recipe);
                            }
                        }
                        Collections.sort(firestoreRecipes, (r1, r2) -> Long.compare(r2.getTimestamp(), r1.getTimestamp()));
                        allRecipes.addAll(firestoreRecipes);
                    }
                    
                    // Add local recipes (filtered by global deletions)
                    for (Recipe r : localRecipes) {
                        if (!deletedAssetIds.contains(r.getId())) {
                            allRecipes.add(r);
                        }
                    }

                    filterRecipes(binding.etSearch.getText().toString());
                });
    }

    private void listenToDeletedAssets() {
        db.collection("deleted_assets")
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        deletedAssetIds.clear();
                        for (QueryDocumentSnapshot doc : value) {
                            deletedAssetIds.add(doc.getId());
                        }
                        // Refresh recipes to reflect new deletions
                        listenToUserRecipes(); // Re-trigger the main merge
                    }
                });
    }

    private void hydrateUserData() {
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId == null) return;

        db.collection("users").document(userId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        com.example.recipeapp.model.User user = documentSnapshot.toObject(com.example.recipeapp.model.User.class);
                        if (user != null) {
                            LocalDataManager dm = new LocalDataManager(this);
                            if (user.getLikedRecipes() != null) {
                                dm.setLikedSet(userId, new java.util.HashSet<>(user.getLikedRecipes()));
                                // Ensure asset recipes have at least 1 like if the user liked them (fixes 0 count gltich after reinstall)
                                for (String diffId : user.getLikedRecipes()) {
                                    if (diffId != null && diffId.startsWith("asset_")) {
                                        if (dm.getLikesCount(diffId, 0) == 0) {
                                            dm.setLikesCount(diffId, 1);
                                        }
                                    }
                                }
                            }
                            if (user.getSavedRecipes() != null) {
                                dm.setSavedSet(userId, new java.util.HashSet<>(user.getSavedRecipes()));
                            }
                            // Refresh adapter to show new liked states
                            // Also refresh local recipes list to pick up the new counts
                            localRecipes = AppUtils.loadRecipesFromAssets(HomeActivity.this);
                            filterRecipes(binding.etSearch.getText().toString());
                        }
                    }
                });
    }

    private void setupSwipeRefresh() {
        binding.swipeRefresh.setColorSchemeResources(R.color.logo_orange, R.color.primary);
        binding.swipeRefresh.setOnRefreshListener(() -> {
            // Shuffle the entire list of recipes for discovery
            if (!allRecipes.isEmpty()) {
                Collections.shuffle(allRecipes);
                filterRecipes(binding.etSearch.getText().toString());

            }
            binding.swipeRefresh.setRefreshing(false);
        });
    }

    private void showHomeContent() {
        // Hide fragments, show home content
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, new Fragment())
                .commit();
        binding.homeContent.setVisibility(View.VISIBLE);
        
        // Refresh data to pick up changes from other tabs
        localRecipes = AppUtils.loadRecipesFromAssets(this);
        filterRecipes(binding.etSearch.getText().toString());
    }

    private void loadFragment(Fragment fragment) {
        binding.homeContent.setVisibility(View.GONE);
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }

    private void setupRecyclerView() {
        adapter = new RecipeAdapter(this, displayedRecipes, false, new RecipeAdapter.OnRecipeActionListener() {
            @Override
            public void onRecipeClick(Recipe recipe, View recipeImage, View recipeName) {
                Intent intent = new Intent(HomeActivity.this, RecipeDetailActivity.class);
                intent.putExtra("recipe", recipe);
                
                startActivity(intent);
            }

            @Override
            public void onEditClick(Recipe recipe) {
                Intent intent = new Intent(HomeActivity.this, AddRecipeActivity.class);
                intent.putExtra("edit_recipe", recipe);
                startActivity(intent);
            }

            @Override
            public void onDeleteClick(Recipe recipe) {
                showDeleteConfirmation(recipe);
            }
        });
        binding.recyclerView.setLayoutManager(new GridLayoutManager(this, 2)); 
        binding.recyclerView.setAdapter(adapter);
        updateEmptyState();
    }

    private void setupSearch() {
        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterRecipes(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void filterRecipes(String query) {
        displayedRecipes.clear();
        if (query.isEmpty()) {
            displayedRecipes.addAll(allRecipes);
        } else {
            String lowerCaseQuery = query.toLowerCase().trim();
            for (Recipe recipe : allRecipes) {
                if (recipe.getName().toLowerCase().contains(lowerCaseQuery) || 
                    recipe.getIngredients().toLowerCase().contains(lowerCaseQuery)) {
                    displayedRecipes.add(recipe);
                }
            }
        }
        adapter.notifyDataSetChanged();
        updateEmptyState();
    }

    private void updateEmptyState() {
        if (displayedRecipes.isEmpty()) {
            binding.tvEmptyState.setVisibility(View.VISIBLE);
        } else {
            binding.tvEmptyState.setVisibility(View.GONE);
        }
    }

    
    private void showDeleteConfirmation(Recipe recipe) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Recipe")
                .setMessage("Are you sure you want to delete this recipe?")
                .setPositiveButton("Delete", (dialog, which) -> deleteRecipe(recipe))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteRecipe(Recipe recipe) {
        if (recipe.getId() == null) return;
        
        if (recipe.getId().startsWith("asset_")) {
            // Globally delete asset for all users
            db.collection("deleted_assets").document(recipe.getId())
                    .set(new HashMap<String, Object>() {{ put("deletedAt", System.currentTimeMillis()); }})
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, "Asset recipe deleted globally", Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        } else {
            // Delete normal recipe
            db.collection("recipes").document(recipe.getId())
                    .delete()
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, "Recipe deleted", Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(this, "Error deleting: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1234) {
            if (resultCode == RESULT_OK) {
                isPinVerified = true;
                binding.getRoot().setVisibility(View.VISIBLE);
            } else {
                finishAffinity();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh local asset recipes specifically to get new like counts
        localRecipes = AppUtils.loadRecipesFromAssets(this);
        // Snapshot listener handles Firestore recipes, but we should notify adapter 
        // to pick up any local dataManager changes for icons.
        filterRecipes(binding.etSearch.getText().toString());
    }
}

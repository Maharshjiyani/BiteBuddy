package com.example.recipeapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityOptionsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.example.recipeapp.adapter.RecipeAdapter;
import com.example.recipeapp.databinding.FragmentMyRecipesBinding;
import com.example.recipeapp.model.Recipe;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class MyRecipesFragment extends Fragment {

    private FragmentMyRecipesBinding binding;
    private FirebaseFirestore db;
    private RecipeAdapter adapter;
    private List<Recipe> recipeList;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentMyRecipesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        recipeList = new ArrayList<>();

        setupRecyclerView();
        loadMyRecipes();
    }

    private void setupRecyclerView() {
        adapter = new RecipeAdapter(requireContext(), recipeList, true, new RecipeAdapter.OnRecipeActionListener() {
            @Override
            public void onRecipeClick(Recipe recipe, View recipeImage, View recipeName) {
                Intent intent = new Intent(requireActivity(), RecipeDetailActivity.class);
                intent.putExtra("recipe", recipe);
                
                startActivity(intent);
            }

            @Override
            public void onEditClick(Recipe recipe) {
                Intent intent = new Intent(requireActivity(), AddRecipeActivity.class);
                intent.putExtra("edit_recipe", recipe);
                startActivity(intent);
            }

            @Override
            public void onDeleteClick(Recipe recipe) {
                showDeleteConfirmation(recipe);
            }
        });
        binding.rvMyRecipes.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvMyRecipes.setAdapter(adapter);
    }

    private void loadMyRecipes() {
        String userId = FirebaseAuth.getInstance().getUid();
        if (userId == null) return;

        binding.progressBar.setVisibility(View.VISIBLE);
        
        com.google.firebase.firestore.Query query;
        boolean isAdmin = userId.equals(com.example.recipeapp.util.AppUtils.ADMIN_UID);
        
        if (isAdmin) {
            query = db.collection("recipes");
        } else {
            query = db.collection("recipes").whereEqualTo("userId", userId);
        }

        query.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    binding.progressBar.setVisibility(View.GONE);
                    recipeList.clear();
                    
                    // Add Firestore recipes
                    for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        Recipe recipe = document.toObject(Recipe.class);
                        recipe.setId(document.getId());
                        recipeList.add(recipe);
                    }
                    
                    // If admin, also add asset recipes
                    if (isAdmin) {
                        List<Recipe> assetRecipes = com.example.recipeapp.util.AppUtils.loadRecipesFromAssets(requireContext());
                        if (assetRecipes != null) {
                            recipeList.addAll(assetRecipes);
                        }
                    }
                    
                    adapter.notifyDataSetChanged();
                    binding.tvNoRecipes.setVisibility(recipeList.isEmpty() ? View.VISIBLE : View.GONE);
                })
                .addOnFailureListener(e -> {
                    binding.progressBar.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void showDeleteConfirmation(Recipe recipe) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete Recipe")
                .setMessage("Are you sure you want to delete this recipe?")
                .setPositiveButton("Delete", (dialog, which) -> deleteRecipe(recipe))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void deleteRecipe(Recipe recipe) {
        // Check if this is an asset recipe (cannot be truly deleted, only hidden)
        if (recipe.getId() != null && recipe.getId().startsWith("asset_")) {
            // Mark asset as deleted by adding to deleted_assets collection
            db.collection("deleted_assets").document(recipe.getId())
                    .set(new java.util.HashMap<String, Object>() {{
                        put("timestamp", System.currentTimeMillis());
                    }})
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(requireContext(), "Recipe hidden", Toast.LENGTH_SHORT).show();
                        loadMyRecipes();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(requireContext(), "Error hiding recipe: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        } else {
            // Delete Firestore recipe normally
            db.collection("recipes").document(recipe.getId())
                    .delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(requireContext(), "Recipe deleted", Toast.LENGTH_SHORT).show();
                        loadMyRecipes();
                    })
                    .addOnFailureListener(e -> {
                        Toast.makeText(requireContext(), "Error deleting: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        loadMyRecipes();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}

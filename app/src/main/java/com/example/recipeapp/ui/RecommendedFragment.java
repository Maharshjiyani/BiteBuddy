package com.example.recipeapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityOptionsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.recipeapp.R;
import com.example.recipeapp.adapter.RecipeAdapter;
import com.example.recipeapp.model.Recipe;
import com.example.recipeapp.util.AppUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecommendedFragment extends Fragment {
    
    private RecyclerView recyclerView;
    private RecipeAdapter adapter;
    private static List<Recipe> cachedRecommendedRecipes = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_recommended, container, false);
        recyclerView = view.findViewById(R.id.rvRecommended);
        recyclerView.setLayoutManager(new GridLayoutManager(getContext(), 2));
        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        cachedRecommendedRecipes = null; // Always refresh to sync likes
        loadAndDisplayRecipes();
    }

    private void loadAndDisplayRecipes() {
        if (cachedRecommendedRecipes == null) {
            // Load all local recipes
            List<Recipe> allRecipes = AppUtils.loadRecipesFromAssets(requireContext());
            
            if (allRecipes != null && !allRecipes.isEmpty()) {
                // Filter out those without images if any
                List<Recipe> validRecipes = new ArrayList<>();
                for (Recipe r : allRecipes) {
                    if (r.getImageUrl() != null && !r.getImageUrl().isEmpty()) {
                        validRecipes.add(r);
                    }
                }

                // Shuffle them
                Collections.shuffle(validRecipes);
                
                // Pick the first 10
                cachedRecommendedRecipes = new ArrayList<>();
                for (int i = 0; i < Math.min(10, validRecipes.size()); i++) {
                    cachedRecommendedRecipes.add(validRecipes.get(i));
                }
            }
        }

        if (cachedRecommendedRecipes != null) {
            // Update or setup adapter
            String currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            boolean isAdmin = currentUserId != null && currentUserId.equals(AppUtils.ADMIN_UID);

            adapter = new RecipeAdapter(getContext(), cachedRecommendedRecipes, isAdmin, new RecipeAdapter.OnRecipeActionListener() {
                @Override
                public void onRecipeClick(Recipe recipe, View recipeImage, View recipeName) {
                    Intent intent = new Intent(getActivity(), RecipeDetailActivity.class);
                    intent.putExtra("recipe", recipe);
                    
                    startActivity(intent);
                }

                @Override
                public void onEditClick(Recipe recipe) {
                    Intent intent = new Intent(getActivity(), AddRecipeActivity.class);
                    intent.putExtra("edit_recipe", recipe);
                    startActivity(intent);
                }

                @Override
                public void onDeleteClick(Recipe recipe) {
                    // Start global deletion from here too
                    com.google.firebase.firestore.FirebaseFirestore db = com.google.firebase.firestore.FirebaseFirestore.getInstance();
                    if (recipe.getId().startsWith("asset_")) {
                        db.collection("deleted_assets").document(recipe.getId())
                                .set(new java.util.HashMap<String, Object>() {{ put("deletedAt", System.currentTimeMillis()); }});
                    } else {
                        db.collection("recipes").document(recipe.getId()).delete();
                    }
                    // Local refresh
                    cachedRecommendedRecipes.remove(recipe);
                    adapter.notifyDataSetChanged();
                }
            });
            recyclerView.setAdapter(adapter);
        }
    }
}

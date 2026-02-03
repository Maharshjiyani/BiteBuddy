package com.example.recipeapp.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.recipeapp.R;
import com.example.recipeapp.databinding.ActivityRecipeDetailBinding;
import com.example.recipeapp.model.Recipe;
import com.example.recipeapp.util.LocalDataManager;
import com.google.android.material.chip.Chip;
import java.util.Set;

public class RecipeDetailActivity extends AppCompatActivity {

    private ActivityRecipeDetailBinding binding;
    private LocalDataManager dataManager;
    private Recipe currentRecipe;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        

        binding = ActivityRecipeDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());


        // Setup Toolbar
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
            // The navigation icon is automatically set by setDisplayHomeAsUpEnabled(true)
            // We can then tint it.
            if (binding.toolbar.getNavigationIcon() != null) {
                binding.toolbar.getNavigationIcon().setTint(Color.WHITE);
            }
        }
        binding.toolbar.setNavigationOnClickListener(v -> onBackPressed());

        dataManager = new LocalDataManager(this);
        currentRecipe = (Recipe) getIntent().getSerializableExtra("recipe");

        if (currentRecipe != null) {
            displayRecipe(currentRecipe);
        }

        binding.btnSaveRecipe.setOnClickListener(v -> toggleSave());
    }

    private void displayRecipe(Recipe recipe) {
        binding.tvDetailName.setText(recipe.getName());
        binding.tvDetailTime.setText(recipe.getCookingTime());
        
        // Show Author
        if (recipe.getAuthorName() != null) {
            binding.tvAuthor.setText("By: " + recipe.getAuthorName());
        } else if (recipe.getUserId() != null) {
            binding.tvAuthor.setText("By: " + recipe.getUserId().substring(0, Math.min(8, recipe.getUserId().length())));
        } else {
            binding.tvAuthor.setText("By: Community");
        }

        // Format process text for clean paragraph spacing
        String rawProcess = recipe.getProcess();
        if (rawProcess != null) {
            // Split by one or more newlines, then join with double newlines
            String[] paragraphs = rawProcess.split("\\n+");
            StringBuilder cleanProcess = new StringBuilder();
            for (String p : paragraphs) {
                String trimmed = p.trim();
                if (!trimmed.isEmpty()) {
                    cleanProcess.append(trimmed).append("\n\n");
                }
            }
            binding.tvDetailProcess.setText(cleanProcess.toString().trim());
        }

        setupIngredientChips(recipe.getIngredients());

        // Update Save Button UI
        String userId = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        if (dataManager.isSaved(userId, recipe.getId())) {
            binding.btnSaveRecipe.setImageResource(R.drawable.ic_star);
            binding.btnSaveRecipe.setImageTintList(ColorStateList.valueOf(Color.parseColor("#FFD700"))); // Golden Star
        }


        Glide.with(this)
                .load(recipe.getImageUrl())
                .centerCrop()
                .into(binding.ivDetailImage);
    }


    private void toggleSave() {
        if (currentRecipe == null || currentRecipe.getId() == null) return;
        
        String userId = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        if (userId == null) return;

        boolean isSaved = dataManager.isSaved(userId, currentRecipe.getId());
        dataManager.setSaved(userId, currentRecipe.getId(), !isSaved);
        
        // Sync with Firestore
        com.google.firebase.firestore.FirebaseFirestore db = com.google.firebase.firestore.FirebaseFirestore.getInstance();
        if (!isSaved) {
            db.collection("users").document(userId)
                    .update("savedRecipes", com.google.firebase.firestore.FieldValue.arrayUnion(currentRecipe.getId()));
            
            binding.btnSaveRecipe.setImageTintList(ColorStateList.valueOf(Color.parseColor("#FFD700")));
            android.view.animation.Animation anim = android.view.animation.AnimationUtils.loadAnimation(this, android.R.anim.fade_in);
            binding.btnSaveRecipe.startAnimation(anim);
        } else {
            db.collection("users").document(userId)
                    .update("savedRecipes", com.google.firebase.firestore.FieldValue.arrayRemove(currentRecipe.getId()));
            
            binding.btnSaveRecipe.setImageTintList(ColorStateList.valueOf(Color.GRAY));
        }
    }

    private void setupIngredientChips(String ingredients) {
        if (ingredients == null || ingredients.isEmpty()) return;

        binding.cgIngredients.removeAllViews();
        String[] ingredientArray = ingredients.split("[,\\n;]+");

        int[] bgColors = {
                R.color.chip_color_1, R.color.chip_color_2, R.color.chip_color_3, 
                R.color.chip_color_4, R.color.chip_color_5
        };
        int[] textColors = {
                R.color.on_chip_color_1, R.color.on_chip_color_2, R.color.on_chip_color_3, 
                R.color.on_chip_color_4, R.color.on_chip_color_5
        };

        for (int i = 0; i < ingredientArray.length; i++) {
            String ingredient = ingredientArray[i].trim();
            if (ingredient.isEmpty()) continue;

            Chip chip = new Chip(this);
            chip.setText(ingredient);
            chip.setChipCornerRadius(30f);
            chip.setChipStrokeWidth(0f);
            
            int colorIndex = i % bgColors.length;
            chip.setChipBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(this, bgColors[colorIndex])));
            chip.setTextColor(ContextCompat.getColor(this, textColors[colorIndex]));
            
            binding.cgIngredients.addView(chip);
        }
    }
}

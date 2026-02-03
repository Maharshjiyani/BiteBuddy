package com.example.recipeapp.ui;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.cloudinary.android.MediaManager;
import com.cloudinary.android.callback.ErrorInfo;
import com.cloudinary.android.callback.UploadCallback;
import com.bumptech.glide.Glide;
import com.example.recipeapp.databinding.ActivityAddRecipeBinding;
import com.example.recipeapp.model.Recipe;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class AddRecipeActivity extends AppCompatActivity {

    private ActivityAddRecipeBinding binding;
    private Uri imageUri;
    private FirebaseFirestore db;
    private FirebaseAuth mAuth;
    private Recipe editRecipe;
    private boolean isEditMode = false;

    private final ActivityResultLauncher<String> pickImage = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    imageUri = uri;
                    binding.ivRecipeImage.setImageURI(imageUri);
                    binding.tvUploadHint.setVisibility(View.GONE);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddRecipeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        db = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        // Initialize Cloudinary
        initCloudinary();

        // Check for edit mode
        editRecipe = (Recipe) getIntent().getSerializableExtra("edit_recipe");
        if (editRecipe != null) {
            isEditMode = true;
            populateRecipeData(editRecipe);
        }

        binding.ivRecipeImage.setOnClickListener(v -> pickImage.launch("image/*"));
        binding.btnSave.setOnClickListener(v -> validateAndSave());
    }

    private void populateRecipeData(Recipe recipe) {
        binding.etName.setText(recipe.getName());
        
        // Strip "min" suffix for display in numeric-only EditText
        String timeStr = recipe.getCookingTime();
        if (timeStr != null && timeStr.toLowerCase().contains("min")) {
            timeStr = timeStr.toLowerCase().replace("min", "").replace("s", "").trim();
        }
        binding.etTime.setText(timeStr);
        binding.etIngredients.setText(recipe.getIngredients());
        binding.etProcess.setText(recipe.getProcess());
        binding.etAuthor.setText(recipe.getAuthorName());
        
        binding.ivRecipeImage.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        Glide.with(this).load(recipe.getImageUrl()).into(binding.ivRecipeImage);
        binding.tvUploadHint.setVisibility(View.GONE);
        binding.btnSave.setText("Update Recipe");
    }

    private void initCloudinary() {
        Map<String, String> config = new HashMap<>();
        config.put("cloud_name", "dqehdsnzs");
        config.put("api_key", "822714869669791");
        config.put("api_secret", "1Em8ANdoy3pRgXxqt7M4V-2zfAo");
        
        try {
            MediaManager.init(this, config);
        } catch (Exception e) {
            // Already initialized
        }
    }

    private void validateAndSave() {
        String name = binding.etName.getText().toString().trim();
        String time = binding.etTime.getText().toString().trim();
        String ingredients = binding.etIngredients.getText().toString().trim();
        String process = binding.etProcess.getText().toString().trim();
        String author = binding.etAuthor.getText().toString().trim();

        if (TextUtils.isEmpty(name)) {
            binding.tilName.setError("Name required");
            return;
        }
        if (TextUtils.isEmpty(time)) {
            binding.tilTime.setError("Time required");
            return;
        }
        if (TextUtils.isEmpty(ingredients)) {
            binding.tilIngredients.setError("Ingredients required");
            return;
        }
        if (TextUtils.isEmpty(process)) {
            binding.tilProcess.setError("Cooking process required");
            return;
        }

        // Standardize time with suffix
        String finalTime = time + " min";

        if (imageUri == null && !isEditMode) {
            Toast.makeText(this, "Please select an image", Toast.LENGTH_SHORT).show();
            return;
        }

        if (imageUri != null) {
            uploadImageToCloudinary(name, finalTime, ingredients, process, author);
        } else {
            // Edit mode without changing image
            updateRecipeInFirestore(editRecipe.getId(), name, finalTime, ingredients, process, author, editRecipe.getImageUrl());
        }
    }

    private void uploadImageToCloudinary(String name, String time, String ingredients, String process, String author) {
        binding.btnSave.setEnabled(false);
        binding.btnSave.setText("Uploading...");

        MediaManager.get().upload(imageUri)
                .option("folder", "recipe_images")
                .callback(new UploadCallback() {
                    @Override
                    public void onStart(String requestId) {
                        // Upload started
                    }

                    @Override
                    public void onProgress(String requestId, long bytes, long totalBytes) {
                        // Progress update
                    }

                    @Override
                    public void onSuccess(String requestId, Map resultData) {
                        String imageUrl = (String) resultData.get("secure_url");
                        if (isEditMode) {
                            updateRecipeInFirestore(editRecipe.getId(), name, time, ingredients, process, author, imageUrl);
                        } else {
                            saveRecipeToFirestore(name, time, ingredients, process, author, imageUrl);
                        }
                    }

                    @Override
                    public void onError(String requestId, ErrorInfo error) {
                        runOnUiThread(() -> {
                            binding.btnSave.setEnabled(true);
                            binding.btnSave.setText("Save Recipe");
                            Toast.makeText(AddRecipeActivity.this, 
                                "Upload Failed: " + error.getDescription(), 
                                Toast.LENGTH_SHORT).show();
                        });
                    }

                    @Override
                    public void onReschedule(String requestId, ErrorInfo error) {
                        // Upload rescheduled
                    }
                })
                .dispatch();
    }

    private void saveRecipeToFirestore(String name, String time, String ingredients, String process, String author, String imageUrl) {
        String userId = mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getUid() : "anonymous";
        String authorName = TextUtils.isEmpty(author) ? 
                (mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getEmail() : "Anonymous") : author;
        long timestamp = System.currentTimeMillis();
        
        Recipe recipe = new Recipe(null, userId, name, ingredients, process, time, imageUrl, timestamp, authorName);

        db.collection("recipes")
                .add(recipe)
                .addOnSuccessListener(documentReference -> {
                    Toast.makeText(AddRecipeActivity.this, "Recipe Added!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    binding.btnSave.setEnabled(true);
                    binding.btnSave.setText(isEditMode ? "Update Recipe" : "Save Recipe");
                    Toast.makeText(AddRecipeActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void updateRecipeInFirestore(String recipeId, String name, String time, String ingredients, String process, String author, String imageUrl) {
        if (recipeId != null && recipeId.startsWith("asset_")) {
            // Migrating asset to Firestore
            markAssetAsDeletedGlobally(recipeId);
            saveRecipeToFirestore(name, time, ingredients, process, author, imageUrl);
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        updates.put("cookingTime", time);
        updates.put("ingredients", ingredients);
        updates.put("process", process);
        updates.put("authorName", author);
        updates.put("imageUrl", imageUrl);

        db.collection("recipes").document(recipeId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(AddRecipeActivity.this, "Recipe Updated!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    binding.btnSave.setEnabled(true);
                    binding.btnSave.setText("Update Recipe");
                    Toast.makeText(AddRecipeActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void markAssetAsDeletedGlobally(String assetId) {
        Map<String, Object> deletion = new HashMap<>();
        deletion.put("deletedAt", System.currentTimeMillis());
        db.collection("deleted_assets").document(assetId)
                .set(deletion)
                .addOnFailureListener(e -> {
                    // Log or handle error, but don't block saving the new version
                });
    }
}


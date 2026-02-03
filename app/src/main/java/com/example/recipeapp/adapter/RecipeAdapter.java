package com.example.recipeapp.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.recipeapp.databinding.ItemRecipeBinding;
import com.example.recipeapp.model.Recipe;
import com.example.recipeapp.util.LocalDataManager;
import android.graphics.Color;
import java.util.List;

public class RecipeAdapter extends RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder> {

    private Context context;
    private List<Recipe> recipeList;
    private boolean showActions;
    private OnRecipeActionListener listener;
    private LocalDataManager dataManager;
    private boolean isProcessing = false;

    public interface OnRecipeActionListener {
        void onRecipeClick(Recipe recipe, View recipeImage, View recipeName);
        default void onEditClick(Recipe recipe) {}
        default void onDeleteClick(Recipe recipe) {}
    }

    public RecipeAdapter(Context context, List<Recipe> recipeList, OnRecipeActionListener listener) {
        this(context, recipeList, false, listener);
    }

    public RecipeAdapter(Context context, List<Recipe> recipeList, boolean showActions, OnRecipeActionListener listener) {
        this.context = context;
        this.recipeList = recipeList;
        this.showActions = showActions;
        this.listener = listener;
        this.dataManager = new LocalDataManager(context);
    }

    @NonNull
    @Override
    public RecipeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecipeBinding binding = ItemRecipeBinding.inflate(LayoutInflater.from(context), parent, false);
        return new RecipeViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull RecipeViewHolder holder, int position) {
        Recipe recipe = recipeList.get(position);
        holder.bind(recipe);
    }

    @Override
    public int getItemCount() {
        return recipeList.size();
    }

    class RecipeViewHolder extends RecyclerView.ViewHolder {
        ItemRecipeBinding binding;

        public RecipeViewHolder(@NonNull ItemRecipeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Recipe recipe) {
            binding.tvName.setText(recipe.getName());
            binding.tvTime.setText(recipe.getCookingTime());

            Glide.with(context)
                    .load(recipe.getImageUrl())
                    .centerCrop()
                    .into(binding.ivRecipe);

            // Transition Names
            binding.ivRecipe.setTransitionName("image_" + recipe.getId());
            binding.tvName.setTransitionName("name_" + recipe.getId());

            // Show actions only if requested AND (the current user is the owner OR is an Admin)
            String currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            boolean isOwner = recipe.getUserId() != null && recipe.getUserId().equals(currentUserId);
            boolean isAdmin = currentUserId != null && currentUserId.equals(com.example.recipeapp.util.AppUtils.ADMIN_UID);

            boolean isAsset = recipe.getId() != null && recipe.getId().startsWith("asset_");

            // Allow actions if owner OR if Admin (Admin can edit/delete everything including assets)
            if (showActions && (isOwner || isAdmin)) {
                binding.layoutActions.setVisibility(View.VISIBLE);
                binding.btnEdit.setOnClickListener(v -> listener.onEditClick(recipe));
                binding.btnDelete.setOnClickListener(v -> listener.onDeleteClick(recipe));
            } else {
                binding.layoutActions.setVisibility(View.GONE);
            }

            // Update Like Status
            // Priority: Local Cache -> Firestore Value in Object
            boolean isLiked = dataManager.isLiked(currentUserId, recipe.getId());
            int count = dataManager.getLikesCount(recipe.getId(), recipe.getLikesCount());
            updateLikeUI(isLiked, count);

            binding.layoutLike.setOnClickListener(v -> toggleLike(recipe));

            itemView.setOnClickListener(v -> {
                listener.onRecipeClick(recipe, binding.ivRecipe, binding.tvName);
            });
        }

        private void toggleLike(Recipe recipe) {
            if (isProcessing) return;
            isProcessing = true;

            String userId = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            if (userId == null) {
                isProcessing = false;
                return;
            }

            boolean isLiked = !dataManager.isLiked(userId, recipe.getId());
            dataManager.setLiked(userId, recipe.getId(), isLiked);
            
            // Sync with User's liked list in Firestore
            com.google.firebase.firestore.FirebaseFirestore db = com.google.firebase.firestore.FirebaseFirestore.getInstance();
            if (isLiked) {
                db.collection("users").document(userId)
                    .update("likedRecipes", com.google.firebase.firestore.FieldValue.arrayUnion(recipe.getId()));
            } else {
                db.collection("users").document(userId)
                    .update("likedRecipes", com.google.firebase.firestore.FieldValue.arrayRemove(recipe.getId()));
            }

            int newCount;
            // Sync with Recipe's global count
            if (recipe.getId() != null && !recipe.getId().startsWith("asset_")) {
                db.collection("recipes")
                        .document(recipe.getId())
                        .update("likesCount", com.google.firebase.firestore.FieldValue.increment(isLiked ? 1 : -1));
                
                recipe.setLikesCount(isLiked ? recipe.getLikesCount() + 1 : Math.max(0, recipe.getLikesCount() - 1));
                newCount = recipe.getLikesCount();
            } else {
                // For assets, track count locally in dataManager
                int currentGlobal = dataManager.getLikesCount(recipe.getId(), 0);
                newCount = isLiked ? currentGlobal + 1 : Math.max(0, currentGlobal - 1);
                dataManager.setLikesCount(recipe.getId(), newCount);
                recipe.setLikesCount(newCount);
            }
            
            // Update the shared local cache for Firestore recipes too for immediate sync across screens
            dataManager.setLikesCount(recipe.getId(), newCount);
            
            // UI Update immediately
            updateLikeUI(isLiked, newCount);

            // Animation for Heart
            binding.ivHeart.animate()
                    .scaleX(1.4f)
                    .scaleY(1.4f)
                    .setDuration(150)
                    .withEndAction(() -> {
                        binding.ivHeart.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start();
                        isProcessing = false;
                    })
                    .start();
        }

        private void updateLikeUI(boolean isLiked, int count) {
            if (isLiked) {
                binding.ivHeart.setImageResource(com.example.recipeapp.R.drawable.ic_heart); 
                binding.ivHeart.setImageTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#E91E63"))); // Pink/Red
            } else {
                binding.ivHeart.setImageResource(com.example.recipeapp.R.drawable.ic_heart);
                binding.ivHeart.setImageTintList(android.content.res.ColorStateList.valueOf(Color.GRAY));
            }
            binding.tvLikesCount.setText(String.valueOf(count));
        }
    }
}

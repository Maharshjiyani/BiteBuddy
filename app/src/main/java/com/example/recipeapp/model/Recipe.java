package com.example.recipeapp.model;

import java.io.Serializable;
import java.util.List;

public class Recipe implements Serializable {
    private String id;
    private String userId;
    private String name;
    private String ingredients;
    private String process;
    private String cookingTime;
    private String imageUrl;
    private String authorName;
    private int likesCount;
    private boolean isLiked; // local state
    private long timestamp;

    // Required for Firestore
    public Recipe() {}

    public Recipe(String id, String userId, String name, String ingredients, String process, String cookingTime, String imageUrl, long timestamp, String authorName) {
        this.id = id;
        this.userId = userId;
        this.name = name;
        this.ingredients = ingredients;
        this.process = process;
        this.cookingTime = cookingTime;
        this.imageUrl = imageUrl;
        this.timestamp = timestamp;
        this.authorName = authorName;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getIngredients() { return ingredients; }
    public void setIngredients(String ingredients) { this.ingredients = ingredients; }

    public String getProcess() { return process; }
    public void setProcess(String process) { this.process = process; }
    
    public String getCookingTime() { return cookingTime; }
    public void setCookingTime(String cookingTime) { this.cookingTime = cookingTime; }
    
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }

    public int getLikesCount() { return likesCount; }
    public void setLikesCount(int likesCount) { this.likesCount = likesCount; }

    public boolean isLiked() { return isLiked; }
    public void setLiked(boolean liked) { isLiked = liked; }

    public static class Local {
        private String title;
        private String image;
        private List<String> ingredients;
        private List<String> instructions;

        public String getTitle() { return title; }
        public String getImage() { return image; }
        public List<String> getIngredients() { return ingredients; }
        public List<String> getInstructions() { return instructions; }
    }
}

package com.example.recipeapp.model;

public class User {
    private String uid;
    private String email;
    private java.util.List<String> likedRecipes = new java.util.ArrayList<>();
    private java.util.List<String> savedRecipes = new java.util.ArrayList<>();

    public User() {}

    public User(String uid, String email) {
        this.uid = uid;
        this.email = email;
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public java.util.List<String> getLikedRecipes() { return likedRecipes; }
    public void setLikedRecipes(java.util.List<String> likedRecipes) { this.likedRecipes = likedRecipes; }

    public java.util.List<String> getSavedRecipes() { return savedRecipes; }
    public void setSavedRecipes(java.util.List<String> savedRecipes) { this.savedRecipes = savedRecipes; }
}

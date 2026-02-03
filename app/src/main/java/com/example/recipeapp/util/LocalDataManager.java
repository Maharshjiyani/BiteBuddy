package com.example.recipeapp.util;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class LocalDataManager {
    private static final String PREF_NAME = "BiteBuddyPrefs";
    private static final String KEY_LIKED_RECIPES = "liked_recipes";
    private static final String KEY_SAVED_RECIPES = "saved_recipes";
    private static final String KEY_LIKES_COUNT_PREFIX = "likes_count_";

    private SharedPreferences prefs;

    public LocalDataManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void setLiked(String userId, String recipeId, boolean liked) {
        if (userId == null) return;
        String key = KEY_LIKED_RECIPES + "_" + userId;
        Set<String> likedSet = new HashSet<>(prefs.getStringSet(key, new HashSet<>()));
        if (liked) {
            likedSet.add(recipeId);
        } else {
            likedSet.remove(recipeId);
        }
        prefs.edit().putStringSet(key, likedSet).commit();
    }

    public boolean isLiked(String userId, String recipeId) {
        if (userId == null) return false;
        String key = KEY_LIKED_RECIPES + "_" + userId;
        Set<String> likedSet = prefs.getStringSet(key, new HashSet<>());
        return likedSet.contains(recipeId);
    }

    public void setLikedSet(String userId, Set<String> likedSet) {
        if (userId == null) return;
        prefs.edit().putStringSet(KEY_LIKED_RECIPES + "_" + userId, likedSet).commit();
    }

    public void setSaved(String userId, String recipeId, boolean saved) {
        if (userId == null) return;
        String key = KEY_SAVED_RECIPES + "_" + userId;
        Set<String> savedSet = new HashSet<>(prefs.getStringSet(key, new HashSet<>()));
        if (saved) {
            savedSet.add(recipeId);
        } else {
            savedSet.remove(recipeId);
        }
        prefs.edit().putStringSet(key, savedSet).commit();
    }

    public boolean isSaved(String userId, String recipeId) {
        if (userId == null) return false;
        String key = KEY_SAVED_RECIPES + "_" + userId;
        Set<String> savedSet = prefs.getStringSet(key, new HashSet<>());
        return savedSet.contains(recipeId);
    }

    public void setSavedSet(String userId, Set<String> savedSet) {
        if (userId == null) return;
        prefs.edit().putStringSet(KEY_SAVED_RECIPES + "_" + userId, savedSet).commit();
    }

    public Set<String> getSavedRecipeIds(String userId) {
        if (userId == null) return new HashSet<>();
        return prefs.getStringSet(KEY_SAVED_RECIPES + "_" + userId, new HashSet<>());
    }

    public void setLikesCount(String recipeId, int count) {
        if (recipeId == null) return;
        prefs.edit().putInt(KEY_LIKES_COUNT_PREFIX + recipeId, Math.max(0, count)).commit();
    }

    public int getLikesCount(String recipeId, int defaultCount) {
        if (recipeId == null) return defaultCount;
        return prefs.getInt(KEY_LIKES_COUNT_PREFIX + recipeId, defaultCount);
    }

    // Deprecated but keeping for compatibility if needed elsewhere temporarily
    public void updateAssetLikesCount(String recipeId, int delta) {
        int current = getLikesCount(recipeId, 0);
        setLikesCount(recipeId, current + delta);
    }

    public int getAssetLikesCount(String recipeId) {
        return getLikesCount(recipeId, 0);
    }
}

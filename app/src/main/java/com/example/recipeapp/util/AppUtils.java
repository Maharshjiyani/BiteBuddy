package com.example.recipeapp.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import com.example.recipeapp.model.Recipe;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class AppUtils {
    public static final String ADMIN_UID = "wu8W07HzkMSnQS3J6XVIoEuimqY2";

    // --- Animation Helpers ---
    
    public static void revealView(View view, long delay) {
        if (view == null) return;
        view.setTranslationY(50f);
        view.setAlpha(0f);
        view.setScaleX(0.95f);
        view.setScaleY(0.95f);
        view.animate()
                .translationY(0)
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(400)
                .setStartDelay(delay)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    public static void popIn(View view, long delay) {
        if (view == null) return;
        view.setScaleX(0.8f);
        view.setScaleY(0.8f);
        view.setAlpha(0f);
        view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(500)
                .setStartDelay(delay)
                .setInterpolator(new OvershootInterpolator(1.2f))
                .start();
    }

    public static void clickRebound(View view, Runnable endAction) {
        if (view == null) return;
        view.animate()
                .scaleX(0.95f)
                .scaleY(0.95f)
                .setDuration(100)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    view.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(100)
                            .setInterpolator(new OvershootInterpolator())
                            .withEndAction(endAction)
                            .start();
                })
                .start();
    }

    // --- JSON & Recipe Helpers ---

    public static List<Recipe> loadRecipesFromAssets(Context context) {
        String json = null;
        try {
            InputStream is = context.getAssets().open("cooking.json");
            int size = is.available();
            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();
            json = new String(buffer, "UTF-8");
        } catch (IOException ex) {
            ex.printStackTrace();
            return new ArrayList<>();
        }

        Gson gson = new Gson();
        Type listType = new TypeToken<List<Recipe.Local>>() {}.getType();
        List<Recipe.Local> localRecipes = gson.fromJson(json, listType);

        String[] authors = {
                "Aisha Sharma", "Rahul Mehra", "Priya Patel", "Arjun Singh",
                "Sneha Reddy", "Vikram Malhotra", "Ananya Iyer", "Kabir Das",
                "Zoya Khan", "Rohan Gupta", "Ishani Bose", "Advait Joshi"
        };

        List<Recipe> recipes = new ArrayList<>();
        if (localRecipes != null) {
            for (int j = 0; j < localRecipes.size(); j++) {
                Recipe.Local lr = localRecipes.get(j);
                Recipe r = new Recipe();
                r.setName(lr.getTitle());
                r.setImageUrl("file:///android_asset/" + lr.getImage().replace("\\", "/"));
                
                // Assign Author (group of 4 per author)
                int authorIndex = (j / 4) % authors.length;
                r.setAuthorName(authors[authorIndex]);
                r.setUserId("system_author_" + authorIndex); // For consistency

                StringBuilder sbIng = new StringBuilder();
                if (lr.getIngredients() != null) {
                    for (int i = 0; i < lr.getIngredients().size(); i++) {
                        sbIng.append(lr.getIngredients().get(i));
                        if (i < lr.getIngredients().size() - 1) sbIng.append(", ");
                    }
                }
                r.setIngredients(sbIng.toString());

                StringBuilder sbInst = new StringBuilder();
                if (lr.getInstructions() != null) {
                    for (int i = 0; i < lr.getInstructions().size(); i++) {
                        sbInst.append(lr.getInstructions().get(i));
                        if (i < lr.getInstructions().size() - 1) sbInst.append("\n\n");
                    }
                }
                r.setProcess(sbInst.toString());
                
                r.setCookingTime(estimateCookingTime(lr)); 
                r.setId("asset_" + lr.getTitle().hashCode());
                
                // Initialize likes count from local data
                LocalDataManager dm = new LocalDataManager(context);
                r.setLikesCount(dm.getLikesCount(r.getId(), 0));
                
                recipes.add(r);
            }
        }
        return recipes;
    }

    private static String estimateCookingTime(Recipe.Local lr) {
        int ingredientCount = lr.getIngredients() != null ? lr.getIngredients().size() : 0;
        int instructionCount = lr.getInstructions() != null ? lr.getInstructions().size() : 0;
        
        double estimatedMinutes = 3 + (ingredientCount * 0.3) + (instructionCount * 0.6);
        
        if (lr.getInstructions() != null) {
            String allInstructions = String.join(" ", lr.getInstructions()).toLowerCase();
            if (allInstructions.contains("soak")) estimatedMinutes += 30;
            if (allInstructions.contains("ferment") || allInstructions.contains("rest the batter")) estimatedMinutes += 45;
            if (allInstructions.contains("bake") || allInstructions.contains("baked")) estimatedMinutes += 35;
            if (allInstructions.contains("pressure cook")) estimatedMinutes += 20;
            if (allInstructions.contains("refrigerate") || allInstructions.contains("cool completely")) estimatedMinutes += 15;
        }
        
        int roundedMinutes = (int) (Math.round(estimatedMinutes / 5.0) * 5); 
        if (roundedMinutes < 5) roundedMinutes = 5;
        if (roundedMinutes > 120) roundedMinutes = 120; 

        return roundedMinutes + " min";
    }

    // --- Pin & Lock Helpers ---

    private static final String PREF_NAME = "AppLockPrefs";
    private static final String KEY_PIN = "app_pin";
    private static final String KEY_LOCK_ENABLED = "lock_enabled";

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static void setPin(Context context, String pin) {
        getPrefs(context).edit().putString(KEY_PIN, pin).apply();
    }

    public static String getPin(Context context) {
        return getPrefs(context).getString(KEY_PIN, "");
    }

    public static void setLockEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_LOCK_ENABLED, enabled).apply();
    }

    public static boolean isLockEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_LOCK_ENABLED, false) && !getPin(context).isEmpty();
    }

    public static void clearPin(Context context) {
        getPrefs(context).edit().remove(KEY_PIN).remove(KEY_LOCK_ENABLED).apply();
    }

    public static boolean checkPin(Context context, String enteredPin) {
        return getPin(context).equals(enteredPin);
    }
}

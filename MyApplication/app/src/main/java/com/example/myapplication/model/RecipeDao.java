package com.example.myapplication.model;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface RecipeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Recipe recipe);

    @Update
    void update(Recipe recipe);

    @Delete
    void delete(Recipe recipe);

    @Query("DELETE FROM recipes WHERE firebaseId = :firebaseId")
    void deleteByFirebaseId(String firebaseId);

    @Query("SELECT * FROM recipes ORDER BY timestamp DESC")
    List<Recipe> getAllRecipes();

    @Query("SELECT * FROM recipes WHERE category = :category ORDER BY timestamp DESC")
    List<Recipe> getRecipesByCategory(String category);

    @Query("SELECT * FROM recipes ORDER BY likesCount DESC, timestamp DESC")
    List<Recipe> getTrendingRecipes();

    @Query("SELECT * FROM recipes WHERE category = :category ORDER BY likesCount DESC, timestamp DESC")
    List<Recipe> getTrendingRecipesByCategory(String category);

    @Query("SELECT * FROM recipes WHERE authorEmail = :email ORDER BY timestamp DESC")
    List<Recipe> getRecipesByAuthor(String email);

    @Query("SELECT COUNT(*) FROM recipes WHERE authorEmail = :email")
    int getRecipesCountByAuthor(String email);

    @Query("SELECT * FROM recipes WHERE isLiked = 1 ORDER BY timestamp DESC")
    List<Recipe> getLikedRecipes();

    @Query("SELECT * FROM recipes WHERE firebaseId = :firebaseId LIMIT 1")
    Recipe getRecipeByFirebaseId(String firebaseId);

    @Query("SELECT * FROM recipes WHERE (title LIKE :query OR description LIKE :query) " +
           "AND (:category = 'Tất cả' OR category = :category) " +
           "AND (duration <= :maxDuration) ORDER BY timestamp DESC")
    List<Recipe> searchRecipes(String query, String category, int maxDuration);
}

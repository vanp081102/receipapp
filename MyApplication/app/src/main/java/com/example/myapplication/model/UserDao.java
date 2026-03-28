package com.example.myapplication.model;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface UserDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(User user);

    @Update
    void update(User user);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertOrUpdate(User user);

    @Delete
    void delete(User user);

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    User getUserByEmail(String email);

    @Query("SELECT EXISTS(SELECT * FROM users WHERE email = :email)")
    boolean isUserExists(String email);

    @Query("SELECT EXISTS(SELECT * FROM users WHERE username = :username AND email != :excludeEmail)")
    boolean isUsernameTaken(String username, String excludeEmail);

    @Query("SELECT EXISTS(SELECT * FROM users WHERE fullName = :fullName AND email != :excludeEmail)")
    boolean isFullNameTaken(String fullName, String excludeEmail);

    @Query("SELECT * FROM users ORDER BY email ASC")
    List<User> getAllUsers();

    @Query("SELECT * FROM users WHERE email LIKE '%' || :query || '%'")
    List<User> searchUsers(String query);
}

package com.example.myapplication.model;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface NotificationDao {
    @Insert
    void insert(Notification notification);

    @Query("SELECT * FROM notifications WHERE receiverEmail = :email ORDER BY timestamp DESC")
    List<Notification> getNotificationsForUser(String email);

    @Query("UPDATE notifications SET isRead = 1 WHERE receiverEmail = :email")
    void markAllAsRead(String email);
    
    @Query("SELECT * FROM notifications WHERE firebaseId = :firebaseId")
    Notification getByFirebaseId(String firebaseId);

    @Update
    void update(Notification notification);
}

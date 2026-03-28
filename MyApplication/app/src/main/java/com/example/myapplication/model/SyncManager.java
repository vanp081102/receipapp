package com.example.myapplication.model;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class SyncManager {
    private static final String TAG = "SyncManager";
    private static SyncManager instance;
    private DatabaseReference mDatabase;
    private AppDatabase localDb;
    private Context mContext;

    private SyncManager(Context context) {
        this.mContext = context.getApplicationContext();
        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        localDb = AppDatabase.getInstance(context);
    }

    public static synchronized SyncManager getInstance(Context context) {
        if (instance == null) {
            instance = new SyncManager(context.getApplicationContext());
        }
        return instance;
    }

    public static synchronized SyncManager getInstance() {
        if (instance == null) {
            throw new RuntimeException("SyncManager must be initialized with context first");
        }
        return instance;
    }

    public interface SyncCallback {
        void onSuccess(String firebaseId);
        void onFailure(Exception e);
    }

    public void startSyncingRecipes() {
        mDatabase.child("recipes").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                new Thread(() -> {
                    for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                        Recipe remoteRecipe = postSnapshot.getValue(Recipe.class);
                        if (remoteRecipe != null) {
                            Recipe localRecipe = localDb.recipeDao().getRecipeByFirebaseId(remoteRecipe.firebaseId);
                            if (localRecipe == null) {
                                localDb.recipeDao().insert(remoteRecipe);
                            } else {
                                remoteRecipe.id = localRecipe.id;
                                // QUAN TRỌNG: Giữ lại trạng thái isLiked từ database local 
                                // vì thông tin này mang tính cá nhân, không có trên node recipes chung
                                remoteRecipe.isLiked = localRecipe.isLiked;
                                localDb.recipeDao().update(remoteRecipe);
                            }
                        }
                    }
                }).start();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Lỗi đồng bộ: " + error.getMessage());
            }
        });

        // Đồng bộ thêm danh sách like của user hiện tại
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getEmail() != null) {
            startSyncingUserLikes(user.getEmail());
        }
    }

    public void startSyncingUserLikes(String email) {
        String encodedEmail = email.replace(".", ",");
        mDatabase.child("user_likes").child(encodedEmail).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                new Thread(() -> {
                    List<String> likedIds = new ArrayList<>();
                    for (DataSnapshot likeSnapshot : snapshot.getChildren()) {
                        likedIds.add(likeSnapshot.getKey());
                    }

                    List<Recipe> allRecipes = localDb.recipeDao().getAllRecipes();
                    for (Recipe recipe : allRecipes) {
                        boolean shouldBeLiked = likedIds.contains(recipe.firebaseId);
                        if (recipe.isLiked != shouldBeLiked) {
                            recipe.isLiked = shouldBeLiked;
                            localDb.recipeDao().update(recipe);
                        }
                    }
                }).start();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Lỗi đồng bộ like: " + error.getMessage());
            }
        });
    }

    public void uploadRecipe(Recipe recipe, SyncCallback callback) {
        uploadImage(recipe.imageUri, "covers", new ImageUploadCallback() {
            @Override
            public void onSuccess(String coverUrl) {
                recipe.imageUri = coverUrl;
                uploadStepImages(recipe.stepImages, new StepImagesUploadCallback() {
                    @Override
                    public void onSuccess(String updatedStepImages) {
                        recipe.stepImages = updatedStepImages;
                        String key = mDatabase.child("recipes").push().getKey();
                        if (key == null) {
                            callback.onFailure(new Exception("Không thể tạo key"));
                            return;
                        }
                        recipe.firebaseId = key;
                        mDatabase.child("recipes").child(key).setValue(recipe)
                                .addOnSuccessListener(aVoid -> callback.onSuccess(key))
                                .addOnFailureListener(callback::onFailure);
                    }
                    @Override
                    public void onFailure(Exception e) { callback.onFailure(e); }
                });
            }
            @Override
            public void onFailure(Exception e) { callback.onFailure(e); }
        });
    }

    private void uploadImage(String uriString, String folder, ImageUploadCallback callback) {
        if (uriString == null || uriString.isEmpty() || uriString.startsWith("http") || uriString.equals("null")) {
            callback.onSuccess(uriString);
            return;
        }

        new Thread(() -> {
            try {
                Uri fileUri = Uri.parse(uriString);
                byte[] bytes = getBytesFromUri(fileUri);
                if (bytes == null) {
                    callback.onSuccess("");
                    return;
                }

                String apiKey = "76dbab72534f69885dd9bb2879c9a705";
                String base64Image = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
                
                String urlParameters = "key=" + apiKey + "&image=" + URLEncoder.encode(base64Image, "UTF-8");
                URL url = new URL("https://api.imgbb.com/1/upload");
                
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                
                OutputStream os = conn.getOutputStream();
                os.write(urlParameters.getBytes("UTF-8"));
                os.flush();
                os.close();

                if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                    Scanner s = new Scanner(conn.getInputStream()).useDelimiter("\\A");
                    String response = s.hasNext() ? s.next() : "";
                    
                    org.json.JSONObject json = new org.json.JSONObject(response);
                    String imageUrl = json.getJSONObject("data").getString("url");
                    callback.onSuccess(imageUrl);
                } else {
                    callback.onFailure(new Exception("ImgBB error: " + conn.getResponseCode()));
                }
            } catch (Exception e) {
                Log.e(TAG, "Lỗi upload ImgBB: " + e.getMessage());
                callback.onFailure(e);
            }
        }).start();
    }

    private byte[] getBytesFromUri(Uri uri) {
        try {
            InputStream inputStream = mContext.getContentResolver().openInputStream(uri);
            if (inputStream == null) return null;
            ByteArrayOutputStream byteBuffer = new ByteArrayOutputStream();
            int bufferSize = 1024;
            byte[] buffer = new byte[bufferSize];
            int len;
            while ((len = inputStream.read(buffer)) != -1) {
                byteBuffer.write(buffer, 0, len);
            }
            return byteBuffer.toByteArray();
        } catch (Exception e) {
            Log.e(TAG, "getBytesFromUri error: " + e.getMessage());
            return null;
        }
    }

    private void uploadStepImages(String stepImagesStr, StepImagesUploadCallback callback) {
        if (stepImagesStr == null || stepImagesStr.trim().isEmpty()) {
            callback.onSuccess("");
            return;
        }
        String[] uris = stepImagesStr.split("; ");
        String[] results = new String[uris.length];
        uploadStepImageSequential(uris, 0, results, callback);
    }

    private void uploadStepImageSequential(String[] uris, int index, String[] results, StepImagesUploadCallback callback) {
        if (index >= uris.length) {
            callback.onSuccess(join(results));
            return;
        }
        String uri = uris[index].trim();
        if (uri.isEmpty() || uri.startsWith("http")) {
            results[index] = uri;
            uploadStepImageSequential(uris, index + 1, results, callback);
            return;
        }
        uploadImage(uri, "steps", new ImageUploadCallback() {
            @Override
            public void onSuccess(String downloadUrl) {
                results[index] = downloadUrl;
                uploadStepImageSequential(uris, index + 1, results, callback);
            }
            @Override
            public void onFailure(Exception e) {
                results[index] = "";
                uploadStepImageSequential(uris, index + 1, results, callback);
            }
        });
    }

    private String join(String[] arr) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length; i++) {
            if (i > 0) sb.append("; ");
            sb.append(arr[i] != null ? arr[i] : "");
        }
        return sb.toString();
    }

    private interface ImageUploadCallback { void onSuccess(String downloadUrl); void onFailure(Exception e); }
    private interface StepImagesUploadCallback { void onSuccess(String updatedStepImages); void onFailure(Exception e); }
}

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
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Scanner;
import java.util.Set;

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

    public interface BulkSyncCallback {
        void onFinished(int success, int fails);
    }

    public String encodeEmail(String email) {
        if (email == null) return null;
        return email.trim().toLowerCase().replace(".", ",");
    }

    public void startSyncingRecipes() {
        mDatabase.child("recipes").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                new Thread(() -> {
                    Set<String> remoteIds = new HashSet<>();
                    for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                        Recipe remoteRecipe = postSnapshot.getValue(Recipe.class);
                        if (remoteRecipe != null) {
                            String fId = postSnapshot.getKey();
                            remoteRecipe.firebaseId = fId;
                            
                            remoteIds.add(fId);
                            Recipe localRecipe = localDb.recipeDao().getRecipeByFirebaseId(fId);
                            if (localRecipe == null) {
                                localDb.recipeDao().insert(remoteRecipe);
                            } else {
                                remoteRecipe.id = localRecipe.id;
                                remoteRecipe.isLiked = localRecipe.isLiked;
                                localDb.recipeDao().update(remoteRecipe);
                            }
                        }
                    }

                    List<Recipe> allLocal = localDb.recipeDao().getAllRecipes();
                    for (Recipe local : allLocal) {
                        if (local.firebaseId != null && !remoteIds.contains(local.firebaseId)) {
                            localDb.recipeDao().delete(local);
                        }
                    }
                }).start();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Lỗi đồng bộ recipes: " + error.getMessage());
            }
        });

        String email = AuthManager.getInstance(mContext).getCurrentUserEmail(mContext);
        if (email != null) {
            startSyncingUserLikes(email);
        }
    }

    public void startSyncingProducts(OnProductsSyncedListener listener) {
        mDatabase.child("products").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Product> products = new ArrayList<>();
                for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                    Product product = postSnapshot.getValue(Product.class);
                    if (product != null) {
                        product.firebaseId = postSnapshot.getKey();
                        products.add(product);
                    }
                }
                if (listener != null) {
                    listener.onSynced(products);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Lỗi đồng bộ products: " + error.getMessage());
            }
        });
    }

    public interface OnProductsSyncedListener {
        void onSynced(List<Product> products);
    }

    public void startSyncingUserLikes(String email) {
        String encodedEmail = encodeEmail(email);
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
                        
                        if (recipe.firebaseId == null || recipe.firebaseId.isEmpty()) {
                            String key = mDatabase.child("recipes").push().getKey();
                            if (key == null) {
                                callback.onFailure(new Exception("Không thể tạo key"));
                                return;
                            }
                            recipe.firebaseId = key;
                            mDatabase.child("recipes").child(key).setValue(recipe)
                                    .addOnSuccessListener(aVoid -> {
                                        syncAllUserStats(recipe.authorEmail);
                                        callback.onSuccess(key);
                                    })
                                    .addOnFailureListener(callback::onFailure);
                        } else {
                            mDatabase.child("recipes").child(recipe.firebaseId).setValue(recipe)
                                    .addOnSuccessListener(aVoid -> {
                                        syncAllUserStats(recipe.authorEmail);
                                        callback.onSuccess(recipe.firebaseId);
                                    })
                                    .addOnFailureListener(callback::onFailure);
                        }
                    }
                    @Override
                    public void onFailure(Exception e) { callback.onFailure(e); }
                });
            }
            @Override
            public void onFailure(Exception e) { callback.onFailure(e); }
        });
    }

    public void bulkUploadRecipes(List<Recipe> recipes, BulkSyncCallback callback) {
        new Thread(() -> {
            int total = recipes.size();
            final int[] processedCount = {0};
            final int[] successCount = {0};
            final int[] failCount = {0};

            if (total == 0) {
                callback.onFinished(0, 0);
                return;
            }

            for (Recipe recipe : recipes) {
                if (recipe.authorEmail == null || recipe.authorEmail.isEmpty()) {
                    recipe.authorEmail = "admin@admin.com";
                }
                if (recipe.timestamp == 0) {
                    recipe.timestamp = System.currentTimeMillis();
                }

                uploadRecipe(recipe, new SyncCallback() {
                    @Override
                    public void onSuccess(String firebaseId) {
                        synchronized (processedCount) {
                            successCount[0]++;
                            processedCount[0]++;
                            if (processedCount[0] == total) {
                                syncAllUserStats(recipes.get(0).authorEmail);
                                callback.onFinished(successCount[0], failCount[0]);
                            }
                        }
                    }

                    @Override
                    public void onFailure(Exception e) {
                        synchronized (processedCount) {
                            failCount[0]++;
                            processedCount[0]++;
                            if (processedCount[0] == total) {
                                syncAllUserStats(recipes.get(0).authorEmail);
                                callback.onFinished(successCount[0], failCount[0]);
                            }
                        }
                    }
                });

                try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            }
        }).start();
    }

    public void uploadProduct(Product product, SyncCallback callback) {
        uploadImage(product.imagePath, "products", new ImageUploadCallback() {
            @Override
            public void onSuccess(String imageUrl) {
                product.imagePath = imageUrl;
                String finalKey = product.firebaseId;
                if (finalKey == null || finalKey.isEmpty()) {
                    finalKey = mDatabase.child("products").push().getKey();
                }
                if (finalKey == null) {
                    callback.onFailure(new Exception("Không thể tạo key cho sản phẩm"));
                    return;
                }
                product.firebaseId = finalKey;
                final String firebaseIdToReturn = finalKey;
                mDatabase.child("products").child(finalKey).setValue(product)
                        .addOnSuccessListener(aVoid -> callback.onSuccess(firebaseIdToReturn))
                        .addOnFailureListener(callback::onFailure);
            }

            @Override
            public void onFailure(Exception e) {
                callback.onFailure(e);
            }
        });
    }

    public void bulkUploadProducts(List<Product> products, BulkSyncCallback callback) {
        new Thread(() -> {
            int total = products.size();
            final int[] processedCount = {0};
            final int[] successCount = {0};
            final int[] failCount = {0};

            if (total == 0) {
                callback.onFinished(0, 0);
                return;
            }

            for (Product product : products) {
                uploadProduct(product, new SyncCallback() {
                    @Override
                    public void onSuccess(String firebaseId) {
                        synchronized (processedCount) {
                            successCount[0]++;
                            processedCount[0]++;
                            if (processedCount[0] == total) {
                                callback.onFinished(successCount[0], failCount[0]);
                            }
                        }
                    }

                    @Override
                    public void onFailure(Exception e) {
                        synchronized (processedCount) {
                            failCount[0]++;
                            processedCount[0]++;
                            if (processedCount[0] == total) {
                                callback.onFinished(successCount[0], failCount[0]);
                            }
                        }
                    }
                });
                try { Thread.sleep(200); } catch (InterruptedException ignored) {}
            }
        }).start();
    }

    public void followUser(String currentUserEmail, String targetAuthorEmail) {
        if (currentUserEmail == null || targetAuthorEmail == null) return;
        String currentEncoded = encodeEmail(currentUserEmail);
        String targetEncoded = encodeEmail(targetAuthorEmail);

        mDatabase.child("follows").child(currentEncoded).child("following").child(targetEncoded).setValue(true);
        mDatabase.child("follows").child(targetEncoded).child("followers").child(currentEncoded).setValue(true)
                .addOnSuccessListener(aVoid -> {
                    syncAllUserStats(currentUserEmail);
                    syncAllUserStats(targetAuthorEmail);
                });
    }

    public void unfollowUser(String currentUserEmail, String targetAuthorEmail) {
        if (currentUserEmail == null || targetAuthorEmail == null) return;
        String currentEncoded = encodeEmail(currentUserEmail);
        String targetEncoded = encodeEmail(targetAuthorEmail);

        mDatabase.child("follows").child(currentEncoded).child("following").child(targetEncoded).removeValue();
        mDatabase.child("follows").child(targetEncoded).child("followers").child(currentEncoded).removeValue()
                .addOnSuccessListener(aVoid -> {
                    syncAllUserStats(currentUserEmail);
                    syncAllUserStats(targetAuthorEmail);
                });
    }

    public void syncAllUserStats(String email) {
        if (email == null) return;
        recalculateRecipeCount(email);
        recalculateFollowStats(email);
    }

    public void recalculateRecipeCount(String email) {
        if (email == null) return;
        mDatabase.child("recipes").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int count = 0;
                for (DataSnapshot ds : snapshot.getChildren()) {
                    Recipe r = ds.getValue(Recipe.class);
                    if (r != null && r.authorEmail != null && email.equalsIgnoreCase(r.authorEmail.trim())) {
                        count++;
                    }
                }
                String encodedEmail = encodeEmail(email);
                mDatabase.child("users").child(encodedEmail).child("recipesCount").setValue(count);
                updateLocalUserStats(email, "recipesCount", count);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    public void recalculateFollowStats(String email) {
        if (email == null) return;
        String encodedEmail = encodeEmail(email);
        
        mDatabase.child("follows").child(encodedEmail).child("followers").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int count = (int) snapshot.getChildrenCount();
                mDatabase.child("users").child(encodedEmail).child("followersCount").setValue(count);
                updateLocalUserStats(email, "followersCount", count);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        mDatabase.child("follows").child(encodedEmail).child("following").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int count = (int) snapshot.getChildrenCount();
                mDatabase.child("users").child(encodedEmail).child("followingCount").setValue(count);
                updateLocalUserStats(email, "followingCount", count);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateLocalUserStats(String email, String field, int value) {
        new Thread(() -> {
            User user = localDb.userDao().getUserByEmail(email);
            if (user != null) {
                boolean changed = false;
                if (field.equals("followersCount") && user.followersCount != value) {
                    user.followersCount = value;
                    changed = true;
                } else if (field.equals("followingCount") && user.followingCount != value) {
                    user.followingCount = value;
                    changed = true;
                } else if (field.equals("recipesCount") && user.recipesCount != value) {
                    user.recipesCount = value;
                    changed = true;
                }
                if (changed) {
                    localDb.userDao().update(user);
                }
            }
        }).start();
    }

    public void uploadImage(String uriString, String folder, ImageUploadCallback callback) {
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
                    
                    JSONObject json = new JSONObject(response);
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

    public interface ImageUploadCallback { void onSuccess(String downloadUrl); void onFailure(Exception e); }
    private interface StepImagesUploadCallback { void onSuccess(String updatedStepImages); void onFailure(Exception e); }
}

package com.example.myapplication.controller;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.airbnb.lottie.LottieAnimationView;
import com.example.myapplication.R;
import com.google.android.material.button.MaterialButton;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ScanActivity extends AppCompatActivity {

    private ImageView ivPreview;
    private LottieAnimationView lavScanning;
    private MaterialButton btnGallery, btnCamera, btnProcess;
    private Bitmap selectedBitmap;
    private Uri imageUri;
    private String scanMode;

    private final OkHttpClient httpClient = new OkHttpClient();
    private final String GOOGLE_CLOUD_VISION_API_KEY = "AIzaSyD8qXY0HGc8UcBbY0mjUKGvdq8pzQkzp3c";

    private final ActivityResultLauncher<Intent> pickImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri originalUri = result.getData().getData();
                    try {
                        selectedBitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), originalUri);
                        imageUri = saveBitmapToCache(selectedBitmap);
                        ivPreview.setImageBitmap(selectedBitmap);
                        btnProcess.setVisibility(View.VISIBLE);
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
    );

    private final ActivityResultLauncher<Intent> captureImageLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK) {
                    try {
                        if (imageUri != null) {
                            selectedBitmap = MediaStore.Images.Media.getBitmap(this.getContentResolver(), imageUri);
                            ivPreview.setImageBitmap(selectedBitmap);
                            btnProcess.setVisibility(View.VISIBLE);
                        }
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        scanMode = getIntent().getStringExtra("scan_mode");

        ivPreview = findViewById(R.id.ivPreview);
        lavScanning = findViewById(R.id.lavScanning);
        btnGallery = findViewById(R.id.btnGallery);
        btnCamera = findViewById(R.id.btnCamera);
        btnProcess = findViewById(R.id.btnProcess);

        findViewById(R.id.ivBack).setOnClickListener(v -> finish());

        btnGallery.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pickImageLauncher.launch(intent);
        });

        btnCamera.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 100);
            } else {
                openCamera();
            }
        });

        btnProcess.setOnClickListener(v -> startVisualSearchFlow());
    }

    private void openCamera() {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.TITLE, "New Picture");
        values.put(MediaStore.Images.Media.DESCRIPTION, "From Camera");
        imageUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);

        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, imageUri);
        captureImageLauncher.launch(intent);
    }

    private Uri saveBitmapToCache(Bitmap bitmap) {
        try {
            File cachePath = new File(getExternalCacheDir(), "images");
            cachePath.mkdirs();
            File file = new File(cachePath, "temp_image.jpg");
            FileOutputStream stream = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 100, stream);
            stream.close();
            return Uri.fromFile(file);
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    private void startVisualSearchFlow() {
        if (selectedBitmap == null) return;

        setLoading(true);
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        selectedBitmap.compress(Bitmap.CompressFormat.JPEG, 60, byteArrayOutputStream);
        byte[] imageBytes = byteArrayOutputStream.toByteArray();
        String base64Image = Base64.encodeToString(imageBytes, Base64.NO_WRAP);

        callGoogleVisionAPI(base64Image);
    }

    private void callGoogleVisionAPI(String base64Image) {
        String url = "https://vision.googleapis.com/v1/images:annotate?key=" + GOOGLE_CLOUD_VISION_API_KEY;

        JsonObject requestJson = new JsonObject();
        JsonArray requestsArray = new JsonArray();
        JsonObject singleRequest = new JsonObject();
        
        JsonObject imageObject = new JsonObject();
        imageObject.addProperty("content", base64Image);
        
        JsonArray featuresArray = new JsonArray();
        JsonObject webDetectionFeature = new JsonObject();
        webDetectionFeature.addProperty("type", "WEB_DETECTION");
        webDetectionFeature.addProperty("maxResults", 15);
        featuresArray.add(webDetectionFeature);

        JsonObject labelDetectionFeature = new JsonObject();
        labelDetectionFeature.addProperty("type", "LABEL_DETECTION");
        labelDetectionFeature.addProperty("maxResults", 10);
        featuresArray.add(labelDetectionFeature);

        if (!"drink".equals(scanMode)) {
            JsonObject textDetectionFeature = new JsonObject();
            textDetectionFeature.addProperty("type", "TEXT_DETECTION");
            featuresArray.add(textDetectionFeature);
        }

        singleRequest.add("image", imageObject);
        singleRequest.add("features", featuresArray);
        requestsArray.add(singleRequest);
        requestJson.add("requests", requestsArray);

        RequestBody body = RequestBody.create(
                MediaType.parse("application/json; charset=utf-8"),
                requestJson.toString()
        );

        Request request = new Request.Builder()
                .url(url)
                .post(body)
                .build();

        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> {
                    setLoading(false);
                    Toast.makeText(ScanActivity.this, "Lỗi kết nối: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "No error body";
                    Log.e("API_ERROR", "Error code: " + response.code() + " | Body: " + errorBody);
                    runOnUiThread(() -> {
                        setLoading(false);
                        Toast.makeText(ScanActivity.this, "Lỗi API: " + response.code(), Toast.LENGTH_SHORT).show();
                    });
                    return;
                }

                String responseBody = response.body().string();
                
                try {
                    JsonObject jsonObject = JsonParser.parseString(responseBody).getAsJsonObject();
                    JsonArray responses = jsonObject.getAsJsonArray("responses");
                    JsonObject firstResponse = responses.get(0).getAsJsonObject();
                    
                    String detectedText = "";
                    if (firstResponse.has("textAnnotations")) {
                        JsonArray textAnnotations = firstResponse.getAsJsonArray("textAnnotations");
                        if (textAnnotations.size() > 0) {
                            detectedText = textAnnotations.get(0).getAsJsonObject().get("description").getAsString().replace("\n", " ").trim();
                        }
                    }

                    ArrayList<String> labels = new ArrayList<>();
                    if (firstResponse.has("labelAnnotations")) {
                        JsonArray labelAnnotations = firstResponse.getAsJsonArray("labelAnnotations");
                        for (JsonElement element : labelAnnotations) {
                            labels.add(element.getAsJsonObject().get("description").getAsString().toLowerCase());
                        }
                    }

                    JsonObject webDetection = firstResponse.getAsJsonObject("webDetection");
                    if (webDetection != null) {
                        // 1. Tìm trang web chứa ảnh trùng khớp
                        if (webDetection.has("pagesWithMatchingImages")) {
                            JsonArray pages = webDetection.getAsJsonArray("pagesWithMatchingImages");
                            if (pages.size() > 0) {
                                String firstPageUrl = pages.get(0).getAsJsonObject().get("url").getAsString();
                                scrapeWebsiteData(firstPageUrl, labels);
                                return;
                            }
                        }

                        // 2. Ưu tiên TEXT_DETECTION
                        if (!"drink".equals(scanMode) && detectedText.length() > 3) {
                            String finalDetectedText = detectedText;
                            runOnUiThread(() -> {
                                setLoading(false);
                                goToResultActivity(finalDetectedText, "Phát hiện thông tin: " + finalDetectedText, "", labels);
                            });
                            return;
                        }

                        // 3. Xử lý Entities
                        if (webDetection.has("webEntities")) {
                            JsonArray entities = webDetection.getAsJsonArray("webEntities");
                            String bestTitle = null;
                            StringBuilder relatedDesc = new StringBuilder("Thông tin gần đúng: ");
                            int count = 0;

                            for (JsonElement element : entities) {
                                JsonObject entity = element.getAsJsonObject();
                                if (entity.has("description")) {
                                    String desc = entity.get("description").getAsString();
                                    String descLower = desc.toLowerCase();
                                    
                                    if ("drink".equals(scanMode)) {
                                        if (descLower.contains("tea") || descLower.contains("coffee") || 
                                            descLower.contains("matcha") || descLower.contains("juice") ||
                                            descLower.contains("drink")) {
                                            if (bestTitle == null) bestTitle = desc;
                                            if (count < 4) {
                                                relatedDesc.append(desc).append(", ");
                                                count++;
                                            }
                                        }
                                    } else {
                                        if (bestTitle == null) bestTitle = desc;
                                    }
                                }
                            }

                            if (bestTitle != null) {
                                String finalTitle = bestTitle;
                                String finalDesc = relatedDesc.toString().replaceAll(", $", "");
                                runOnUiThread(() -> {
                                    setLoading(false);
                                    goToResultActivity(finalTitle, finalDesc, "", labels);
                                });
                                return;
                            }
                        }

                        // 4. Fallback: Best Guess
                        if (webDetection.has("bestGuessLabels")) {
                            String guess = webDetection.getAsJsonArray("bestGuessLabels").get(0).getAsJsonObject().get("label").getAsString();
                            runOnUiThread(() -> {
                                setLoading(false);
                                goToResultActivity(guess, "Kết quả nhận diện: " + guess, "", labels);
                            });
                            return;
                        }
                    }
                    noResultsFound();
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        setLoading(false);
                        Toast.makeText(ScanActivity.this, "Lỗi xử lý dữ liệu", Toast.LENGTH_SHORT).show();
                    });
                }
            }
        });
    }

    private void goToResultActivity(String title, String description, String url, ArrayList<String> labels) {
        Intent intent = new Intent(ScanActivity.this, ScanResultActivity.class);
        intent.putExtra("title", title);
        intent.putExtra("description", description);
        intent.putExtra("url", url);
        intent.putStringArrayListExtra("labels", labels);
        if (imageUri != null) {
            intent.putExtra("image_uri", imageUri.toString());
        }
        startActivity(intent);
    }

    private void scrapeWebsiteData(String url, ArrayList<String> labels) {
        new Thread(() -> {
            try {
                Document doc = Jsoup.connect(url)
                        .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/91.0.4472.124 Safari/537.36")
                        .timeout(10000)
                        .get();
                String title = doc.title();
                String description = doc.select("meta[name=description]").attr("content");
                if (description.isEmpty()) description = doc.select("meta[property=og:description]").attr("content");
                
                String finalTitle = title;
                String finalDescription = description;
                runOnUiThread(() -> {
                    setLoading(false);
                    goToResultActivity(finalTitle, finalDescription, url, labels);
                });
            } catch (IOException e) {
                runOnUiThread(() -> {
                    setLoading(false);
                    goToResultActivity("Kết quả quét", "Truy cập URL để xem chi tiết", url, labels);
                });
            }
        }).start();
    }

    private void noResultsFound() {
        runOnUiThread(() -> {
            setLoading(false);
            Toast.makeText(this, "Không tìm thấy thông tin phù hợp", Toast.LENGTH_LONG).show();
        });
    }

    private void setLoading(boolean isLoading) {
        lavScanning.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        btnGallery.setEnabled(!isLoading);
        btnCamera.setEnabled(!isLoading);
        btnProcess.setVisibility(isLoading ? View.GONE : View.VISIBLE);
    }
}

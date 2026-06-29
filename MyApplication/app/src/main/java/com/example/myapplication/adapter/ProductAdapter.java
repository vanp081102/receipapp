package com.example.myapplication.adapter;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.example.myapplication.R;
import com.example.myapplication.controller.LoginActivity;
import com.example.myapplication.controller.ProductDetailActivity;
import com.example.myapplication.model.Product;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

public class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.ProductViewHolder> {

    private Context context;
    private List<Product> productList;
    private String currentUserEmail;
    private DatabaseReference mDatabase;

    public ProductAdapter(Context context, List<Product> productList) {
        this.context = context;
        this.productList = productList;
        this.mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        SharedPreferences prefs = context.getSharedPreferences(LoginActivity.PREFS_NAME, Context.MODE_PRIVATE);
        this.currentUserEmail = prefs.getString(LoginActivity.KEY_CURRENT_USER_EMAIL, null);
    }

    @NonNull
    @Override
    public ProductViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_product, parent, false);
        return new ProductViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ProductViewHolder holder, int position) {
        Product product = productList.get(position);
        holder.tvTitle.setText(product.name);
        holder.tvInfo.setText(product.category);
        
        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
        holder.tvPrice.setText(formatter.format(product.price));

        // Lấy ảnh đầu tiên nếu có nhiều ảnh phân cách bằng dấu ;
        String displayImage = product.imagePath;
        if (displayImage != null && displayImage.contains(";")) {
            displayImage = displayImage.split(";")[0];
        }

        Glide.with(context)
                .load(displayImage)
                .diskCacheStrategy(DiskCacheStrategy.ALL) // Lưu cache toàn bộ để load cực nhanh lần sau
                .placeholder(R.drawable.drink)
                .into(holder.ivThumb);

        // Kiểm tra trạng thái đã lưu để đổi màu icon tim
        checkSavedStatus(product, holder.ivSave);

        holder.ivSave.setOnClickListener(v -> toggleSaveProduct(product));

        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(context, ProductDetailActivity.class);
            intent.putExtra("product_id", product.firebaseId);
            intent.putExtra("product_name", product.name);
            intent.putExtra("product_category", product.category);
            intent.putExtra("product_price", product.price);
            intent.putExtra("product_description", product.description);
            intent.putExtra("product_image", product.imagePath); // Truyền toàn bộ chuỗi ảnh để trang detail xử lý slide
            context.startActivity(intent);
        });
    }

    private void checkSavedStatus(Product product, ImageView ivSave) {
        if (currentUserEmail == null || product.firebaseId == null) return;
        
        String encodedEmail = currentUserEmail.replace(".", ",");
        mDatabase.child("user_likes_product").child(encodedEmail).child(product.firebaseId)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            ivSave.setImageTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(context, R.color.error_red)));
                        } else {
                            ivSave.setImageTintList(android.content.res.ColorStateList.valueOf(ContextCompat.getColor(context, R.color.secondary_text)));
                        }
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void toggleSaveProduct(Product product) {
        if (currentUserEmail == null || product.firebaseId == null) return;

        String encodedEmail = currentUserEmail.replace(".", ",");
        DatabaseReference userSaveRef = mDatabase.child("user_likes_product").child(encodedEmail).child(product.firebaseId);
        DatabaseReference productSaveRef = mDatabase.child("products").child(product.firebaseId).child("saveCount");

        userSaveRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    userSaveRef.removeValue();
                    product.saveCount = Math.max(0, product.saveCount - 1);
                } else {
                    userSaveRef.setValue(true);
                    product.saveCount++;
                }
                productSaveRef.setValue(product.saveCount);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    @Override
    public int getItemCount() {
        return productList.size();
    }

    static class ProductViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumb, ivSave;
        TextView tvTitle, tvInfo, tvPrice;

        public ProductViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivProductThumb);
            ivSave = itemView.findViewById(R.id.ivSaveProduct);
            tvTitle = itemView.findViewById(R.id.tvProductTitle);
            tvInfo = itemView.findViewById(R.id.tvProductInfo);
            tvPrice = itemView.findViewById(R.id.tvProductPrice);
        }
    }
}

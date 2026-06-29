package com.example.myapplication.controller;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;

public class UserListActivity extends AppCompatActivity {

    private RecyclerView rvUsers;
    private ListAdapter adapter;
    private List<User> userList = new ArrayList<>();
    private DatabaseReference mDatabase;
    private String type; // "followers" or "following"
    private String userEmailEncoded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_list);

        type = getIntent().getStringExtra("type");
        userEmailEncoded = getIntent().getStringExtra("userEmailEncoded");
        String title = getIntent().getStringExtra("title");

        if (type == null || userEmailEncoded == null) {
            finish();
            return;
        }

        TextView tvTitle = findViewById(R.id.tvTitle);
        tvTitle.setText(title != null ? title : "Người dùng");

        findViewById(R.id.ivBack).setOnClickListener(v -> finish());

        rvUsers = findViewById(R.id.rvUsers);
        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ListAdapter(userList);
        rvUsers.setAdapter(adapter);

        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        loadUsers();
    }

    private void loadUsers() {
        mDatabase.child("follows").child(userEmailEncoded).child(type)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        userList.clear();
                        if (!snapshot.exists()) {
                            adapter.notifyDataSetChanged();
                            updateCountInDB(0);
                            return;
                        }
                        
                        long totalItems = snapshot.getChildrenCount();
                        final int[] processedItems = {0};
                        final int[] validItemsCount = {0};

                        for (DataSnapshot ds : snapshot.getChildren()) {
                            String emailEncoded = ds.getKey();
                            
                            mDatabase.child("users").child(emailEncoded).addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot userSnapshot) {
                                    User user = userSnapshot.getValue(User.class);
                                    if (user != null && user.fullName != null && !user.fullName.isEmpty()) {
                                        if (user.email == null) {
                                            user.email = emailEncoded.replace(",", ".");
                                        }
                                        userList.add(user);
                                        adapter.notifyItemInserted(userList.size() - 1);
                                        validItemsCount[0]++;
                                    } else {
                                        // Cleanup dead link
                                        mDatabase.child("follows").child(userEmailEncoded).child(type).child(emailEncoded).removeValue();
                                    }
                                    
                                    processedItems[0]++;
                                    if (processedItems[0] == totalItems) {
                                        updateCountInDB(validItemsCount[0]);
                                    }
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    processedItems[0]++;
                                }
                            });
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
    }

    private void updateCountInDB(int count) {
        String field = type.equals("following") ? "followingCount" : "followersCount";
        mDatabase.child("users").child(userEmailEncoded).child(field).setValue(count);
    }

    private class ListAdapter extends RecyclerView.Adapter<ListAdapter.ViewHolder> {
        private List<User> list;

        public ListAdapter(List<User> list) {
            this.list = list;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user_list, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            User user = list.get(position);
            holder.tvFullName.setText(user.fullName);
            
            String displayUsername = user.username != null ? user.username : user.email;
            if (displayUsername != null && !displayUsername.startsWith("@")) {
                displayUsername = "@" + displayUsername;
            }
            holder.tvUsername.setText(displayUsername);
            
            Glide.with(UserListActivity.this)
                    .load(user.avatarPath)
                    .placeholder(R.drawable.ic_profile)
                    .circleCrop()
                    .into(holder.ivAvatar);

            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(UserListActivity.this, AuthorProfileActivity.class);
                intent.putExtra("author", user);
                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() {
            return list.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivAvatar;
            TextView tvFullName, tvUsername;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                ivAvatar = itemView.findViewById(R.id.ivAvatar);
                tvFullName = itemView.findViewById(R.id.tvFullName);
                tvUsername = itemView.findViewById(R.id.tvUsername);
            }
        }
    }
}

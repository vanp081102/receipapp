package com.example.myapplication.adapter;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.controller.AuthorProfileActivity;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.Notification;
import com.example.myapplication.model.TimeUtils;
import com.example.myapplication.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import java.util.List;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder> {

    private List<Notification> notifications;
    private DatabaseReference mDatabase;
    private String currentUserEmailEncoded;
    private User currentUser;

    public NotificationAdapter(List<Notification> notifications) {
        this.notifications = notifications;
        this.mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        String currentEmail = FirebaseAuth.getInstance().getCurrentUser().getEmail();
        if (currentEmail != null) {
            this.currentUserEmailEncoded = currentEmail.replace(".", ",");
            loadCurrentUserData();
        }
    }

    private void loadCurrentUserData() {
        mDatabase.child("users").child(currentUserEmailEncoded).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                currentUser = snapshot.getValue(User.class);
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
        return new NotificationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NotificationViewHolder holder, int position) {
        Notification notification = notifications.get(position);
        Context context = holder.itemView.getContext();
        
        String timeAgo = TimeUtils.getTimeAgo(notification.timestamp);
        SpannableStringBuilder builder = new SpannableStringBuilder();
        
        // Tên người gửi (Có thể nhấn được)
        int startName = builder.length();
        builder.append(notification.senderName);
        int endName = builder.length();
        
        ClickableSpan nameClickableSpan = new ClickableSpan() {
            @Override
            public void onClick(@NonNull View widget) {
                navigateToAuthorProfile(context, notification.senderEmail);
            }
            @Override
            public void updateDrawState(@NonNull TextPaint ds) {
                super.updateDrawState(ds);
                ds.setUnderlineText(false);
                ds.setColor(context.getColor(R.color.primary_text));
                ds.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            }
        };
        builder.setSpan(nameClickableSpan, startName, endName, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        
        if ("like".equals(notification.type)) {
            builder.append(" đã thích bài viết của bạn: ");
            int startTitle = builder.length();
            builder.append("\"").append(notification.recipeTitle).append("\"");
            builder.setSpan(new StyleSpan(Typeface.BOLD), startTitle, builder.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else if ("follow".equals(notification.type)) {
            builder.append(" đã bắt đầu theo dõi bạn.");
        }
        
        builder.append(" • ").append(timeAgo);
        
        holder.tvDescription.setText(builder);
        holder.tvDescription.setMovementMethod(LinkMovementMethod.getInstance());
        holder.tvDescription.setHighlightColor(Color.TRANSPARENT);

        if (notification.senderAvatar != null && !notification.senderAvatar.isEmpty()) {
            Glide.with(context)
                    .load(notification.senderAvatar)
                    .circleCrop()
                    .placeholder(R.drawable.ic_profile)
                    .into(holder.ivAvatar);
        } else {
            holder.ivAvatar.setImageResource(R.drawable.ic_profile);
        }

        holder.ivAvatar.setOnClickListener(v -> navigateToAuthorProfile(context, notification.senderEmail));
        holder.ivMore.setOnClickListener(v -> showPopupMenu(v, notification, holder.getAdapterPosition()));
    }

    private void navigateToAuthorProfile(Context context, String authorEmail) {
        if (authorEmail == null) return;
        
        new Thread(() -> {
            User author = AppDatabase.getInstance(context).userDao().getUserByEmail(authorEmail);
            if (author != null) {
                Intent intent = new Intent(context, AuthorProfileActivity.class);
                intent.putExtra("author", author);
                context.startActivity(intent);
            } else {
                AuthManager.getInstance(context).syncUserFromFirebase(authorEmail, new AuthManager.AuthCallback() {
                    @Override
                    public void onSuccess(String message) {
                        new Thread(() -> {
                            User syncedAuthor = AppDatabase.getInstance(context).userDao().getUserByEmail(authorEmail);
                            if (syncedAuthor != null) {
                                Intent intent = new Intent(context, AuthorProfileActivity.class);
                                intent.putExtra("author", syncedAuthor);
                                context.startActivity(intent);
                            }
                        }).start();
                    }
                    @Override
                    public void onFailure(String error) {}
                });
            }
        }).start();
    }

    private void showPopupMenu(View view, Notification notification, int position) {
        if (position == RecyclerView.NO_POSITION) return;
        
        Context context = view.getContext();
        PopupMenu popup = new PopupMenu(context, view);
        popup.getMenu().add(0, 1, 0, "Xóa thông báo");
        
        if ("follow".equals(notification.type)) {
            String targetEmailEncoded = notification.senderEmail.replace(".", ",");
            mDatabase.child("follows").child(currentUserEmailEncoded).child("following").child(targetEmailEncoded)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        boolean isFollowing = snapshot.exists();
                        popup.getMenu().add(0, 2, 1, isFollowing ? "Bỏ theo dõi" : "Theo dõi lại");
                        
                        popup.setOnMenuItemClickListener(item -> {
                            if (item.getItemId() == 1) {
                                deleteNotification(context, notification, position);
                                return true;
                            } else if (item.getItemId() == 2) {
                                toggleFollow(context, targetEmailEncoded, isFollowing);
                                return true;
                            }
                            return false;
                        });
                        popup.show();
                    }
                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {}
                });
        } else {
            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    deleteNotification(context, notification, position);
                    return true;
                }
                return false;
            });
            popup.show();
        }
    }

    private void deleteNotification(Context context, Notification notification, int position) {
        if (notification.firebaseId != null && position != RecyclerView.NO_POSITION && position < notifications.size()) {
            mDatabase.child("notifications").child(notification.firebaseId).removeValue()
                .addOnSuccessListener(aVoid -> {
                    if (position < notifications.size()) {
                        notifications.remove(position);
                        notifyItemRemoved(position);
                        notifyItemRangeChanged(position, notifications.size());
                        Toast.makeText(context, "Đã xóa thông báo", Toast.LENGTH_SHORT).show();
                    }
                });
        }
    }

    private void toggleFollow(Context context, String targetEmailEncoded, boolean isCurrentlyFollowing) {
        if (currentUser == null) return;

        DatabaseReference followingRef = mDatabase.child("follows").child(currentUserEmailEncoded).child("following").child(targetEmailEncoded);
        DatabaseReference followerRef = mDatabase.child("follows").child(targetEmailEncoded).child("followers").child(currentUserEmailEncoded);
        DatabaseReference targetCountRef = mDatabase.child("users").child(targetEmailEncoded).child("followersCount");
        DatabaseReference userCountRef = mDatabase.child("users").child(currentUserEmailEncoded).child("followingCount");

        if (!isCurrentlyFollowing) {
            followingRef.setValue(true);
            followerRef.setValue(true);
            targetCountRef.setValue(ServerValue.increment(1));
            userCountRef.setValue(ServerValue.increment(1));
            sendFollowNotification(targetEmailEncoded.replace(",", "."));
            Toast.makeText(context, "Đã theo dõi", Toast.LENGTH_SHORT).show();
        } else {
            followingRef.removeValue();
            followerRef.removeValue();
            targetCountRef.setValue(ServerValue.increment(-1));
            userCountRef.setValue(ServerValue.increment(-1));
            Toast.makeText(context, "Đã bỏ theo dõi", Toast.LENGTH_SHORT).show();
        }
    }

    private void sendFollowNotification(String targetEmail) {
        if (currentUser == null || targetEmail.equals(currentUser.email)) return;
        DatabaseReference notifRef = mDatabase.child("notifications");
        String notifId = notifRef.push().getKey();
        Notification notification = new Notification(targetEmail, currentUser.email, currentUser.fullName, currentUser.avatarPath, null, null, "follow");
        notification.firebaseId = notifId;
        if (notifId != null) notifRef.child(notifId).setValue(notification);
    }

    @Override
    public int getItemCount() {
        return notifications.size();
    }

    public static class NotificationViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar, ivMore;
        TextView tvDescription;
        public NotificationViewHolder(@NonNull View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvDescription = itemView.findViewById(R.id.tvDescription);
            ivMore = itemView.findViewById(R.id.ivMore);
        }
    }
}

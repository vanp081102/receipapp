package com.example.myapplication.adapter;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.text.format.DateUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.myapplication.R;
import com.example.myapplication.controller.AuthorProfileActivity;
import com.example.myapplication.model.AppDatabase;
import com.example.myapplication.model.Comment;
import com.example.myapplication.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;

public class CommentAdapter extends RecyclerView.Adapter<CommentAdapter.CommentViewHolder> {

    private Context context;
    private List<Comment> allComments; // Full list from Firebase
    private List<Comment> mainComments; // Only top-level comments (parentId == null)
    private OnCommentActionListener listener;
    private String currentUserEmail;
    private String currentUserRole = "user"; // Default role
    private String recipeAuthorEmail; // The author of the recipe post

    public interface OnCommentActionListener {
        void onReply(Comment comment);
        void onLike(Comment comment);
        void onEdit(Comment comment);
        void onDelete(Comment comment);
        void onHide(Comment comment);
    }

    public CommentAdapter(Context context, List<Comment> commentList, String recipeAuthorEmail, OnCommentActionListener listener) {
        this.context = context;
        this.allComments = commentList;
        this.recipeAuthorEmail = recipeAuthorEmail;
        this.mainComments = new ArrayList<>();
        filterMainComments();
        this.listener = listener;
        
        FirebaseUser fUser = FirebaseAuth.getInstance().getCurrentUser();
        if (fUser != null) {
            this.currentUserEmail = fUser.getEmail();
            fetchUserRole(currentUserEmail);
        }
    }

    private void fetchUserRole(String email) {
        if (email == null) return;
        String encodedEmail = email.replace(".", ",");
        DatabaseReference userRef = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com")
                .getReference().child("users").child(encodedEmail).child("role");
        
        userRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    currentUserRole = snapshot.getValue(String.class);
                    notifyDataSetChanged(); // Refresh to show/hide buttons
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void filterMainComments() {
        mainComments.clear();
        for (Comment c : allComments) {
            if (c.parentId == null) {
                mainComments.add(c);
            }
        }
    }

    @NonNull
    @Override
    public CommentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_comment, parent, false);
        return new CommentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CommentViewHolder holder, int position) {
        Comment comment = mainComments.get(position);
        
        // Handle Hidden Comment UI
        if (comment.isHidden) {
            holder.tvContent.setText("[Bình luận này đã bị ẩn bởi chủ bài viết]");
            holder.tvContent.setTextColor(context.getResources().getColor(R.color.secondary_text));
            holder.tvContent.setTypeface(null, Typeface.ITALIC);
        } else {
            holder.tvContent.setText(comment.content);
            holder.tvContent.setTextColor(context.getResources().getColor(R.color.primary_text));
            holder.tvContent.setTypeface(null, Typeface.NORMAL);
        }
        
        holder.tvName.setText(comment.userName);
        holder.tvLikes.setText(String.valueOf(comment.likesCount));
        
        CharSequence timeAgo = DateUtils.getRelativeTimeSpanString(comment.timestamp, System.currentTimeMillis(), DateUtils.SECOND_IN_MILLIS);
        holder.tvTime.setText(timeAgo);

        if (comment.userAvatar != null && !comment.userAvatar.isEmpty()) {
            Glide.with(context).load(comment.userAvatar).circleCrop().into(holder.ivAvatar);
        } else {
            holder.ivAvatar.setImageResource(R.drawable.ic_profile);
        }

        // Like status
        boolean isLiked = currentUserEmail != null && comment.likedBy != null && comment.likedBy.containsKey(currentUserEmail.replace(".", ","));
        holder.ivLike.setColorFilter(context.getResources().getColor(isLiked ? R.color.accent_orange : R.color.secondary_text));

        // Permissions
        boolean isAdmin = "admin".equals(currentUserRole);
        boolean isOwner = currentUserEmail != null && currentUserEmail.equals(comment.userEmail);
        boolean isRecipeAuthor = currentUserEmail != null && currentUserEmail.equals(recipeAuthorEmail);

        // Buttons Visibility Logic
        if (isOwner) {
            holder.tvEdit.setVisibility(View.VISIBLE);
            holder.tvDelete.setVisibility(View.VISIBLE);
            holder.tvHide.setVisibility(View.GONE);
        } else if (isAdmin || isRecipeAuthor) {
            holder.tvEdit.setVisibility(View.GONE);
            holder.tvDelete.setVisibility(View.VISIBLE);
            holder.tvHide.setVisibility(View.VISIBLE);
            holder.tvHide.setText(comment.isHidden ? "Hiện" : "Ẩn");
        } else {
            holder.tvEdit.setVisibility(View.GONE);
            holder.tvDelete.setVisibility(View.GONE);
            holder.tvHide.setVisibility(View.GONE);
        }

        // Action Listeners
        holder.tvReply.setOnClickListener(v -> listener.onReply(comment));
        holder.llLike.setOnClickListener(v -> listener.onLike(comment));
        holder.tvEdit.setOnClickListener(v -> listener.onEdit(comment));
        holder.tvDelete.setOnClickListener(v -> listener.onDelete(comment));
        holder.tvHide.setOnClickListener(v -> listener.onHide(comment));

        // Click to Profile
        View.OnClickListener userClickListener = v -> {
            if (comment.userEmail != null) {
                Intent intent = new Intent(context, AuthorProfileActivity.class);
                intent.putExtra("authorEmail", comment.userEmail);
                context.startActivity(intent);
            }
        };
        holder.ivAvatar.setOnClickListener(userClickListener);
        holder.tvName.setOnClickListener(userClickListener);

        // Handle Replies
        List<Comment> replies = findReplies(comment.id);
        if (!replies.isEmpty()) {
            holder.llRepliesContainer.setVisibility(View.VISIBLE);
            holder.llRepliesContainer.removeAllViews();
            for (Comment reply : replies) {
                View replyView = LayoutInflater.from(context).inflate(R.layout.item_comment, holder.llRepliesContainer, false);
                setupReplyView(replyView, reply);
                holder.llRepliesContainer.addView(replyView);
            }
        } else {
            holder.llRepliesContainer.setVisibility(View.GONE);
        }
    }

    private List<Comment> findReplies(String parentId) {
        List<Comment> replies = new ArrayList<>();
        for (Comment c : allComments) {
            if (parentId.equals(c.parentId)) {
                replies.add(c);
            }
        }
        return replies;
    }

    private void setupReplyView(View view, Comment reply) {
        TextView tvName = view.findViewById(R.id.tvCommentName);
        TextView tvContent = view.findViewById(R.id.tvCommentContent);
        TextView tvTime = view.findViewById(R.id.tvCommentTime);
        TextView tvLikes = view.findViewById(R.id.tvCommentLikes);
        ImageView ivAvatar = view.findViewById(R.id.ivCommentAvatar);
        ImageView ivLike = view.findViewById(R.id.ivLikeComment);
        View llLike = view.findViewById(R.id.llLikeComment);
        TextView tvReply = view.findViewById(R.id.tvReply);
        TextView tvEdit = view.findViewById(R.id.tvEdit);
        TextView tvDelete = view.findViewById(R.id.tvDelete);
        TextView tvHide = view.findViewById(R.id.tvHide);

        if (reply.isHidden) {
            tvContent.setText("[Bình luận này đã bị ẩn bởi chủ bài viết]");
            tvContent.setTextColor(context.getResources().getColor(R.color.secondary_text));
            tvContent.setTypeface(null, Typeface.ITALIC);
        } else {
            tvContent.setText(reply.content);
            tvContent.setTextColor(context.getResources().getColor(R.color.primary_text));
            tvContent.setTypeface(null, Typeface.NORMAL);
        }

        tvName.setText(reply.userName);
        tvLikes.setText(String.valueOf(reply.likesCount));
        tvTime.setText(DateUtils.getRelativeTimeSpanString(reply.timestamp, System.currentTimeMillis(), DateUtils.SECOND_IN_MILLIS));
        
        if (reply.userAvatar != null && !reply.userAvatar.isEmpty()) {
            Glide.with(context).load(reply.userAvatar).circleCrop().into(ivAvatar);
        } else {
            ivAvatar.setImageResource(R.drawable.ic_profile);
        }

        boolean isLiked = currentUserEmail != null && reply.likedBy != null && reply.likedBy.containsKey(currentUserEmail.replace(".", ","));
        ivLike.setColorFilter(context.getResources().getColor(isLiked ? R.color.accent_orange : R.color.secondary_text));

        boolean isAdmin = "admin".equals(currentUserRole);
        boolean isOwner = currentUserEmail != null && currentUserEmail.equals(reply.userEmail);
        boolean isRecipeAuthor = currentUserEmail != null && currentUserEmail.equals(recipeAuthorEmail);

        if (isOwner) {
            tvEdit.setVisibility(View.VISIBLE);
            tvDelete.setVisibility(View.VISIBLE);
            tvHide.setVisibility(View.GONE);
        } else if (isAdmin || isRecipeAuthor) {
            tvEdit.setVisibility(View.GONE);
            tvDelete.setVisibility(View.VISIBLE);
            tvHide.setVisibility(View.VISIBLE);
            tvHide.setText(reply.isHidden ? "Hiện" : "Ẩn");
        } else {
            tvEdit.setVisibility(View.GONE);
            tvDelete.setVisibility(View.GONE);
            tvHide.setVisibility(View.GONE);
        }

        tvReply.setVisibility(View.GONE);
        llLike.setOnClickListener(v -> listener.onLike(reply));
        tvEdit.setOnClickListener(v -> listener.onEdit(reply));
        tvDelete.setOnClickListener(v -> listener.onDelete(reply));
        tvHide.setOnClickListener(v -> listener.onHide(reply));

        // Click to Profile
        View.OnClickListener userClickListener = v -> {
            if (reply.userEmail != null) {
                Intent intent = new Intent(context, AuthorProfileActivity.class);
                intent.putExtra("authorEmail", reply.userEmail);
                context.startActivity(intent);
            }
        };
        ivAvatar.setOnClickListener(userClickListener);
        tvName.setOnClickListener(userClickListener);
        
        view.findViewById(R.id.llRepliesContainer).setVisibility(View.GONE);
    }

    @Override
    public int getItemCount() {
        return mainComments.size();
    }
    
    public void setComments(List<Comment> newComments) {
        this.allComments = newComments;
        filterMainComments();
        notifyDataSetChanged();
    }

    public static class CommentViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar, ivLike;
        TextView tvName, tvContent, tvTime, tvLikes, tvReply, tvEdit, tvDelete, tvHide;
        LinearLayout llLike, llRepliesContainer;

        public CommentViewHolder(@NonNull View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivCommentAvatar);
            ivLike = itemView.findViewById(R.id.ivLikeComment);
            tvName = itemView.findViewById(R.id.tvCommentName);
            tvContent = itemView.findViewById(R.id.tvCommentContent);
            tvTime = itemView.findViewById(R.id.tvCommentTime);
            tvLikes = itemView.findViewById(R.id.tvCommentLikes);
            tvReply = itemView.findViewById(R.id.tvReply);
            tvEdit = itemView.findViewById(R.id.tvEdit);
            tvDelete = itemView.findViewById(R.id.tvDelete);
            tvHide = itemView.findViewById(R.id.tvHide);
            llLike = itemView.findViewById(R.id.llLikeComment);
            llRepliesContainer = itemView.findViewById(R.id.llRepliesContainer);
        }
    }
}

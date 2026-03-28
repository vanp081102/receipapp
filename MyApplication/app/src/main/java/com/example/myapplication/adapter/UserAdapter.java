package com.example.myapplication.adapter;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myapplication.R;
import com.example.myapplication.model.User;
import java.util.List;

public class UserAdapter extends RecyclerView.Adapter<UserAdapter.UserViewHolder> {

    private List<User> userList;
    private OnUserClickListener listener;

    public interface OnUserClickListener {
        void onEditClick(User user);
        void onDeleteClick(User user);
        void onLockClick(User user);
    }

    public UserAdapter(List<User> userList, OnUserClickListener listener) {
        this.userList = userList;
        this.listener = listener;
    }

    public void setUserList(List<User> userList) {
        this.userList = userList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user, parent, false);
        return new UserViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        User user = userList.get(position);
        holder.tvEmail.setText(user.email);
        holder.tvRole.setText("Role: " + user.role);
        
        if (user.isLocked) {
            holder.tvStatus.setText("Status: Locked");
            holder.tvStatus.setTextColor(Color.RED);
            holder.ivLock.setImageResource(android.R.drawable.ic_partial_secure);
            holder.ivLock.setColorFilter(Color.RED);
        } else {
            holder.tvStatus.setText("Status: Active");
            holder.tvStatus.setTextColor(holder.itemView.getContext().getColor(R.color.accent_green));
            holder.ivLock.setImageResource(android.R.drawable.ic_secure);
            holder.ivLock.setColorFilter(null);
        }

        if (user.email != null && !user.email.isEmpty()) {
            holder.tvInitial.setText(user.email.substring(0, 1).toUpperCase());
        }

        holder.ivEdit.setOnClickListener(v -> listener.onEditClick(user));
        holder.ivDelete.setOnClickListener(v -> listener.onDeleteClick(user));
        holder.ivLock.setOnClickListener(v -> listener.onLockClick(user));
    }

    @Override
    public int getItemCount() {
        return userList != null ? userList.size() : 0;
    }

    static class UserViewHolder extends RecyclerView.ViewHolder {
        TextView tvEmail, tvRole, tvStatus, tvInitial;
        ImageView ivEdit, ivDelete, ivLock;

        public UserViewHolder(@NonNull View itemView) {
            super(itemView);
            tvEmail = itemView.findViewById(R.id.tvEmail);
            tvRole = itemView.findViewById(R.id.tvRole);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvInitial = itemView.findViewById(R.id.tvInitial);
            ivEdit = itemView.findViewById(R.id.ivEdit);
            ivDelete = itemView.findViewById(R.id.ivDelete);
            ivLock = itemView.findViewById(R.id.ivLock);
        }
    }
}

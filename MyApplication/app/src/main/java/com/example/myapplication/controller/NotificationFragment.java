package com.example.myapplication.controller;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.myapplication.R;
import com.example.myapplication.adapter.NotificationAdapter;
import com.example.myapplication.model.AuthManager;
import com.example.myapplication.model.Notification;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;

public class NotificationFragment extends Fragment {

    private RecyclerView rvNotifications;
    private SwipeRefreshLayout swipeRefreshNotification;
    private NotificationAdapter adapter;
    private final List<Notification> notificationList = new ArrayList<>();
    private DatabaseReference mDatabase;
    private String currentUserEmail;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_notification, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mDatabase = FirebaseDatabase.getInstance("https://sop-ddc42-default-rtdb.firebaseio.com").getReference();
        
        // Sử dụng AuthManager để lấy email một cách an toàn (hỗ trợ cả Firebase và Local Login)
        currentUserEmail = AuthManager.getInstance(requireContext()).getCurrentUserEmail(requireContext());

        rvNotifications = view.findViewById(R.id.rvNotifications);
        swipeRefreshNotification = view.findViewById(R.id.swipeRefreshNotification);
        
        ImageView ivBack = view.findViewById(R.id.ivBack);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> {
                if (getActivity() != null) {
                    getActivity().onBackPressed();
                }
            });
        }

        if (rvNotifications != null) {
            rvNotifications.setLayoutManager(new LinearLayoutManager(getContext()));
            adapter = new NotificationAdapter(notificationList);
            rvNotifications.setAdapter(adapter);
        }

        if (swipeRefreshNotification != null) {
            swipeRefreshNotification.setColorSchemeColors(ContextCompat.getColor(requireContext(), R.color.primary_blue));
            swipeRefreshNotification.setOnRefreshListener(this::loadNotifications);
        }

        loadNotifications();
    }

    private void loadNotifications() {
        if (currentUserEmail == null) {
            if (swipeRefreshNotification != null) swipeRefreshNotification.setRefreshing(false);
            return;
        }

        if (swipeRefreshNotification != null && !swipeRefreshNotification.isRefreshing()) {
            swipeRefreshNotification.setRefreshing(true);
        }
        
        mDatabase.child("notifications").orderByChild("receiverEmail").equalTo(currentUserEmail)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        notificationList.clear();
                        for (DataSnapshot postSnapshot : snapshot.getChildren()) {
                            Notification notification = postSnapshot.getValue(Notification.class);
                            if (notification != null) {
                                notificationList.add(0, notification);
                            }
                        }
                        if (adapter != null) {
                            adapter.notifyDataSetChanged();
                        }
                        if (swipeRefreshNotification != null) {
                            swipeRefreshNotification.setRefreshing(false);
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        if (swipeRefreshNotification != null) {
                            swipeRefreshNotification.setRefreshing(false);
                        }
                    }
                });
    }
}

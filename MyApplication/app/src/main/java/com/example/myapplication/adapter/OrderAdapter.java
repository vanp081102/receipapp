package com.example.myapplication.adapter;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.R;
import com.example.myapplication.model.Order;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.OrderViewHolder> {

    private Context context;
    private List<Order> orderList;

    public OrderAdapter(Context context, List<Order> orderList) {
        this.context = context;
        this.orderList = orderList;
    }

    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_order, parent, false);
        return new OrderViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
        Order order = orderList.get(position);

        holder.tvOrderId.setText("Mã đơn: #" + (order.orderId != null ? order.orderId.substring(Math.max(0, order.orderId.length() - 8)) : "N/A"));
        holder.tvOrderStatus.setText(translateStatus(order.status));
        
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
        holder.tvOrderDate.setText("Ngày đặt: " + sdf.format(new Date(order.timestamp)));
        
        holder.tvOrderAddress.setText("Địa chỉ: " + order.shippingAddress);
        holder.tvItemCount.setText(order.items != null ? order.items.size() + " sản phẩm" : "0 sản phẩm");

        NumberFormat formatter = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
        holder.tvOrderTotal.setText(formatter.format(order.totalPrice));

        // Set status background color based on status
        updateStatusStyle(holder.tvOrderStatus, order.status);
    }

    private String translateStatus(String status) {
        if (status == null) return "Chờ xử lý";
        switch (status) {
            case "Pending": return "Chờ xử lý";
            case "Shipping": return "Đang giao";
            case "Completed": return "Hoàn thành";
            case "Cancelled": return "Đã hủy";
            default: return status;
        }
    }

    private void updateStatusStyle(TextView tvStatus, String status) {
        // Here you would normally set different backgrounds
        // For now we assume the drawable bg_status_pending exists or use generic
    }

    @Override
    public int getItemCount() {
        return orderList.size();
    }

    public static class OrderViewHolder extends RecyclerView.ViewHolder {
        TextView tvOrderId, tvOrderStatus, tvOrderDate, tvOrderAddress, tvItemCount, tvOrderTotal;

        public OrderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvOrderId = itemView.findViewById(R.id.tvOrderId);
            tvOrderStatus = itemView.findViewById(R.id.tvOrderStatus);
            tvOrderDate = itemView.findViewById(R.id.tvOrderDate);
            tvOrderAddress = itemView.findViewById(R.id.tvOrderAddress);
            tvItemCount = itemView.findViewById(R.id.tvItemCount);
            tvOrderTotal = itemView.findViewById(R.id.tvOrderTotal);
        }
    }
}

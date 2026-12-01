package com.arslan.dinesmart.view;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class StaffOrderAdapter extends RecyclerView.Adapter<StaffOrderAdapter.StaffViewHolder> {

    public interface OnTrackClickListener {
        void onTrackClick(Order order);
    }

    public interface OnStatusUpdateListener {
        void onStatusUpdate(Order order, String nextStatus);
    }

    private List<Order> orderList = new ArrayList<>();
    private final OnTrackClickListener trackClickListener;
    private final OnStatusUpdateListener statusUpdateListener;

    public StaffOrderAdapter(OnTrackClickListener trackClickListener, OnStatusUpdateListener statusUpdateListener) {
        this.trackClickListener = trackClickListener;
        this.statusUpdateListener = statusUpdateListener;
    }

    public void setOrders(List<Order> orders) {
        this.orderList = orders != null ? orders : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StaffViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_staff_order, parent, false);
        return new StaffViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StaffViewHolder holder, int position) {
        Order order = orderList.get(position);
        holder.bind(order, trackClickListener, statusUpdateListener);
    }

    @Override
    public int getItemCount() {
        return orderList.size();
    }

    static class StaffViewHolder extends RecyclerView.ViewHolder {
        TextView tvStaffOrderTable, tvStaffOrderStatus, tvStaffOrderDate, tvStaffOrderItems, tvStaffOrderTotal;
        MaterialCardView cardStatusBadge;
        MaterialButton btnTrackOrder, btnNextStatus;

        StaffViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStaffOrderTable = itemView.findViewById(R.id.tvStaffOrderTable);
            cardStatusBadge = itemView.findViewById(R.id.cardStatusBadge);
            tvStaffOrderStatus = itemView.findViewById(R.id.tvStaffOrderStatus);
            tvStaffOrderDate = itemView.findViewById(R.id.tvStaffOrderDate);
            tvStaffOrderItems = itemView.findViewById(R.id.tvStaffOrderItems);
            tvStaffOrderTotal = itemView.findViewById(R.id.tvStaffOrderTotal);
            btnTrackOrder = itemView.findViewById(R.id.btnTrackOrder);
            btnNextStatus = itemView.findViewById(R.id.btnNextStatus);
        }

        void bind(Order order, OnTrackClickListener trackListener, OnStatusUpdateListener statusListener) {
            if (order.tableNumber > 0) {
                tvStaffOrderTable.setText("Table #" + order.tableNumber);
            } else {
                tvStaffOrderTable.setText("Menu Order");
            }

            String status = order.status != null ? order.status.trim() : "Received";
            tvStaffOrderStatus.setText(status);

            // Style status badge
            if (status.equalsIgnoreCase("Preparing")) {
                cardStatusBadge.setCardBackgroundColor(Color.parseColor("#E3F2FD"));
                cardStatusBadge.setStrokeColor(Color.parseColor("#90CAF9"));
                tvStaffOrderStatus.setTextColor(Color.parseColor("#1976D2"));
            } else if (status.equalsIgnoreCase("Ready")) {
                cardStatusBadge.setCardBackgroundColor(Color.parseColor("#E8F5E9"));
                cardStatusBadge.setStrokeColor(Color.parseColor("#A5D6A7"));
                tvStaffOrderStatus.setTextColor(Color.parseColor("#388E3C"));
            } else if (status.equalsIgnoreCase("Served")) {
                cardStatusBadge.setCardBackgroundColor(Color.parseColor("#F5F5F5"));
                cardStatusBadge.setStrokeColor(Color.parseColor("#E0E0E0"));
                tvStaffOrderStatus.setTextColor(Color.parseColor("#616161"));
            } else { // Received
                cardStatusBadge.setCardBackgroundColor(Color.parseColor("#FFF4E6"));
                cardStatusBadge.setStrokeColor(Color.parseColor("#FFE8CC"));
                tvStaffOrderStatus.setTextColor(Color.parseColor("#E8590C"));
            }

            if (order.createdAt != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());
                tvStaffOrderDate.setText("Placed: " + sdf.format(order.createdAt.toDate()));
            } else {
                tvStaffOrderDate.setText("Placed recently");
            }

            StringBuilder sb = new StringBuilder();
            if (order.items != null) {
                for (OrderItem item : order.items) {
                    sb.append("• ").append(item.name).append(" x").append(item.qty).append("\n");
                }
            }
            tvStaffOrderItems.setText(sb.toString().trim());
            tvStaffOrderTotal.setText("Total: Rs " + (int) order.total);

            // Live Tracking click listener
            btnTrackOrder.setOnClickListener(v -> {
                if (trackListener != null) {
                    trackListener.onTrackClick(order);
                }
            });

            // Action button for advancing order status
            if (status.equalsIgnoreCase("Received")) {
                btnNextStatus.setVisibility(View.VISIBLE);
                btnNextStatus.setText("Mark Preparing");
                btnNextStatus.setBackgroundColor(Color.parseColor("#1976D2"));
                btnNextStatus.setOnClickListener(v -> statusListener.onStatusUpdate(order, "Preparing"));
            } else if (status.equalsIgnoreCase("Preparing")) {
                btnNextStatus.setVisibility(View.VISIBLE);
                btnNextStatus.setText("Mark Ready");
                btnNextStatus.setBackgroundColor(Color.parseColor("#388E3C"));
                btnNextStatus.setOnClickListener(v -> statusListener.onStatusUpdate(order, "Ready"));
            } else if (status.equalsIgnoreCase("Ready")) {
                btnNextStatus.setVisibility(View.VISIBLE);
                btnNextStatus.setText("Mark Served");
                btnNextStatus.setBackgroundColor(Color.parseColor("#616161"));
                btnNextStatus.setOnClickListener(v -> statusListener.onStatusUpdate(order, "Served"));
            } else {
                btnNextStatus.setVisibility(View.GONE);
            }
        }
    }
}
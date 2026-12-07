package com.arslan.dinesmart.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Order;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class OrderHistoryAdapter extends RecyclerView.Adapter<OrderHistoryAdapter.OrderViewHolder> {

    public interface OnOrderClickListener {
        void onOrderClick(Order order);
        void onRateClick(Order order);
    }

    private List<Order> orders = new ArrayList<>();
    private final OnOrderClickListener listener;

    public OrderHistoryAdapter(OnOrderClickListener listener) {
        this.listener = listener;
    }

    public void setOrders(List<Order> orders) {
        this.orders = orders != null ? orders : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public OrderViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_order_history, parent, false);
        return new OrderViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull OrderViewHolder holder, int position) {
        Order order = orders.get(position);
        holder.bind(order, listener);
    }

    @Override
    public int getItemCount() {
        return orders.size();
    }

    static class OrderViewHolder extends RecyclerView.ViewHolder {
        TextView tvOrderHistoryTable, tvOrderHistoryStatus, tvOrderHistoryDate, tvOrderHistoryItemsCount, tvOrderHistoryTotal;
        View btnRateOrder;

        OrderViewHolder(@NonNull View itemView) {
            super(itemView);
            tvOrderHistoryTable = itemView.findViewById(R.id.tvOrderHistoryTable);
            tvOrderHistoryStatus = itemView.findViewById(R.id.tvOrderHistoryStatus);
            tvOrderHistoryDate = itemView.findViewById(R.id.tvOrderHistoryDate);
            tvOrderHistoryItemsCount = itemView.findViewById(R.id.tvOrderHistoryItemsCount);
            tvOrderHistoryTotal = itemView.findViewById(R.id.tvOrderHistoryTotal);
            btnRateOrder = itemView.findViewById(R.id.btnRateOrder);
        }

        void bind(Order order, OnOrderClickListener listener) {
            if (order.tableNumber > 0) {
                tvOrderHistoryTable.setText("Table #" + order.tableNumber);
            } else {
                tvOrderHistoryTable.setText("Menu Order");
            }

            String status = order.status != null ? order.status.trim() : "Received";
            tvOrderHistoryStatus.setText(status);

            if (order.createdAt != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault());
                tvOrderHistoryDate.setText(sdf.format(order.createdAt.toDate()));
            } else {
                tvOrderHistoryDate.setText("");
            }

            int itemCount = order.items != null ? order.items.size() : 0;
            tvOrderHistoryItemsCount.setText(itemCount + (itemCount == 1 ? " item" : " items"));
            tvOrderHistoryTotal.setText("Total: Rs " + (int) order.total);

            if (btnRateOrder != null) {
                if ("Served".equalsIgnoreCase(status)) {
                    btnRateOrder.setVisibility(View.VISIBLE);
                    btnRateOrder.setOnClickListener(v -> {
                        if (listener != null) {
                            listener.onRateClick(order);
                        }
                    });
                } else {
                    btnRateOrder.setVisibility(View.GONE);
                }
            }

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onOrderClick(order);
                }
            });
        }
    }
}
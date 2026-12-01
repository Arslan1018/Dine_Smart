package com.arslan.dinesmart.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.util.Cart;

import java.util.ArrayList;
import java.util.List;

public class CartAdapter extends RecyclerView.Adapter<CartAdapter.CartViewHolder> {

    public interface OnCartChangeListener {
        void onChange();
    }

    private List<OrderItem> items = new ArrayList<>();
    private final OnCartChangeListener changeListener;

    public CartAdapter(OnCartChangeListener changeListener) {
        this.changeListener = changeListener;
    }

    public void setItems(List<OrderItem> items) {
        this.items = items != null ? items : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CartViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_cart, parent, false);
        return new CartViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CartViewHolder holder, int position) {
        OrderItem item = items.get(position);
        holder.bind(item, changeListener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class CartViewHolder extends RecyclerView.ViewHolder {
        TextView tvCartItemName, tvCartItemPrice, tvQuantity, tvLineTotal;
        Button btnDecrease, btnIncrease;

        CartViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCartItemName = itemView.findViewById(R.id.tvCartItemName);
            tvCartItemPrice = itemView.findViewById(R.id.tvCartItemPrice);
            tvQuantity = itemView.findViewById(R.id.tvQuantity);
            tvLineTotal = itemView.findViewById(R.id.tvLineTotal);
            btnDecrease = itemView.findViewById(R.id.btnDecrease);
            btnIncrease = itemView.findViewById(R.id.btnIncrease);
        }

        void bind(OrderItem item, OnCartChangeListener listener) {
            tvCartItemName.setText(item.name != null ? item.name : "");
            tvCartItemPrice.setText("Rs " + (int) item.price + " each");
            tvQuantity.setText(String.valueOf(item.qty));

            double lineTotal = item.price * item.qty;
            tvLineTotal.setText("Rs " + (int) lineTotal);

            btnDecrease.setOnClickListener(v -> {
                Cart.getInstance().decrease(item.dishId);
                if (listener != null) listener.onChange();
            });

            btnIncrease.setOnClickListener(v -> {
                Cart.getInstance().increase(item.dishId);
                if (listener != null) listener.onChange();
            });
        }
    }
}
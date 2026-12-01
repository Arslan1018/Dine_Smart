package com.arslan.dinesmart.view;

import android.graphics.Color;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.util.Cart;
import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;

public class DishAdapter extends RecyclerView.Adapter<DishAdapter.DishViewHolder> {

    public interface OnDishAddListener {
        void onAdd(Dish dish);
    }

    private List<Dish> dishList = new ArrayList<>();
    private final OnDishAddListener addListener;

    public DishAdapter(OnDishAddListener addListener) {
        this.addListener = addListener;
    }

    public void setDishList(List<Dish> dishes) {
        this.dishList = dishes != null ? dishes : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DishViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dish, parent, false);
        return new DishViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DishViewHolder holder, int position) {
        Dish dish = dishList.get(position);
        holder.bind(dish, addListener);
    }

    @Override
    public int getItemCount() {
        return dishList.size();
    }

    static class DishViewHolder extends RecyclerView.ViewHolder {
        ImageView ivDishImage;
        View viewVegDot;
        TextView tvDishName, tvSpiceIndicator, tvDishDescription, tvDishPrice;
        Button btnAddToCart;

        DishViewHolder(@NonNull View itemView) {
            super(itemView);
            ivDishImage = itemView.findViewById(R.id.ivDishImage);
            viewVegDot = itemView.findViewById(R.id.viewVegDot);
            tvDishName = itemView.findViewById(R.id.tvDishName);
            tvSpiceIndicator = itemView.findViewById(R.id.tvSpiceIndicator);
            tvDishDescription = itemView.findViewById(R.id.tvDishDescription);
            tvDishPrice = itemView.findViewById(R.id.tvDishPrice);
            btnAddToCart = itemView.findViewById(R.id.btnAddToCart);
        }

        void bind(Dish dish, OnDishAddListener listener) {
            tvDishName.setText(dish.name != null ? dish.name : "");
            tvDishDescription.setText(dish.description != null ? dish.description : "");
            tvDishPrice.setText("Rs " + (int) dish.price);

            // Veg/Non-Veg dot
            if (dish.isVeg) {
                viewVegDot.setBackgroundColor(Color.parseColor("#388E3C")); // Green
            } else {
                viewVegDot.setBackgroundColor(Color.parseColor("#D32F2F")); // Red
            }

            // Spice indicator (0-3)
            StringBuilder spiceText = new StringBuilder();
            for (int i = 0; i < dish.spiceLevel; i++) {
                spiceText.append("🌶️");
            }
            tvSpiceIndicator.setText(spiceText.toString());

            // Image loading via Glide (handles URLs and Base64 strings)
            if (dish.imageUrl != null && !dish.imageUrl.isEmpty()) {
                if (dish.imageUrl.startsWith("data:image") || isBase64(dish.imageUrl)) {
                    try {
                        String base64Data = dish.imageUrl;
                        if (base64Data.contains(",")) {
                            base64Data = base64Data.split(",")[1];
                        }
                        byte[] imageBytes = Base64.decode(base64Data, Base64.DEFAULT);
                        Glide.with(itemView.getContext())
                                .asBitmap()
                                .load(imageBytes)
                                .placeholder(R.drawable.ic_launcher_background)
                                .error(R.drawable.ic_launcher_background)
                                .into(ivDishImage);
                    } catch (Exception e) {
                        ivDishImage.setImageResource(R.drawable.ic_launcher_background);
                    }
                } else {
                    Glide.with(itemView.getContext())
                            .load(dish.imageUrl)
                            .placeholder(R.drawable.ic_launcher_background)
                            .error(R.drawable.ic_launcher_background)
                            .into(ivDishImage);
                }
            } else {
                ivDishImage.setImageResource(R.drawable.ic_launcher_background);
            }

            // Availability
            if (dish.available) {
                btnAddToCart.setEnabled(true);
                btnAddToCart.setText("Add");
                btnAddToCart.setOnClickListener(v -> {
                    Cart.getInstance().add(dish);
                    if (listener != null) {
                        listener.onAdd(dish);
                    }
                });
            } else {
                btnAddToCart.setEnabled(false);
                btnAddToCart.setText("Out of stock");
                btnAddToCart.setOnClickListener(null);
            }
        }

        private static boolean isBase64(String str) {
            if (str == null) return false;
            return str.startsWith("data:image/") || (str.length() > 200 && !str.startsWith("http://") && !str.startsWith("https://"));
        }
    }
}
package com.arslan.dinesmart.view;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.ChatMessage;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.util.Cart;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<ChatAdapter.ChatViewHolder> {

    private final Context context;
    private final List<ChatMessage> messages = new ArrayList<>();

    public ChatAdapter(Context context) {
        this.context = context;
    }

    public void setMessages(List<ChatMessage> newMessages) {
        this.messages.clear();
        if (newMessages != null) {
            this.messages.addAll(newMessages);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_chat_message, parent, false);
        return new ChatViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatViewHolder holder, int position) {
        ChatMessage message = messages.get(position);

        if (message.getType() == ChatMessage.TYPE_USER) {
            holder.layoutUserBubble.setVisibility(View.VISIBLE);
            holder.layoutBotBubble.setVisibility(View.GONE);
            holder.tvUserMessage.setText(message.getMessage());
        } else {
            holder.layoutBotBubble.setVisibility(View.VISIBLE);
            holder.layoutUserBubble.setVisibility(View.GONE);
            holder.tvBotMessage.setText(message.getMessage());

            List<Dish> recommendedDishes = message.getRecommendedDishes();
            if (recommendedDishes != null && !recommendedDishes.isEmpty()) {
                holder.rvRecommendedDishes.setVisibility(View.VISIBLE);
                holder.rvRecommendedDishes.setLayoutManager(
                        new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
                );
                RecommendedDishAdapter dishAdapter = new RecommendedDishAdapter(context, recommendedDishes);
                holder.rvRecommendedDishes.setAdapter(dishAdapter);
            } else {
                holder.rvRecommendedDishes.setVisibility(View.GONE);
            }
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        LinearLayout layoutUserBubble, layoutBotBubble;
        TextView tvUserMessage, tvBotMessage;
        RecyclerView rvRecommendedDishes;

        ChatViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutUserBubble = itemView.findViewById(R.id.layoutUserBubble);
            layoutBotBubble = itemView.findViewById(R.id.layoutBotBubble);
            tvUserMessage = itemView.findViewById(R.id.tvUserMessage);
            tvBotMessage = itemView.findViewById(R.id.tvBotMessage);
            rvRecommendedDishes = itemView.findViewById(R.id.rvRecommendedDishes);
        }
    }

    // Nested Adapter for recommended dish cards
    static class RecommendedDishAdapter extends RecyclerView.Adapter<RecommendedDishAdapter.DishViewHolder> {

        private final Context context;
        private final List<Dish> dishes;

        RecommendedDishAdapter(Context context, List<Dish> dishes) {
            this.context = context;
            this.dishes = dishes;
        }

        @NonNull
        @Override
        public DishViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(context).inflate(R.layout.item_recommended_dish, parent, false);
            return new DishViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull DishViewHolder holder, int position) {
            Dish dish = dishes.get(position);
            holder.tvDishName.setText(dish.name != null ? dish.name : "Dish");
            holder.tvDishPrice.setText("Rs " + (int) dish.price);

            if (dish.imageUrl != null && !dish.imageUrl.isEmpty()) {
                Glide.with(context)
                        .load(dish.imageUrl)
                        .placeholder(R.drawable.ic_launcher_background)
                        .error(R.drawable.ic_launcher_background)
                        .into(holder.ivDishImage);
            } else {
                holder.ivDishImage.setImageResource(R.drawable.ic_launcher_background);
            }

            holder.btnAddToCart.setOnClickListener(v -> {
                Cart.getInstance().add(dish);
                Toast.makeText(context, "Added " + dish.name + " to cart!", Toast.LENGTH_SHORT).show();
            });
        }

        @Override
        public int getItemCount() {
            return dishes.size();
        }

        static class DishViewHolder extends RecyclerView.ViewHolder {
            ImageView ivDishImage;
            TextView tvDishName, tvDishPrice;
            MaterialButton btnAddToCart;

            DishViewHolder(@NonNull View itemView) {
                super(itemView);
                ivDishImage = itemView.findViewById(R.id.ivDishImage);
                tvDishName = itemView.findViewById(R.id.tvDishName);
                tvDishPrice = itemView.findViewById(R.id.tvDishPrice);
                btnAddToCart = itemView.findViewById(R.id.btnAddToCart);
            }
        }
    }
}
package com.arslan.dinesmart.view;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.OrderItem;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DishReviewAdapter extends RecyclerView.Adapter<DishReviewAdapter.DishReviewViewHolder> {

    private List<OrderItem> items = new ArrayList<>();
    private final Map<String, Float> ratingsMap = new HashMap<>();
    private final Map<String, String> commentsMap = new HashMap<>();

    public void setItems(List<OrderItem> items) {
        this.items = items != null ? items : new ArrayList<>();
        ratingsMap.clear();
        commentsMap.clear();

        // Default all ratings to 5.0
        for (OrderItem item : this.items) {
            ratingsMap.put(item.dishId, 5.0f);
            commentsMap.put(item.dishId, "");
        }
        notifyDataSetChanged();
    }

    public float getRatingForDish(String dishId) {
        Float r = ratingsMap.get(dishId);
        return r != null ? r : 5.0f;
    }

    public String getCommentForDish(String dishId) {
        String c = commentsMap.get(dishId);
        return c != null ? c.trim() : "";
    }

    @NonNull
    @Override
    public DishReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dish_review, parent, false);
        return new DishReviewViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DishReviewViewHolder holder, int position) {
        OrderItem item = items.get(position);
        holder.bind(item, ratingsMap, commentsMap);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class DishReviewViewHolder extends RecyclerView.ViewHolder {
        TextView tvDishName;
        RatingBar ratingBarDish;
        TextInputEditText etDishComment;
        TextWatcher currentTextWatcher;

        DishReviewViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDishName = itemView.findViewById(R.id.tvDishName);
            ratingBarDish = itemView.findViewById(R.id.ratingBarDish);
            etDishComment = itemView.findViewById(R.id.etDishComment);
        }

        void bind(OrderItem item, Map<String, Float> ratingsMap, Map<String, String> commentsMap) {
            tvDishName.setText(item.name != null ? item.name : "Dish");

            Float currentRating = ratingsMap.get(item.dishId);
            ratingBarDish.setRating(currentRating != null ? currentRating : 5.0f);

            ratingBarDish.setOnRatingBarChangeListener((ratingBar, rating, fromUser) -> {
                ratingsMap.put(item.dishId, Math.max(1.0f, rating));
            });

            if (currentTextWatcher != null) {
                etDishComment.removeTextChangedListener(currentTextWatcher);
            }

            String currentComment = commentsMap.get(item.dishId);
            etDishComment.setText(currentComment != null ? currentComment : "");

            currentTextWatcher = new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    commentsMap.put(item.dishId, s != null ? s.toString() : "");
                }

                @Override
                public void afterTextChanged(Editable s) {}
            };

            etDishComment.addTextChangedListener(currentTextWatcher);
        }
    }
}
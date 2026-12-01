package com.arslan.dinesmart.view;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.repository.OrderRepository;
import com.arslan.dinesmart.util.Cart;
import com.arslan.dinesmart.util.Session;

import java.util.List;

public class CartActivity extends AppCompatActivity {

    private TextView tvTableLabel, tvTotalAmount;
    private View layoutEmptyCart, cardFooter;
    private RecyclerView rvCartItems;
    private Button btnPlaceOrder;

    private CartAdapter cartAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cart);

        tvTableLabel = findViewById(R.id.tvTableLabel);
        tvTotalAmount = findViewById(R.id.tvTotalAmount);
        layoutEmptyCart = findViewById(R.id.layoutEmptyCart);
        cardFooter = findViewById(R.id.cardFooter);
        rvCartItems = findViewById(R.id.rvCartItems);
        btnPlaceOrder = findViewById(R.id.btnPlaceOrder);

        // Table label from Session
        int tableNum = Session.getInstance().tableNumber;
        if (tableNum > 0) {
            tvTableLabel.setText("Table #" + tableNum);
        } else {
            tvTableLabel.setText("Direct Order");
        }

        // RecyclerView setup
        rvCartItems.setLayoutManager(new LinearLayoutManager(this));
        cartAdapter = new CartAdapter(this::updateCartUI);
        rvCartItems.setAdapter(cartAdapter);

        // Observe cart changes via LiveData
        Cart.getInstance().getCartCountLiveData().observe(this, count -> updateCartUI());

        btnPlaceOrder.setOnClickListener(v -> performPlaceOrder());

        updateCartUI();
    }

    private void performPlaceOrder() {
        if (Cart.getInstance().getCount() <= 0) {
            Toast.makeText(this, "Your cart is empty", Toast.LENGTH_SHORT).show();
            return;
        }

        btnPlaceOrder.setEnabled(false);
        btnPlaceOrder.setText("Placing order...");

        OrderRepository.placeOrder(new OrderRepository.OrderCallback() {
            @Override
            public void onSuccess(String orderId) {
                Toast.makeText(CartActivity.this, "Order placed successfully!", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(CartActivity.this, OrderStatusActivity.class);
                intent.putExtra("orderId", orderId);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFailure(String errorMessage) {
                btnPlaceOrder.setEnabled(true);
                btnPlaceOrder.setText("Place order");
                Toast.makeText(CartActivity.this, "Failed to place order: " + errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateCartUI() {
        Cart cart = Cart.getInstance();
        List<OrderItem> itemList = cart.getItems();

        if (itemList.isEmpty()) {
            rvCartItems.setVisibility(View.GONE);
            cardFooter.setVisibility(View.GONE);
            layoutEmptyCart.setVisibility(View.VISIBLE);
        } else {
            layoutEmptyCart.setVisibility(View.GONE);
            rvCartItems.setVisibility(View.VISIBLE);
            cardFooter.setVisibility(View.VISIBLE);

            cartAdapter.setItems(itemList);
            tvTotalAmount.setText("Rs " + (int) cart.getTotal());
        }
    }
}
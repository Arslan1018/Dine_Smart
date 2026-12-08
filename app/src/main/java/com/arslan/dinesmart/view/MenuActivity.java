package com.arslan.dinesmart.view;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.util.Cart;
import com.arslan.dinesmart.util.Session;
import com.arslan.dinesmart.viewmodel.MenuViewModel;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.tabs.TabLayout;

public class MenuActivity extends AppCompatActivity {

    private TextView tvHeaderTable;
    private EditText etSearch;
    private TabLayout tabLayoutCategories;
    private Chip chipVegOnly, chipSpicy, chipUnder500;
    private RecyclerView rvMenu;
    private ExtendedFloatingActionButton fabViewCart;

    private MenuViewModel menuViewModel;
    private DishAdapter dishAdapter;

    private final String[] categories = {"All", "Burgers", "Pizza", "Desi", "Sides", "Drinks", "Desserts"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_menu);

        tvHeaderTable = findViewById(R.id.tvHeaderTable);
        etSearch = findViewById(R.id.etSearch);
        tabLayoutCategories = findViewById(R.id.tabLayoutCategories);
        chipVegOnly = findViewById(R.id.chipVegOnly);
        chipSpicy = findViewById(R.id.chipSpicy);
        chipUnder500 = findViewById(R.id.chipUnder500);
        rvMenu = findViewById(R.id.rvMenu);
        fabViewCart = findViewById(R.id.fabViewCart);

        // Header info
        int tableNum = Session.getInstance().tableNumber;
        if (tableNum > 0) {
            tvHeaderTable.setText("Table #" + tableNum);
        } else {
            tvHeaderTable.setText("Full Menu");
        }

        // RecyclerView setup
        rvMenu.setLayoutManager(new LinearLayoutManager(this));
        dishAdapter = new DishAdapter(this::onDishAdded);
        rvMenu.setAdapter(dishAdapter);

        // ViewModel setup
        menuViewModel = new ViewModelProvider(this).get(MenuViewModel.class);
        menuViewModel.getFilteredDishes().observe(this, dishes -> {
            dishAdapter.setDishList(dishes);
        });

        // Setup Category Tabs
        setupCategoryTabs();

        // Setup Search Listener
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                menuViewModel.setSearchQuery(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Setup Chips Listener
        chipVegOnly.setOnCheckedChangeListener((buttonView, isChecked) -> menuViewModel.setVegOnly(isChecked));
        chipSpicy.setOnCheckedChangeListener((buttonView, isChecked) -> menuViewModel.setSpicyOnly(isChecked));
        chipUnder500.setOnCheckedChangeListener((buttonView, isChecked) -> menuViewModel.setUnder500(isChecked));

        // Observe Cart LiveData
        Cart.getInstance().getCartCountLiveData().observe(this, count -> updateCartButton());

        // AI Waiter Banner and FAB listeners
        View cardAiWaiterBanner = findViewById(R.id.cardAiWaiterBanner);
        View btnAskSamiBanner = findViewById(R.id.btnAskSamiBanner);
        ExtendedFloatingActionButton fabAskAiWaiter = findViewById(R.id.fabAskAiWaiter);

        View.OnClickListener openChatbotListener = v -> startActivity(new Intent(MenuActivity.this, ChatbotActivity.class));

        if (cardAiWaiterBanner != null) cardAiWaiterBanner.setOnClickListener(openChatbotListener);
        if (btnAskSamiBanner != null) btnAskSamiBanner.setOnClickListener(openChatbotListener);
        if (fabAskAiWaiter != null) fabAskAiWaiter.setOnClickListener(openChatbotListener);

        // Floating Cart button listener
        fabViewCart.setOnClickListener(v -> {
            startActivity(new Intent(MenuActivity.this, CartActivity.class));
        });

        updateCartButton();
    }

    private void setupCategoryTabs() {
        tabLayoutCategories.removeAllTabs();
        for (String cat : categories) {
            tabLayoutCategories.addTab(tabLayoutCategories.newTab().setText(cat));
        }

        tabLayoutCategories.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab != null && tab.getText() != null) {
                    menuViewModel.setCategory(tab.getText().toString());
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void onDishAdded(Dish dish) {
        Toast.makeText(this, dish.name + " added to cart", Toast.LENGTH_SHORT).show();
    }

    private void updateCartButton() {
        Cart cart = Cart.getInstance();
        int count = cart.getCount();
        double total = cart.getTotal();

        if (count > 0) {
            fabViewCart.setVisibility(View.VISIBLE);
            fabViewCart.setText("View cart (" + count + " items - Rs " + (int) total + ")");
        } else {
            fabViewCart.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateCartButton();
    }
}
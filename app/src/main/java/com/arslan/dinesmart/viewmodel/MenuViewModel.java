package com.arslan.dinesmart.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.repository.MenuRepository;

import java.util.ArrayList;
import java.util.List;

public class MenuViewModel extends ViewModel {

    private final MenuRepository repository;
    private final LiveData<List<Dish>> rawMenuLiveData;

    private List<Dish> fullDishList = new ArrayList<>();
    private final MutableLiveData<List<Dish>> filteredDishes = new MutableLiveData<>();

    private String searchQuery = "";
    private String selectedCategory = "All";
    private boolean isVegOnly = false;
    private boolean isSpicyOnly = false;
    private boolean isUnder500 = false;

    public MenuViewModel() {
        repository = new MenuRepository();
        rawMenuLiveData = repository.getMenuLiveData();
        rawMenuLiveData.observeForever(dishes -> {
            if (dishes != null) {
                fullDishList = dishes;
                applyFilters();
            }
        });
    }

    public LiveData<List<Dish>> getFilteredDishes() {
        return filteredDishes;
    }

    public void setSearchQuery(String query) {
        this.searchQuery = query != null ? query.trim().toLowerCase() : "";
        applyFilters();
    }

    public void setCategory(String category) {
        this.selectedCategory = category != null ? category : "All";
        applyFilters();
    }

    public void setVegOnly(boolean vegOnly) {
        this.isVegOnly = vegOnly;
        applyFilters();
    }

    public void setSpicyOnly(boolean spicyOnly) {
        this.isSpicyOnly = spicyOnly;
        applyFilters();
    }

    public void setUnder500(boolean under500) {
        this.isUnder500 = under500;
        applyFilters();
    }

    private void applyFilters() {
        List<Dish> result = new ArrayList<>();
        for (Dish dish : fullDishList) {
            // Category filter
            if (!"All".equalsIgnoreCase(selectedCategory) && !selectedCategory.equalsIgnoreCase(dish.category)) {
                continue;
            }

            // Veg filter
            if (isVegOnly && !dish.isVeg) {
                continue;
            }

            // Spicy filter (spice level > 0)
            if (isSpicyOnly && dish.spiceLevel <= 0) {
                continue;
            }

            // Under Rs 500 filter
            if (isUnder500 && dish.price > 500.0) {
                continue;
            }

            // Search query filter
            if (!searchQuery.isEmpty()) {
                boolean matchesName = dish.name != null && dish.name.toLowerCase().contains(searchQuery);
                boolean matchesDesc = dish.description != null && dish.description.toLowerCase().contains(searchQuery);
                boolean matchesCategory = dish.category != null && dish.category.toLowerCase().contains(searchQuery);
                boolean matchesTags = false;
                if (dish.tags != null) {
                    for (String tag : dish.tags) {
                        if (tag.toLowerCase().contains(searchQuery)) {
                            matchesTags = true;
                            break;
                        }
                    }
                }
                if (!matchesName && !matchesDesc && !matchesCategory && !matchesTags) {
                    continue;
                }
            }

            result.add(dish);
        }
        filteredDishes.setValue(result);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        if (repository != null) {
            repository.removeListener();
        }
    }
}
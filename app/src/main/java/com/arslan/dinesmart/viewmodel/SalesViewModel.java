package com.arslan.dinesmart.viewmodel;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.repository.SalesRepository;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class SalesViewModel extends ViewModel {

    private static final String TAG = "DineSmart";

    public static class TrendChartData {
        public List<Entry> entries;
        public List<String> xLabels;
        public boolean isDaily;

        public TrendChartData(List<Entry> entries, List<String> xLabels, boolean isDaily) {
            this.entries = entries;
            this.xLabels = xLabels;
            this.isDaily = isDaily;
        }
    }

    public static class TopDishesData {
        public List<BarEntry> entries;
        public List<String> dishNames;

        public TopDishesData(List<BarEntry> entries, List<String> dishNames) {
            this.entries = entries;
            this.dishNames = dishNames;
        }
    }

    public static class DayOfWeekData {
        public List<BarEntry> entries;
        public List<String> dayLabels;

        public DayOfWeekData(List<BarEntry> entries, List<String> dayLabels) {
            this.entries = entries;
            this.dayLabels = dayLabels;
        }
    }

    private final SalesRepository repository;

    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(true);
    private final MutableLiveData<Boolean> isEmpty = new MutableLiveData<>(false);
    private final MutableLiveData<Double> todaySales = new MutableLiveData<>(0.0);
    private final MutableLiveData<Double> monthSales = new MutableLiveData<>(0.0);
    private final MutableLiveData<Integer> monthOrdersCount = new MutableLiveData<>(0);
    private final MutableLiveData<Double> avgOrderValue = new MutableLiveData<>(0.0);

    private final MutableLiveData<TrendChartData> trendChartData = new MutableLiveData<>();
    private final MutableLiveData<TopDishesData> topDishesData = new MutableLiveData<>();
    private final MutableLiveData<DayOfWeekData> dayOfWeekData = new MutableLiveData<>();

    private List<Order> cachedOrders = new ArrayList<>();
    private boolean isDailyTrend = true;

    public SalesViewModel() {
        this.repository = new SalesRepository();
        loadSalesData();
    }

    public LiveData<Boolean> getIsLoading() { return isLoading; }
    public LiveData<Boolean> getIsEmpty() { return isEmpty; }
    public LiveData<Double> getTodaySales() { return todaySales; }
    public LiveData<Double> getMonthSales() { return monthSales; }
    public LiveData<Integer> getMonthOrdersCount() { return monthOrdersCount; }
    public LiveData<Double> getAvgOrderValue() { return avgOrderValue; }

    public LiveData<TrendChartData> getTrendChartData() { return trendChartData; }
    public LiveData<TopDishesData> getTopDishesData() { return topDishesData; }
    public LiveData<DayOfWeekData> getDayOfWeekData() { return dayOfWeekData; }
    public List<Order> getCachedOrders() { return cachedOrders; }

    public void loadSalesData() {
        isLoading.setValue(true);
        repository.fetchOrdersLast180Days()
                .addOnSuccessListener(querySnapshot -> {
                    List<Order> orders = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (QueryDocumentSnapshot doc : querySnapshot) {
                            try {
                                Order order = doc.toObject(Order.class);
                                order.id = doc.getId();
                                orders.add(order);
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing order: " + e.getMessage());
                            }
                        }
                    }

                    cachedOrders = orders;

                    if (orders.isEmpty()) {
                        isEmpty.setValue(true);
                        isLoading.setValue(false);
                    } else {
                        isEmpty.setValue(false);
                        calculateMetrics(orders);
                        calculateTopDishes(orders);
                        calculateDayOfWeek(orders);
                        calculateTrend(isDailyTrend);
                        isLoading.setValue(false);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error fetching sales data: " + e.getMessage());
                    isEmpty.setValue(true);
                    isLoading.setValue(false);
                });
    }

    public void setTrendMode(boolean isDaily) {
        this.isDailyTrend = isDaily;
        if (!cachedOrders.isEmpty()) {
            calculateTrend(isDailyTrend);
        }
    }

    private void calculateMetrics(List<Order> orders) {
        Calendar todayCal = Calendar.getInstance();
        int todayYear = todayCal.get(Calendar.YEAR);
        int todayMonth = todayCal.get(Calendar.MONTH);
        int todayDay = todayCal.get(Calendar.DAY_OF_MONTH);

        double todayTotal = 0;
        double monthTotal = 0;
        int monthCount = 0;

        for (Order order : orders) {
            if (order.createdAt == null) continue;

            Calendar orderCal = Calendar.getInstance();
            orderCal.setTime(order.createdAt.toDate());

            int orderYear = orderCal.get(Calendar.YEAR);
            int orderMonth = orderCal.get(Calendar.MONTH);
            int orderDay = orderCal.get(Calendar.DAY_OF_MONTH);

            // Today's Sales
            if (orderYear == todayYear && orderMonth == todayMonth && orderDay == todayDay) {
                todayTotal += order.total;
            }

            // This Month's Sales & Order Count
            if (orderYear == todayYear && orderMonth == todayMonth) {
                monthTotal += order.total;
                monthCount++;
            }
        }

        double aov = monthCount > 0 ? (monthTotal / monthCount) : 0.0;

        todaySales.setValue(todayTotal);
        monthSales.setValue(monthTotal);
        monthOrdersCount.setValue(monthCount);
        avgOrderValue.setValue(aov);
    }

    private void calculateTrend(boolean isDaily) {
        List<Entry> entries = new ArrayList<>();
        List<String> xLabels = new ArrayList<>();

        if (isDaily) {
            // Last 14 Days
            int numDays = 14;
            double[] dailySales = new double[numDays];
            SimpleDateFormat sdf = new SimpleDateFormat("dd MMM", Locale.getDefault());

            Calendar[] dayCals = new Calendar[numDays];
            for (int i = 0; i < numDays; i++) {
                Calendar c = Calendar.getInstance();
                c.add(Calendar.DAY_OF_YEAR, -(numDays - 1 - i));
                dayCals[i] = c;
                xLabels.add(sdf.format(c.getTime()));
            }

            for (Order order : cachedOrders) {
                if (order.createdAt == null) continue;
                Calendar orderCal = Calendar.getInstance();
                orderCal.setTime(order.createdAt.toDate());

                for (int i = 0; i < numDays; i++) {
                    Calendar c = dayCals[i];
                    if (orderCal.get(Calendar.YEAR) == c.get(Calendar.YEAR) &&
                            orderCal.get(Calendar.DAY_OF_YEAR) == c.get(Calendar.DAY_OF_YEAR)) {
                        dailySales[i] += order.total;
                        break;
                    }
                }
            }

            for (int i = 0; i < numDays; i++) {
                entries.add(new Entry(i, (float) dailySales[i]));
            }
        } else {
            // Last 6 Months
            int numMonths = 6;
            double[] monthlySales = new double[numMonths];
            SimpleDateFormat sdf = new SimpleDateFormat("MMM", Locale.getDefault());

            Calendar[] monthCals = new Calendar[numMonths];
            for (int i = 0; i < numMonths; i++) {
                Calendar c = Calendar.getInstance();
                c.add(Calendar.MONTH, -(numMonths - 1 - i));
                monthCals[i] = c;
                xLabels.add(sdf.format(c.getTime()));
            }

            for (Order order : cachedOrders) {
                if (order.createdAt == null) continue;
                Calendar orderCal = Calendar.getInstance();
                orderCal.setTime(order.createdAt.toDate());

                for (int i = 0; i < numMonths; i++) {
                    Calendar c = monthCals[i];
                    if (orderCal.get(Calendar.YEAR) == c.get(Calendar.YEAR) &&
                            orderCal.get(Calendar.MONTH) == c.get(Calendar.MONTH)) {
                        monthlySales[i] += order.total;
                        break;
                    }
                }
            }

            for (int i = 0; i < numMonths; i++) {
                entries.add(new Entry(i, (float) monthlySales[i]));
            }
        }

        trendChartData.setValue(new TrendChartData(entries, xLabels, isDaily));
    }

    private void calculateTopDishes(List<Order> orders) {
        Map<String, Integer> dishQtyMap = new HashMap<>();

        for (Order order : orders) {
            if (order.items == null) continue;
            for (OrderItem item : order.items) {
                if (item.name != null && !item.name.isEmpty() && item.qty > 0) {
                    Integer currentQty = dishQtyMap.get(item.name);
                    dishQtyMap.put(item.name, (currentQty != null ? currentQty : 0) + item.qty);
                }
            }
        }

        List<Map.Entry<String, Integer>> entryList = new ArrayList<>(dishQtyMap.entrySet());
        entryList.sort((e1, e2) -> Integer.compare(e2.getValue(), e1.getValue()));

        List<BarEntry> barEntries = new ArrayList<>();
        List<String> dishNames = new ArrayList<>();

        int maxDishes = Math.min(5, entryList.size());
        for (int i = 0; i < maxDishes; i++) {
            Map.Entry<String, Integer> entry = entryList.get(i);
            barEntries.add(new BarEntry(i, entry.getValue()));
            dishNames.add(entry.getKey());
        }

        topDishesData.setValue(new TopDishesData(barEntries, dishNames));
    }

    private void calculateDayOfWeek(List<Order> orders) {
        int[] dayCounts = new int[7];
        String[] dayLabelsArr = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

        for (Order order : orders) {
            if (order.createdAt == null) continue;
            Calendar cal = Calendar.getInstance();
            cal.setTime(order.createdAt.toDate());

            int dow = cal.get(Calendar.DAY_OF_WEEK);
            int index;
            switch (dow) {
                case Calendar.MONDAY: index = 0; break;
                case Calendar.TUESDAY: index = 1; break;
                case Calendar.WEDNESDAY: index = 2; break;
                case Calendar.THURSDAY: index = 3; break;
                case Calendar.FRIDAY: index = 4; break;
                case Calendar.SATURDAY: index = 5; break;
                case Calendar.SUNDAY: index = 6; break;
                default: index = 0; break;
            }
            dayCounts[index]++;
        }

        List<BarEntry> barEntries = new ArrayList<>();
        List<String> dayLabels = new ArrayList<>();

        for (int i = 0; i < 7; i++) {
            barEntries.add(new BarEntry(i, dayCounts[i]));
            dayLabels.add(dayLabelsArr[i]);
        }

        dayOfWeekData.setValue(new DayOfWeekData(barEntries, dayLabels));
    }
}
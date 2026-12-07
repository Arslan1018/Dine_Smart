package com.arslan.dinesmart.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.util.DemandPredictor;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public class InsightsRepository {

    private static final String TAG = "DineSmart";
    private final FirebaseFirestore db;

    public static class PredictionResult {
        public Map<String, float[]> predictions; // dishId -> float[7]
        public Map<String, String> dishNames;   // dishId -> dishName
        public List<String> dateLabels;         // Next 7 day labels
        public Map<String, Float> historicalAvg;// dishId -> 35-day avg quantity

        public PredictionResult(Map<String, float[]> predictions,
                                Map<String, String> dishNames,
                                List<String> dateLabels,
                                Map<String, Float> historicalAvg) {
            this.predictions = predictions;
            this.dishNames = dishNames;
            this.dateLabels = dateLabels;
            this.historicalAvg = historicalAvg;
        }
    }

    public interface InsightsCallback {
        void onSuccess(PredictionResult result);
        void onError(Exception e);
    }

    public InsightsRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    public void predictNextWeek(Context context, InsightsCallback callback) {
        Executors.newSingleThreadExecutor().execute(() -> {
            DemandPredictor predictor = null;
            try {
                predictor = new DemandPredictor(context);

                // 1. Fetch menu dishes
                QuerySnapshot menuSnapshot = Tasks.await(db.collection("menu").get());
                Map<String, String> dishNamesMap = new LinkedHashMap<>();
                for (QueryDocumentSnapshot doc : menuSnapshot) {
                    Dish dish = doc.toObject(Dish.class);
                    dish.id = doc.getId();
                    if (dish.name != null && !dish.name.isEmpty()) {
                        dishNamesMap.put(dish.id, dish.name);
                    }
                }

                // 2. Fetch last 35 days of orders
                Calendar cal35Ago = Calendar.getInstance();
                cal35Ago.add(Calendar.DAY_OF_YEAR, -34);
                cal35Ago.set(Calendar.HOUR_OF_DAY, 0);
                cal35Ago.set(Calendar.MINUTE, 0);
                cal35Ago.set(Calendar.SECOND, 0);
                cal35Ago.set(Calendar.MILLISECOND, 0);

                Timestamp timestamp35DaysAgo = new Timestamp(cal35Ago.getTime());
                QuerySnapshot ordersSnapshot = Tasks.await(db.collection("orders")
                        .whereGreaterThan("createdAt", timestamp35DaysAgo)
                        .get());

                List<Order> orders = new ArrayList<>();
                for (QueryDocumentSnapshot doc : ordersSnapshot) {
                    try {
                        Order order = doc.toObject(Order.class);
                        order.id = doc.getId();
                        orders.add(order);
                    } catch (Exception ex) {
                        Log.e(TAG, "Error parsing order: " + ex.getMessage());
                    }
                }

                // If menu is empty, discover dishes from orders
                if (dishNamesMap.isEmpty()) {
                    for (Order order : orders) {
                        if (order.items != null) {
                            for (OrderItem item : order.items) {
                                if (item.dishId != null && item.name != null) {
                                    dishNamesMap.put(item.dishId, item.name);
                                }
                            }
                        }
                    }
                }

                // 3. Compute daily quantity per dish for 35 historical days (0 to 34)
                long startMs = cal35Ago.getTimeInMillis();
                Map<String, float[]> timelineMap = new HashMap<>(); // dishId -> float[35 + 7]

                for (String dishId : dishNamesMap.keySet()) {
                    timelineMap.put(dishId, new float[42]); // 35 historical + 7 future
                }

                for (Order order : orders) {
                    if (order.createdAt == null || order.items == null) continue;
                    long orderTime = order.createdAt.toDate().getTime();
                    int dayIdx = (int) ((orderTime - startMs) / (24 * 60 * 60 * 1000L));

                    if (dayIdx >= 0 && dayIdx < 35) {
                        for (OrderItem item : order.items) {
                            if (item.qty <= 0) continue;
                            String dishId = item.dishId;

                            // Fallback lookup by name if dishId not present directly
                            if (dishId == null || !timelineMap.containsKey(dishId)) {
                                for (Map.Entry<String, String> entry : dishNamesMap.entrySet()) {
                                    if (entry.getValue().equalsIgnoreCase(item.name)) {
                                        dishId = entry.getKey();
                                        break;
                                    }
                                }
                            }

                            if (dishId != null && timelineMap.containsKey(dishId)) {
                                float[] timeline = timelineMap.get(dishId);
                                if (timeline != null) {
                                    timeline[dayIdx] += item.qty;
                                }
                            }
                        }
                    }
                }

                // Historical average calculation per dish
                Map<String, Float> historicalAvgMap = new HashMap<>();
                for (Map.Entry<String, float[]> entry : timelineMap.entrySet()) {
                    float sum = 0;
                    float[] timeline = entry.getValue();
                    for (int i = 0; i < 35; i++) {
                        sum += timeline[i];
                    }
                    historicalAvgMap.put(entry.getKey(), sum / 35.0f);
                }

                // 4. Compute next 7 days date labels & predict
                List<String> next7DayLabels = new ArrayList<>();
                SimpleDateFormat sdf = new SimpleDateFormat("EEE MM/dd", Locale.getDefault());
                Calendar today = Calendar.getInstance();

                for (int F = 0; F < 7; F++) {
                    Calendar futureCal = (Calendar) today.clone();
                    futureCal.add(Calendar.DAY_OF_YEAR, F + 1);
                    next7DayLabels.add(sdf.format(futureCal.getTime()));

                    int targetIdx = 35 + F;
                    int dow = futureCal.get(Calendar.DAY_OF_WEEK); // 1=Sun, 2=Mon...
                    int monday0 = (dow + 5) % 7; // Mon=0 .. Sun=6

                    for (Map.Entry<String, float[]> entry : timelineMap.entrySet()) {
                        String dishId = entry.getKey();
                        float[] timeline = entry.getValue();

                        // avg_dow4: mean of the same weekday for the last 4 weeks
                        float sumDow4 = timeline[targetIdx - 7] + timeline[targetIdx - 14] +
                                timeline[targetIdx - 21] + timeline[targetIdx - 28];
                        float avgDow4 = sumDow4 / 4.0f;

                        // lag7: quantity 7 days before targetIdx
                        float lag7 = timeline[targetIdx - 7];

                        // avg7: mean of previous 7 days
                        float sumPrev7 = 0;
                        for (int k = 1; k <= 7; k++) {
                            sumPrev7 += timeline[targetIdx - k];
                        }
                        float avg7 = sumPrev7 / 7.0f;

                        // Predict & Blend
                        float blendedVal = predictor.blend(dishId, monday0, avgDow4, lag7, avg7);
                        timeline[targetIdx] = blendedVal;
                    }
                }

                // Build predictions map (dishId -> float[7])
                Map<String, float[]> predictionsMap = new LinkedHashMap<>();
                for (Map.Entry<String, float[]> entry : timelineMap.entrySet()) {
                    float[] fullTimeline = entry.getValue();
                    float[] next7 = new float[7];
                    System.arraycopy(fullTimeline, 35, next7, 0, 7);
                    predictionsMap.put(entry.getKey(), next7);
                }

                PredictionResult result = new PredictionResult(predictionsMap, dishNamesMap, next7DayLabels, historicalAvgMap);
                new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(result));

            } catch (Exception e) {
                Log.e(TAG, "Error performing demand prediction: " + e.getMessage(), e);
                new Handler(Looper.getMainLooper()).post(() -> callback.onError(e));
            } finally {
                if (predictor != null) {
                    predictor.close();
                }
            }
        });
    }
}

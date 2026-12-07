package com.arslan.dinesmart.util;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.model.Review;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class DemoDataGenerator {

    private static final String TAG = "DineSmart";
    private static final int BATCH_SIZE = 400;

    private static final String[] USER_POOL = {
            "demo_user_1", "demo_user_2", "demo_user_3", "demo_user_4",
            "demo_user_5", "demo_user_6", "demo_user_7", "demo_user_8"
    };

    // Realistic review sentences (26 total, including Roman Urdu)
    private static final String[] RATING_5_REVIEWS = {
            "Aitibar se sab se acha khana! Loved it!",
            "Bohat mazedar tha, super fresh and hot.",
            "La jawab taste! Best dish on the menu.",
            "Absolute perfection! Highly recommended.",
            "Zabardast quality aur fast service.",
            "Mind-blowing flavor! Will order again.",
            "Super delicious! Perfectly cooked.",
            "Awesome taste and great presentation."
    };

    private static final String[] RATING_4_REVIEWS = {
            "Boht accha tha, standard taste.",
            "Good portion size and nice packaging.",
            "Taste matches expectations, solid meal.",
            "Khana fresh tha aur quantity bhi achi thi.",
            "Really tasty, just needed a bit more spice.",
            "Very good overall, fast delivery to table."
    };

    private static final String[] RATING_3_REVIEWS = {
            "Average taste, nothing extraordinary.",
            "Thora thanda tha, but overall okay.",
            "Portion size thori kam thi.",
            "Okay experience, could be better."
    };

    private static final String[] RATING_2_REVIEWS = {
            "Thanda aya aur late ho gaya.",
            "Too oily and lacked flavor.",
            "Service slow thi aur khana lukewarm tha.",
            "Not as good as expected, disappointing."
    };

    private static final String[] RATING_1_REVIEWS = {
            "Bilkul maza nahi aya, zero quality.",
            "Extremely bad experience, cold and tasteless.",
            "Quality worst thi, never ordering this again.",
            "Uncooked and terrible flavor."
    };

    private static class BatchOp {
        DocumentReference ref;
        Object data;

        BatchOp(DocumentReference ref, Object data) {
            this.ref = ref;
            this.data = data;
        }
    }

    public static void generate(Runnable onDone, Consumer<String> onError) {
        generate(null, onDone, onError);
    }

    public static void generate(Context context, Runnable onDone, Consumer<String> onError) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("menu").get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot.isEmpty()) {
                        String err = "No dishes found in 'menu' collection! Please add menu items first.";
                        Log.e(TAG, err);
                        if (onError != null) onError.accept(err);
                        return;
                    }

                    List<Dish> dishes = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : querySnapshot) {
                        Dish dish = doc.toObject(Dish.class);
                        dish.id = doc.getId();
                        dishes.add(dish);
                    }

                    try {
                        buildAndCommitDemoData(db, dishes, context, onDone, onError);
                    } catch (Exception e) {
                        Log.e(TAG, "Error generating demo data: " + e.getMessage(), e);
                        if (onError != null) onError.accept("Error generating demo data: " + e.getMessage());
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to read menu collection: " + e.getMessage());
                    if (onError != null) onError.accept("Failed to read menu: " + e.getMessage());
                });
    }

    private static void buildAndCommitDemoData(
            FirebaseFirestore db,
            List<Dish> dishes,
            Context context,
            Runnable onDone,
            Consumer<String> onError) {

        Random random = new Random();

        // 1. Find specific dishes for combo pairs
        Dish burgerDish = findDishByName(dishes, "burger");
        Dish friesDish = findDishByName(dishes, "fries");
        Dish drinkDish = findDishByName(dishes, "drink", "coke", "soda", "pepsi", "beverage", "lassi");
        Dish biryaniDish = findDishByName(dishes, "biryani");
        Dish raitaDish = findDishByName(dishes, "raita", "lassi");
        Dish pizzaDish = findDishByName(dishes, "pizza");
        Dish karahiDish = findDishByName(dishes, "karahi", "handi");
        Dish naanDish = findDishByName(dishes, "naan", "roti");

        // Fallbacks if null
        if (burgerDish == null) burgerDish = getRandomDish(dishes, random);
        if (friesDish == null) friesDish = getRandomDish(dishes, random);
        if (drinkDish == null) drinkDish = getRandomDish(dishes, random);
        if (biryaniDish == null) biryaniDish = getRandomDish(dishes, random);
        if (raitaDish == null) raitaDish = getRandomDish(dishes, random);
        if (pizzaDish == null) pizzaDish = getRandomDish(dishes, random);
        if (karahiDish == null) karahiDish = getRandomDish(dishes, random);
        if (naanDish == null) naanDish = getRandomDish(dishes, random);

        // Popular dishes (3 or 4)
        List<Dish> popularDishes = new ArrayList<>();
        if (biryaniDish != null && !popularDishes.contains(biryaniDish)) popularDishes.add(biryaniDish);
        if (burgerDish != null && !popularDishes.contains(burgerDish)) popularDishes.add(burgerDish);
        if (pizzaDish != null && !popularDishes.contains(pizzaDish)) popularDishes.add(pizzaDish);
        for (Dish d : dishes) {
            if (popularDishes.size() >= 4) break;
            if (!popularDishes.contains(d)) popularDishes.add(d);
        }

        // Unpopular dishes (2 chosen dishes with lower ratings 1-3)
        List<Dish> unpopularDishes = new ArrayList<>();
        for (Dish d : dishes) {
            if (!popularDishes.contains(d)) {
                unpopularDishes.add(d);
                if (unpopularDishes.size() >= 2) break;
            }
        }
        if (unpopularDishes.isEmpty()) {
            unpopularDishes.add(dishes.get(random.nextInt(dishes.size())));
        }

        List<BatchOp> batchOps = new ArrayList<>();
        int orderCount = 0;

        // 2. Generate ~10 weeks (70 days) of historical orders ending yesterday
        for (int dayOffset = 70; dayOffset >= 1; dayOffset--) {
            Calendar dayCal = Calendar.getInstance();
            dayCal.add(Calendar.DAY_OF_YEAR, -dayOffset);

            int dayOfWeek = dayCal.get(Calendar.DAY_OF_WEEK);
            boolean isWeekendOrFriday = (dayOfWeek == Calendar.FRIDAY || dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY);
            boolean isFridayOrSunday = (dayOfWeek == Calendar.FRIDAY || dayOfWeek == Calendar.SUNDAY);

            // Daily order count: 8-25, 1.6x multiplier for Fri/Sat/Sun
            int baseDailyOrders = 8 + random.nextInt(18);
            int numDailyOrders = isWeekendOrFriday ? (int) Math.round(baseDailyOrders * 1.6) : baseDailyOrders;

            for (int i = 0; i < numDailyOrders; i++) {
                // Determine hour (Lunch 13-15, Dinner 19-22 busiest)
                int hour;
                int hourRoll = random.nextInt(100);
                if (hourRoll < 40) {
                    // Lunch (13, 14, 15)
                    hour = 13 + random.nextInt(3);
                } else if (hourRoll < 80) {
                    // Dinner (19, 20, 21, 22)
                    hour = 19 + random.nextInt(4);
                } else {
                    // Other hours (11, 12, 16, 17, 18, 23)
                    int[] otherHours = {11, 12, 16, 17, 18, 23};
                    hour = otherHours[random.nextInt(otherHours.length)];
                }

                Calendar orderCal = (Calendar) dayCal.clone();
                orderCal.set(Calendar.HOUR_OF_DAY, hour);
                orderCal.set(Calendar.MINUTE, random.nextInt(60));
                orderCal.set(Calendar.SECOND, random.nextInt(60));
                Timestamp createdAt = new Timestamp(orderCal.getTime());

                // Select items (1-5 distinct items)
                int numItems = 1 + random.nextInt(5);
                List<OrderItem> orderItems = new ArrayList<>();
                Set<String> addedDishIds = new HashSet<>();

                // Biryani sell boost of ~40% on Fri & Sun
                if (isFridayOrSunday && biryaniDish != null && random.nextFloat() < 0.7f) {
                    addOrderItem(orderItems, addedDishIds, biryaniDish, random);
                    if (random.nextFloat() < 0.6f && raitaDish != null) {
                        addOrderItem(orderItems, addedDishIds, raitaDish, random);
                    }
                }

                while (orderItems.size() < numItems) {
                    Dish selectedDish;
                    float randVal = random.nextFloat();

                    if (randVal < 0.55f && !popularDishes.isEmpty()) {
                        selectedDish = popularDishes.get(random.nextInt(popularDishes.size()));
                    } else {
                        selectedDish = dishes.get(random.nextInt(dishes.size()));
                    }

                    if (addedDishIds.contains(selectedDish.id)) {
                        if (addedDishIds.size() >= dishes.size()) break;
                        continue;
                    }

                    addOrderItem(orderItems, addedDishIds, selectedDish, random);

                    // Pair combos
                    if (orderItems.size() < numItems) {
                        if (selectedDish == burgerDish && friesDish != null && random.nextFloat() < 0.7f) {
                            addOrderItem(orderItems, addedDishIds, friesDish, random);
                            if (orderItems.size() < numItems && drinkDish != null && random.nextFloat() < 0.6f) {
                                addOrderItem(orderItems, addedDishIds, drinkDish, random);
                            }
                        } else if (selectedDish == biryaniDish && raitaDish != null && random.nextFloat() < 0.7f) {
                            addOrderItem(orderItems, addedDishIds, raitaDish, random);
                        } else if (selectedDish == pizzaDish && drinkDish != null && random.nextFloat() < 0.7f) {
                            addOrderItem(orderItems, addedDishIds, drinkDish, random);
                        } else if (selectedDish == karahiDish && naanDish != null && random.nextFloat() < 0.7f) {
                            addOrderItem(orderItems, addedDishIds, naanDish, random);
                        }
                    }
                }

                double total = 0;
                for (OrderItem item : orderItems) {
                    total += (item.qty * item.price);
                }

                DocumentReference orderRef = db.collection("orders").document();
                String orderId = orderRef.getId();
                int tableNumber = 1 + random.nextInt(10);
                String userId = USER_POOL[random.nextInt(USER_POOL.length)];

                Order order = new Order(orderId, userId, tableNumber, total, orderItems, createdAt);
                order.status = "Served";
                order.demo = true;

                batchOps.add(new BatchOp(orderRef, order));
                orderCount++;
            }
        }

        // 3. Generate ~150 reviews
        int reviewCount = 150;
        for (int i = 0; i < reviewCount; i++) {
            int dayOffset = 1 + random.nextInt(70);
            Calendar revCal = Calendar.getInstance();
            revCal.add(Calendar.DAY_OF_YEAR, -dayOffset);
            revCal.set(Calendar.HOUR_OF_DAY, 12 + random.nextInt(10));
            revCal.set(Calendar.MINUTE, random.nextInt(60));
            Timestamp createdAt = new Timestamp(revCal.getTime());

            Dish targetDish;
            int rating;
            String reviewText;

            float pickRoll = random.nextFloat();
            if (pickRoll < 0.6f && !popularDishes.isEmpty()) {
                // Popular dish: mostly 4-5 stars
                targetDish = popularDishes.get(random.nextInt(popularDishes.size()));
                rating = (random.nextFloat() < 0.75f) ? 5 : 4;
            } else if (pickRoll < 0.85f && !unpopularDishes.isEmpty()) {
                // Unpopular dish: mostly 1-3 stars
                targetDish = unpopularDishes.get(random.nextInt(unpopularDishes.size()));
                float rRoll = random.nextFloat();
                if (rRoll < 0.45f) rating = 1;
                else if (rRoll < 0.80f) rating = 2;
                else rating = 3;
            } else {
                targetDish = dishes.get(random.nextInt(dishes.size()));
                rating = 3 + random.nextInt(3); // 3, 4, 5
            }

            reviewText = getRandomReviewText(rating, random);

            DocumentReference revRef = db.collection("reviews").document();
            String revId = revRef.getId();
            String userId = USER_POOL[random.nextInt(USER_POOL.length)];

            Review review = new Review(revId, targetDish.id, targetDish.name, userId, rating, reviewText, "", createdAt);
            review.demo = true;

            batchOps.add(new BatchOp(revRef, review));
        }

        // 4. Commit batchOps in chunks of <= 400
        final int finalOrderCount = orderCount;
        final int finalReviewCount = reviewCount;

        commitBatchesSequentially(db, batchOps, 0, finalOrderCount, finalReviewCount, context, onDone, onError);
    }

    private static void commitBatchesSequentially(
            FirebaseFirestore db,
            List<BatchOp> ops,
            int startIndex,
            int totalOrders,
            int totalReviews,
            Context context,
            Runnable onDone,
            Consumer<String> onError) {

        if (startIndex >= ops.size()) {
            String msg = "Demo data generated successfully! Orders: " + totalOrders + ", Reviews: " + totalReviews;
            Log.d(TAG, msg);
            if (context != null) {
                Toast.makeText(context, "Generated " + totalOrders + " orders & " + totalReviews + " reviews!", Toast.LENGTH_LONG).show();
            }
            if (onDone != null) onDone.run();
            return;
        }

        int endIndex = Math.min(startIndex + BATCH_SIZE, ops.size());
        WriteBatch batch = db.batch();

        for (int i = startIndex; i < endIndex; i++) {
            BatchOp op = ops.get(i);
            batch.set(op.ref, op.data);
        }

        batch.commit()
                .addOnSuccessListener(aVoid -> {
                    commitBatchesSequentially(db, ops, endIndex, totalOrders, totalReviews, context, onDone, onError);
                })
                .addOnFailureListener(e -> {
                    String err = "Batch commit failed at index " + startIndex + ": " + e.getMessage();
                    Log.e(TAG, err);
                    if (onError != null) onError.accept(err);
                });
    }

    public static void deleteDemoData(Runnable onDone, Consumer<String> onError) {
        deleteDemoData(null, onDone, onError);
    }

    public static void deleteDemoData(Context context, Runnable onDone, Consumer<String> onError) {
        Executors.newSingleThreadExecutor().execute(() -> {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            List<DocumentReference> refsToDelete = new ArrayList<>();

            try {
                // 1. Collect demo orders
                try {
                    QuerySnapshot ordersSnapshot = Tasks.await(db.collection("orders").get());
                    for (QueryDocumentSnapshot doc : ordersSnapshot) {
                        Boolean isDemo = doc.getBoolean("demo");
                        String userId = doc.getString("userId");
                        if (Boolean.TRUE.equals(isDemo) || (userId != null && userId.startsWith("demo_user_"))) {
                            refsToDelete.add(doc.getReference());
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error fetching orders for deletion: " + e.getMessage());
                }

                // 2. Collect demo reviews
                try {
                    QuerySnapshot reviewsSnapshot = Tasks.await(db.collection("reviews").get());
                    for (QueryDocumentSnapshot doc : reviewsSnapshot) {
                        Boolean isDemo = doc.getBoolean("demo");
                        String userId = doc.getString("userId");
                        if (Boolean.TRUE.equals(isDemo) || (userId != null && userId.startsWith("demo_user_"))) {
                            refsToDelete.add(doc.getReference());
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error fetching reviews for deletion: " + e.getMessage());
                }

                // 3. Collect demo menu items (if any)
                try {
                    QuerySnapshot menuSnapshot = Tasks.await(db.collection("menu").get());
                    for (QueryDocumentSnapshot doc : menuSnapshot) {
                        Boolean isDemo = doc.getBoolean("demo");
                        if (Boolean.TRUE.equals(isDemo)) {
                            refsToDelete.add(doc.getReference());
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error fetching menu for deletion: " + e.getMessage());
                }

                if (refsToDelete.isEmpty()) {
                    String msg = "No demo data found to delete.";
                    Log.d(TAG, msg);
                    new Handler(Looper.getMainLooper()).post(() -> {
                        if (context != null) {
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show();
                        }
                        if (onDone != null) onDone.run();
                    });
                    return;
                }

                // Delete in chunks using WriteBatch with fallback to individual deletes
                int chunkSize = 200;
                int totalDeleted = 0;

                for (int i = 0; i < refsToDelete.size(); i += chunkSize) {
                    int end = Math.min(i + chunkSize, refsToDelete.size());
                    List<DocumentReference> chunkRefs = refsToDelete.subList(i, end);

                    try {
                        WriteBatch batch = db.batch();
                        for (DocumentReference ref : chunkRefs) {
                            batch.delete(ref);
                        }
                        Tasks.await(batch.commit());
                        totalDeleted += chunkRefs.size();
                    } catch (Exception batchEx) {
                        Log.w(TAG, "Batch delete failed at index " + i + ", falling back to individual deletes: " + batchEx.getMessage());
                        for (DocumentReference ref : chunkRefs) {
                            try {
                                Tasks.await(ref.delete());
                                totalDeleted++;
                            } catch (Exception indEx) {
                                Log.e(TAG, "Failed to delete doc " + ref.getPath() + ": " + indEx.getMessage());
                            }
                        }
                    }
                }

                final int finalDeletedCount = totalDeleted;
                String successMsg = "Successfully deleted " + finalDeletedCount + " demo items!";
                Log.d(TAG, successMsg);

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (context != null) {
                        Toast.makeText(context, successMsg, Toast.LENGTH_LONG).show();
                    }
                    if (onDone != null) onDone.run();
                });

            } catch (Exception e) {
                String errMsg = "Failed to delete demo data: " + e.getMessage();
                Log.e(TAG, errMsg, e);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (context != null) {
                        Toast.makeText(context, errMsg, Toast.LENGTH_LONG).show();
                    }
                    if (onError != null) onError.accept(errMsg);
                });
            }
        });
    }

    private static void addOrderItem(List<OrderItem> orderItems, Set<String> addedDishIds, Dish dish, Random random) {
        if (dish == null || addedDishIds.contains(dish.id)) return;
        int qty = 1 + random.nextInt(3);
        orderItems.add(new OrderItem(dish.id, dish.name, qty, dish.price));
        addedDishIds.add(dish.id);
    }

    private static Dish findDishByName(List<Dish> dishes, String... keywords) {
        for (Dish d : dishes) {
            if (d.name == null) continue;
            String lowerName = d.name.toLowerCase();
            for (String kw : keywords) {
                if (lowerName.contains(kw.toLowerCase())) {
                    return d;
                }
            }
        }
        return null;
    }

    private static Dish getRandomDish(List<Dish> dishes, Random random) {
        if (dishes == null || dishes.isEmpty()) return null;
        return dishes.get(random.nextInt(dishes.size()));
    }

    private static String getRandomReviewText(int rating, Random random) {
        switch (rating) {
            case 5:
                return RATING_5_REVIEWS[random.nextInt(RATING_5_REVIEWS.length)];
            case 4:
                return RATING_4_REVIEWS[random.nextInt(RATING_4_REVIEWS.length)];
            case 3:
                return RATING_3_REVIEWS[random.nextInt(RATING_3_REVIEWS.length)];
            case 2:
                return RATING_2_REVIEWS[random.nextInt(RATING_2_REVIEWS.length)];
            case 1:
            default:
                return RATING_1_REVIEWS[random.nextInt(RATING_1_REVIEWS.length)];
        }
    }
}
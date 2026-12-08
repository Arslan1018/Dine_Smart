package com.arslan.dinesmart.repository;

import android.util.Log;

import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.util.GeminiClient;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class ChatbotRepository {

    private static final String TAG = "DineSmart";
    private final FirebaseFirestore db;
    private final GeminiClient geminiClient;
    private final Gson gson;

    private Map<String, Dish> cachedAvailableMenu = null;
    private Map<String, Integer> cachedPopularityMap = null;
    private List<String> cachedCategories = null;

    public interface ChatCallback {
        void onResponse(String reply, List<Dish> recommendedDishes);
        void onError(String error);
    }

    public static class IntentFilter {
        public String intent; // "recommend", "greeting", "other"
        public Double maxPrice;
        public Double minPrice;
        public Boolean vegOnly;
        public String spice; // "hot", "mild", "none"
        public List<String> categories;
        public List<String> keywords;
        public Integer people;
        public String language; // "english", "roman_urdu"
    }

    public ChatbotRepository() {
        this.db = FirebaseFirestore.getInstance();
        this.geminiClient = GeminiClient.getInstance();
        this.gson = new Gson();
    }

    public void sendMessage(String userMessage, List<String> conversationHistory, ChatCallback callback) {
        loadMenuAndPopularityIfNeeded(() -> {
            performHybridRecommendation(userMessage, conversationHistory, callback);
        }, error -> {
            if (callback != null) callback.onError(error);
        });
    }

    private void loadMenuAndPopularityIfNeeded(Runnable onDone, Consumer<String> onError) {
        if (cachedAvailableMenu != null && cachedPopularityMap != null) {
            if (onDone != null) onDone.run();
            return;
        }

        db.collection("menu").get()
                .addOnSuccessListener(querySnapshot -> {
                    Map<String, Dish> menuMap = new LinkedHashMap<>();
                    List<String> categories = new ArrayList<>();

                    if (querySnapshot != null) {
                        for (QueryDocumentSnapshot doc : querySnapshot) {
                            try {
                                Dish dish = doc.toObject(Dish.class);
                                dish.id = doc.getId();
                                if (dish.available) {
                                    menuMap.put(dish.id, dish);
                                    if (dish.category != null && !dish.category.trim().isEmpty()) {
                                        String catName = dish.category.trim();
                                        boolean exists = false;
                                        for (String c : categories) {
                                            if (c.equalsIgnoreCase(catName)) {
                                                exists = true;
                                                break;
                                            }
                                        }
                                        if (!exists) {
                                            categories.add(catName);
                                        }
                                    }
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing menu dish: " + e.getMessage());
                            }
                        }
                    }
                    cachedAvailableMenu = menuMap;
                    cachedCategories = categories;

                    loadPopularityIfNeeded(onDone);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to load menu for chatbot: " + e.getMessage());
                    if (onError != null) onError.accept("Failed to load menu: " + e.getMessage());
                });
    }

    private void loadPopularityIfNeeded(Runnable onDone) {
        if (cachedPopularityMap != null) {
            if (onDone != null) onDone.run();
            return;
        }

        db.collection("orders").get()
                .addOnSuccessListener(querySnapshot -> {
                    Map<String, Integer> popMap = new HashMap<>();
                    if (querySnapshot != null) {
                        for (QueryDocumentSnapshot doc : querySnapshot) {
                            try {
                                Order order = doc.toObject(Order.class);
                                if (order.items != null) {
                                    for (OrderItem item : order.items) {
                                        if (item.dishId != null && item.qty > 0) {
                                            Integer currentCount = popMap.get(item.dishId);
                                            popMap.put(item.dishId, (currentCount != null ? currentCount : 0) + item.qty);
                                        }
                                    }
                                }
                            } catch (Exception ignored) {}
                        }
                    }
                    cachedPopularityMap = popMap;
                    if (onDone != null) onDone.run();
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Failed to load order popularity, using 0 fallback: " + e.getMessage());
                    cachedPopularityMap = new HashMap<>();
                    if (onDone != null) onDone.run();
                });
    }

    private void performHybridRecommendation(String userMessage, List<String> conversationHistory, ChatCallback callback) {
        // STEP 1: Intent Extraction using GeminiClient (json = true, temperature = 0.1)
        String categoriesListStr = cachedCategories != null ? cachedCategories.toString() : "[]";

        String intentPrompt = "Extract the customer's request for a restaurant menu. Customer may write English or Roman Urdu. Menu categories: "
                + categoriesListStr
                + ". Reply ONLY as JSON: {\"intent\":\"recommend\"|\"greeting\"|\"other\", \"maxPrice\":number|null, \"minPrice\":number|null, \"vegOnly\":true|false, \"spice\":\"hot\"|\"mild\"|\"none\", \"categories\":[from the list only], \"keywords\":[lowercase food words such as chicken, beef, rice, sweet, drink, cheese], \"people\":number|null, \"language\":\"english\"|\"roman_urdu\"}. Notes: 'meetha'/'sweet' means categories [Desserts] and keyword sweet; 'thanda'/'cold' or 'pani' means Drinks; 'spicy'/'teekha'/'masaledar' means spice 'hot'; 'mild'/'kam mirch' means 'mild'; 'under X' / 'X se kam' / 'budget X' sets maxPrice X. Customer: "
                + userMessage;

        geminiClient.generate(intentPrompt, true, 0.1, new GeminiClient.Callback() {
            @Override
            public void onSuccess(String rawJson) {
                Log.d(TAG, "Extracted Filters JSON: " + rawJson);

                IntentFilter filter = parseIntentFilter(rawJson);

                // STEP 2: Java Filtering and Ranking (No AI)
                List<Dish> chosenDishes = filterAndRankDishes(filter);

                // STEP 3: Reply Text Generation (json = false, temperature = 0.6)
                generateReplyText(userMessage, filter, chosenDishes, callback);
            }

            @Override
            public void onError(String error) {
                Log.w(TAG, "Step 1 Intent Extraction failed (" + error + "), attempting local fallback intent.");
                IntentFilter fallbackFilter = parseLocalFallbackIntent(userMessage);
                Log.d(TAG, "Extracted Filters JSON (Local Fallback): " + gson.toJson(fallbackFilter));

                List<Dish> chosenDishes = filterAndRankDishes(fallbackFilter);
                generateReplyText(userMessage, fallbackFilter, chosenDishes, callback);
            }
        });
    }

    private IntentFilter parseIntentFilter(String rawJson) {
        try {
            String clean = rawJson.trim();
            if (clean.startsWith("```json")) clean = clean.substring(7);
            else if (clean.startsWith("```")) clean = clean.substring(3);
            if (clean.endsWith("```")) clean = clean.substring(0, clean.length() - 3);
            clean = clean.trim();

            IntentFilter filter = gson.fromJson(clean, IntentFilter.class);
            if (filter != null) return filter;
        } catch (Exception e) {
            Log.w(TAG, "Error parsing intent filter JSON: " + e.getMessage());
        }
        return new IntentFilter();
    }

    private IntentFilter parseLocalFallbackIntent(String userMessage) {
        IntentFilter filter = new IntentFilter();
        String lower = userMessage != null ? userMessage.toLowerCase() : "";

        if (lower.contains("hello") || lower.contains("hi") || lower.contains("assalam") || lower.contains("hey")) {
            filter.intent = "greeting";
        } else {
            filter.intent = "recommend";
        }

        filter.language = (lower.contains("hai") || lower.contains("ka") || lower.contains("batao") || lower.contains("chahiye") || lower.contains("meetha") || lower.contains("metha"))
                ? "roman_urdu" : "english";

        if (lower.contains("veg") || lower.contains("sabzi")) {
            filter.vegOnly = true;
        }

        if (lower.contains("spicy") || lower.contains("teekha") || lower.contains("masaledar")) {
            filter.spice = "hot";
        } else if (lower.contains("mild") || lower.contains("kam mirch")) {
            filter.spice = "mild";
        }

        List<String> cats = new ArrayList<>();
        if (lower.contains("burger")) cats.add("Burgers");
        if (lower.contains("pizza")) cats.add("Pizza");
        if (lower.contains("desi") || lower.contains("biryani") || lower.contains("karahi")) cats.add("Desi");
        if (lower.contains("drink") || lower.contains("beverage") || lower.contains("lassi") || lower.contains("thanda")) cats.add("Drinks");
        if (lower.contains("metha") || lower.contains("meetha") || lower.contains("sweet") || lower.contains("dessert")) cats.add("Desserts");
        filter.categories = cats;

        List<String> kws = new ArrayList<>();
        if (lower.contains("chicken")) kws.add("chicken");
        if (lower.contains("beef")) kws.add("beef");
        if (lower.contains("rice") || lower.contains("biryani")) kws.add("rice");
        if (lower.contains("cheese")) kws.add("cheese");
        if (lower.contains("sweet") || lower.contains("metha") || lower.contains("meetha")) kws.add("sweet");
        if (lower.contains("sushi")) kws.add("sushi");
        if (lower.contains("fish")) kws.add("fish");
        if (lower.contains("pasta")) kws.add("pasta");
        filter.keywords = kws;

        return filter;
    }

    private List<Dish> filterAndRankDishes(IntentFilter filter) {
        if (cachedAvailableMenu == null || cachedAvailableMenu.isEmpty()) {
            return new ArrayList<>();
        }

        List<Dish> currentList = new ArrayList<>(cachedAvailableMenu.values());
        Log.d(TAG, "Step 0 - Total Available Dishes: " + currentList.size());

        // Hard Filter 1: maxPrice & minPrice (NEVER DROPPED)
        List<Dish> priceFiltered = new ArrayList<>();
        for (Dish d : currentList) {
            boolean passMax = filter.maxPrice == null || d.price <= filter.maxPrice;
            boolean passMin = filter.minPrice == null || d.price >= filter.minPrice;
            if (passMax && passMin) {
                priceFiltered.add(d);
            }
        }
        currentList = priceFiltered;
        Log.d(TAG, "Step 1 - After Price Filter (max=" + filter.maxPrice + ", min=" + filter.minPrice + "): " + currentList.size());

        // Hard Filter 2: vegOnly (NEVER DROPPED)
        if (filter.vegOnly != null && filter.vegOnly) {
            List<Dish> vegFiltered = new ArrayList<>();
            for (Dish d : currentList) {
                if (d.isVeg) {
                    vegFiltered.add(d);
                }
            }
            currentList = vegFiltered;
        }
        Log.d(TAG, "Step 2 - After Veg Filter (vegOnly=" + filter.vegOnly + "): " + currentList.size());

        // Preference Filter 3: Keywords
        if (filter.keywords != null && !filter.keywords.isEmpty()) {
            List<Dish> kwFiltered = new ArrayList<>();
            for (Dish d : currentList) {
                if (countKeywordMatches(d, filter.keywords) > 0) {
                    kwFiltered.add(d);
                }
            }
            if (!kwFiltered.isEmpty()) {
                currentList = kwFiltered;
                Log.d(TAG, "Step 3 - After Keyword Filter (" + filter.keywords + "): " + currentList.size());
            } else {
                Log.d(TAG, "Step 3 - Keyword Filter (" + filter.keywords + ") yielded 0 matches! Relaxing keyword filter.");
            }
        } else {
            Log.d(TAG, "Step 3 - Keyword Filter skipped.");
        }

        // Preference Filter 4: Spice
        if (filter.spice != null && !filter.spice.equalsIgnoreCase("none")) {
            List<Dish> spiceFiltered = new ArrayList<>();
            for (Dish d : currentList) {
                if (filter.spice.equalsIgnoreCase("hot") && d.spiceLevel >= 2) {
                    spiceFiltered.add(d);
                } else if (filter.spice.equalsIgnoreCase("mild") && d.spiceLevel <= 1) {
                    spiceFiltered.add(d);
                }
            }
            if (!spiceFiltered.isEmpty()) {
                currentList = spiceFiltered;
                Log.d(TAG, "Step 4 - After Spice Filter (spice=" + filter.spice + "): " + currentList.size());
            } else {
                Log.d(TAG, "Step 4 - Spice Filter (" + filter.spice + ") yielded 0 matches! Relaxing spice filter.");
            }
        } else {
            Log.d(TAG, "Step 4 - Spice Filter skipped.");
        }

        // Preference Filter 5: Categories
        if (filter.categories != null && !filter.categories.isEmpty()) {
            List<Dish> catFiltered = new ArrayList<>();
            for (Dish d : currentList) {
                if (d.category != null) {
                    for (String cat : filter.categories) {
                        if (d.category.equalsIgnoreCase(cat.trim())) {
                            catFiltered.add(d);
                            break;
                        }
                    }
                }
            }
            if (!catFiltered.isEmpty()) {
                currentList = catFiltered;
                Log.d(TAG, "Step 5 - After Category Filter (" + filter.categories + "): " + currentList.size());
            } else {
                Log.d(TAG, "Step 5 - Category Filter (" + filter.categories + ") yielded 0 matches! Relaxing category filter.");
            }
        } else {
            Log.d(TAG, "Step 5 - Category Filter skipped.");
        }

        if (currentList.isEmpty()) {
            Log.d(TAG, "Filter cascade resulted in 0 dishes.");
            return new ArrayList<>();
        }

        // Rank Candidates
        final List<String> keywords = filter.keywords;
        currentList.sort((d1, d2) -> {
            int kwMatch1 = countKeywordMatches(d1, keywords);
            int kwMatch2 = countKeywordMatches(d2, keywords);
            if (kwMatch1 != kwMatch2) {
                return Integer.compare(kwMatch2, kwMatch1);
            }

            Integer p1 = (cachedPopularityMap != null && d1.id != null) ? cachedPopularityMap.get(d1.id) : null;
            Integer p2 = (cachedPopularityMap != null && d2.id != null) ? cachedPopularityMap.get(d2.id) : null;
            int pop1 = p1 != null ? p1 : 0;
            int pop2 = p2 != null ? p2 : 0;
            if (pop1 != pop2) {
                return Integer.compare(pop2, pop1);
            }

            return Double.compare(d1.price, d2.price);
        });

        // If keywords were specified (e.g. "sushi"), but 0 dishes matched any keyword:
        if (filter.keywords != null && !filter.keywords.isEmpty()) {
            boolean hasKeywordMatch = false;
            for (Dish d : currentList) {
                if (countKeywordMatches(d, filter.keywords) > 0) {
                    hasKeywordMatch = true;
                    break;
                }
            }
            if (!hasKeywordMatch) {
                Log.d(TAG, "Keywords were provided " + filter.keywords + " but 0 candidate dishes matched. Returning empty list.");
                return new ArrayList<>();
            }
        }

        // Selection: Multi-person vs Single
        List<Dish> chosen = new ArrayList<>();
        if (filter.people != null && filter.people >= 2) {
            Set<String> usedCategories = new HashSet<>();
            double maxBudget = filter.maxPrice != null ? filter.maxPrice * 1.0 : Double.MAX_VALUE;
            double currentTotal = 0;

            for (Dish d : currentList) {
                String cat = d.category != null ? d.category.toLowerCase() : "";
                if (!usedCategories.contains(cat) && (currentTotal + d.price <= maxBudget)) {
                    chosen.add(d);
                    usedCategories.add(cat);
                    currentTotal += d.price;
                    if (chosen.size() >= 3) break;
                }
            }

            if (chosen.isEmpty()) {
                for (Dish d : currentList) {
                    if (currentTotal + d.price <= maxBudget || chosen.isEmpty()) {
                        chosen.add(d);
                        currentTotal += d.price;
                        if (chosen.size() >= 3) break;
                    }
                }
            }
        } else {
            double maxBudget = filter.maxPrice != null ? filter.maxPrice : Double.MAX_VALUE;
            double currentTotal = 0;
            for (Dish d : currentList) {
                if (currentTotal + d.price <= maxBudget || chosen.isEmpty()) {
                    chosen.add(d);
                    currentTotal += d.price;
                    if (chosen.size() >= 3) break;
                }
            }
        }

        List<String> chosenNames = new ArrayList<>();
        for (Dish d : chosen) {
            chosenNames.add(d.name + " (Rs " + (int) d.price + ")");
        }
        Log.d(TAG, "Final Chosen Dishes: " + chosenNames);

        return chosen;
    }

    private int countKeywordMatches(Dish dish, List<String> keywords) {
        if (dish == null || keywords == null || keywords.isEmpty()) return 0;
        int count = 0;

        String name = dish.name != null ? dish.name.toLowerCase() : "";
        String desc = dish.description != null ? dish.description.toLowerCase() : "";
        String cat = dish.category != null ? dish.category.toLowerCase() : "";

        for (String kw : keywords) {
            if (kw == null || kw.trim().isEmpty()) continue;
            String k = kw.trim().toLowerCase();

            // Synonym / Category expansions for Roman Urdu / English
            if ((k.equals("sweet") || k.equals("metha") || k.equals("meetha")) && (cat.contains("dessert") || cat.contains("drink"))) {
                count++;
                continue;
            }

            boolean match = name.contains(k) || desc.contains(k) || cat.contains(k);
            if (!match && dish.tags != null) {
                for (String t : dish.tags) {
                    if (t != null && t.toLowerCase().contains(k)) {
                        match = true;
                        break;
                    }
                }
            }
            if (match) count++;
        }
        return count;
    }

    private void generateReplyText(String userMessage, IntentFilter filter, List<Dish> chosenDishes, ChatCallback callback) {
        String lang = filter != null && filter.language != null && filter.language.equalsIgnoreCase("roman_urdu")
                ? "Roman Urdu" : "English";

        if (filter != null && filter.intent != null && (filter.intent.equalsIgnoreCase("greeting") || filter.intent.equalsIgnoreCase("other"))) {
            String greetingPrompt = "You are a friendly waiter named Sami at Spice Garden. Customer message: '" + userMessage
                    + "'. Write a short, polite reply in " + lang + " under 25 words with a welcoming greeting or answer without recommending any dishes.";

            geminiClient.generate(greetingPrompt, false, 0.6, new GeminiClient.Callback() {
                @Override
                public void onSuccess(String result) {
                    if (callback != null) callback.onResponse(result.trim(), new ArrayList<>());
                }

                @Override
                public void onError(String error) {
                    String fallback = lang.equalsIgnoreCase("Roman Urdu")
                            ? "Assalam-o-Alaikum! Main Sami hoon, aap ka AI Waiter. Main aap ki kya madad kar sakta hoon?"
                            : "Hello! I am Sami, your AI Waiter. How can I help you today?";
                    if (callback != null) callback.onResponse(fallback, new ArrayList<>());
                }
            });
            return;
        }

        // Recommend Intent
        if (chosenDishes == null || chosenDishes.isEmpty()) {
            String emptyPrompt = "You are a friendly waiter named Sami at Spice Garden. Customer says: '" + userMessage
                    + "'. Say politely in " + lang + " under 30 words that no dishes match their specific filters on our menu and suggest adjusting their budget or preferences (do not mention dish names).";

            geminiClient.generate(emptyPrompt, false, 0.6, new GeminiClient.Callback() {
                @Override
                public void onSuccess(String result) {
                    if (callback != null) callback.onResponse(result.trim(), new ArrayList<>());
                }

                @Override
                public void onError(String error) {
                    String fallback = lang.equalsIgnoreCase("Roman Urdu")
                            ? "Maaf kijiyega, aap ki specific preferences ya budget ke mutabiq koi dish nahi mili. Baraye meharbani budget ya taste preferences change karke dekhein!"
                            : "Sorry, no dishes match your specific criteria. Please try adjusting your budget or preferences!";
                    if (callback != null) callback.onResponse(fallback, new ArrayList<>());
                }
            });
        } else {
            StringBuilder chosenStr = new StringBuilder();
            for (Dish d : chosenDishes) {
                chosenStr.append(d.name)
                        .append(" (Rs ").append((int) d.price)
                        .append(", Spice: ").append(d.spiceLevel >= 2 ? "Hot" : "Mild")
                        .append(", ").append(d.isVeg ? "Veg" : "Non-Veg")
                        .append("); ");
            }

            String recPrompt = "You are a friendly waiter named Sami at Spice Garden. Write a reply in " + lang
                    + " under 35 words recommending exactly these dishes and nothing else: " + chosenStr.toString()
                    + ". Mention prices in Rs. Do not mention any dish that is not in the list.";

            geminiClient.generate(recPrompt, false, 0.6, new GeminiClient.Callback() {
                @Override
                public void onSuccess(String result) {
                    if (callback != null) callback.onResponse(result.trim(), chosenDishes);
                }

                @Override
                public void onError(String error) {
                    Log.w(TAG, "Step 3 Gemini reply generation error (" + error + "), using template reply fallback.");
                    String templateReply = lang.equalsIgnoreCase("Roman Urdu")
                            ? "Ye dekhiye, aap ke liye behtareen suggestions:"
                            : "Here are my top suggestions for you:";
                    if (callback != null) callback.onResponse(templateReply, chosenDishes);
                }
            });
        }
    }
}
package com.arslan.dinesmart.repository;

import android.util.Log;

import com.arslan.dinesmart.model.ChatQuery;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.util.GeminiClient;
import com.arslan.dinesmart.util.QueryParser;
import com.arslan.dinesmart.util.RecommendationEngine;
import com.arslan.dinesmart.util.ReplyBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
        Log.d(TAG, "Raw User Message: " + userMessage);

        // Always run Local QueryParser FIRST
        ChatQuery localQuery = QueryParser.parse(userMessage);

        String categoriesListStr = cachedCategories != null ? cachedCategories.toString() : "[]";

        String nluPrompt = "You convert a restaurant customer's message into a JSON query. The customer writes English or Roman Urdu. Menu categories: "
                + categoriesListStr
                + ". Use only these categories. Do not invent dishes. Rules: prices are in Rs; 'under/below/less than/X se kam/X tak/X ke andar/budget X' -> maxPrice; 'for two/2 log/do log' -> people; if the customer gives one total for several people set budgetIsTotal=true; 'meetha/sweet' -> Desserts; 'thanda/cold/drink/pani/juice' -> Drinks; 'teekha/spicy/masaledar' -> spice HOT; 'mild/kam mirch/not spicy' -> MILD; 'no X / bina X / X nahi' -> exclude; named foods or ingredients go to include; 'cheapest/sasta' -> sortBy CHEAPEST; 'popular/best/special' -> intent POPULAR; questions about restaurant name, timing, payment, order status, who the bot is -> INFO with infoTopic; greetings -> GREETING; chit-chat or unrelated questions -> OTHER. If the message mentions food, hunger, price, taste or asks for suggestions -> RECOMMEND. Language is UR only if the message has Roman Urdu words, otherwise EN.\n\n"
                + "Examples:\n"
                + "- \"Something under 500\" -> {\"intent\":\"RECOMMEND\", \"maxPrice\":500, \"language\":\"EN\"}\n"
                + "- \"1000 sa kam ma kuch batao\" -> {\"intent\":\"RECOMMEND\", \"maxPrice\":1000, \"language\":\"UR\"}\n"
                + "- \"My budget is 300\" -> {\"intent\":\"RECOMMEND\", \"maxPrice\":300, \"language\":\"EN\"}\n"
                + "- \"spicy but vegetarian under 700\" -> {\"intent\":\"RECOMMEND\", \"vegOnly\":true, \"spice\":\"HOT\", \"maxPrice\":700, \"language\":\"EN\"}\n"
                + "- \"kuch meetha batao\" -> {\"intent\":\"RECOMMEND\", \"categories\":[\"Desserts\"], \"include\":[\"sweet\"], \"language\":\"UR\"}\n"
                + "- \"for two people total under 2000\" -> {\"intent\":\"RECOMMEND\", \"people\":2, \"maxPrice\":2000, \"budgetIsTotal\":true, \"language\":\"EN\"}\n"
                + "- \"no chicken please\" -> {\"intent\":\"RECOMMEND\", \"exclude\":[\"chicken\"], \"language\":\"EN\"}\n"
                + "- \"mild chicken dish\" -> {\"intent\":\"RECOMMEND\", \"spice\":\"MILD\", \"include\":[\"chicken\"], \"language\":\"EN\"}\n"
                + "- \"cheapest thing you have\" -> {\"intent\":\"RECOMMEND\", \"sortBy\":\"CHEAPEST\", \"language\":\"EN\"}\n"
                + "- \"what is your most popular dish\" -> {\"intent\":\"POPULAR\", \"language\":\"EN\"}\n"
                + "- \"mujhe bhook lagi hai\" -> {\"intent\":\"RECOMMEND\", \"language\":\"UR\"}\n"
                + "- \"do you have sushi\" -> {\"intent\":\"RECOMMEND\", \"include\":[\"sushi\"], \"language\":\"EN\"}\n"
                + "- \"Your restaurant name\" -> {\"intent\":\"INFO\", \"infoTopic\":\"NAME\", \"language\":\"EN\"}\n"
                + "- \"what time do you close\" -> {\"intent\":\"INFO\", \"infoTopic\":\"HOURS\", \"language\":\"EN\"}\n"
                + "- \"tum kon ho\" -> {\"intent\":\"INFO\", \"infoTopic\":\"WHO_ARE_YOU\", \"language\":\"UR\"}\n"
                + "- \"hello\" -> {\"intent\":\"GREETING\", \"language\":\"EN\"}\n"
                + "- \"tell me a joke\" -> {\"intent\":\"OTHER\", \"language\":\"EN\"}\n\n"
                + "Customer: " + userMessage;

        // Make ONE Gemini call (Step 1 - NLU Extraction, json=true, temperature=0.1)
        geminiClient.generate(nluPrompt, true, 0.1, new GeminiClient.Callback() {
            @Override
            public void onSuccess(String rawJson) {
                Log.d(TAG, "Gemini Query JSON: " + rawJson);

                ChatQuery geminiQuery = parseGeminiQuery(rawJson);
                ChatQuery mergedQuery = mergeQueries(localQuery, geminiQuery);

                processAndReply(userMessage, mergedQuery, callback);
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Gemini NLU Step 1 call error (" + error + "). Proceeding silently with local QueryParser filters.");
                Log.d(TAG, "Merged Query JSON (Local Parser Only): " + gson.toJson(localQuery));

                processAndReply(userMessage, localQuery, callback);
            }
        });
    }

    private ChatQuery parseGeminiQuery(String rawJson) {
        try {
            String clean = rawJson.trim();
            if (clean.startsWith("```json")) clean = clean.substring(7);
            else if (clean.startsWith("```")) clean = clean.substring(3);
            if (clean.endsWith("```")) clean = clean.substring(0, clean.length() - 3);
            clean = clean.trim();

            ChatQuery query = gson.fromJson(clean, ChatQuery.class);
            if (query != null) return query;
        } catch (Exception e) {
            Log.w(TAG, "Error parsing Gemini NLU query JSON: " + e.getMessage());
        }
        return new ChatQuery();
    }

    private ChatQuery mergeQueries(ChatQuery local, ChatQuery geminiIn) {
        ChatQuery merged = new ChatQuery();
        ChatQuery gemini = geminiIn != null ? geminiIn : new ChatQuery();

        // Local parser rules ALWAYS WIN for numbers (maxPrice, minPrice, people) and boolean safety filters (vegOnly, exclude)!
        merged.maxPrice = local.maxPrice != null ? local.maxPrice : gemini.maxPrice;
        merged.minPrice = local.minPrice != null ? local.minPrice : gemini.minPrice;
        merged.budgetIsTotal = local.budgetIsTotal || gemini.budgetIsTotal;
        merged.vegOnly = local.vegOnly || gemini.vegOnly;
        merged.spice = (local.spice != null && !"NONE".equalsIgnoreCase(local.spice)) ? local.spice : (gemini.spice != null ? gemini.spice : "NONE");

        // Exclude: merge local and gemini excludes
        Set<String> exSet = new HashSet<>();
        if (local.exclude != null) exSet.addAll(local.exclude);
        if (gemini.exclude != null) exSet.addAll(gemini.exclude);
        merged.exclude = new ArrayList<>(exSet);

        // Include: merge local and gemini includes, filtering out any grammar/stop words
        Set<String> incSet = new HashSet<>();
        if (local.include != null) incSet.addAll(local.include);
        if (gemini.include != null) incSet.addAll(gemini.include);

        Set<String> stopWords = new HashSet<>(Arrays.asList(
                "kam", "ma", "sa", "se", "tak", "andar", "under", "below", "budget", "price",
                "batao", "bataoo", "chahiye", "mein", "me", "kuch", "good", "best", "for",
                "total", "is", "of", "the", "and", "with", "without", "or", "something", "anything"
        ));

        List<String> cleanInc = new ArrayList<>();
        for (String inc : incSet) {
            if (inc != null && !inc.trim().isEmpty() && !stopWords.contains(inc.toLowerCase().trim())) {
                cleanInc.add(inc);
            }
        }
        merged.include = cleanInc;

        // Categories: prefer local if present, else gemini
        if (local.categories != null && !local.categories.isEmpty()) {
            merged.categories = new ArrayList<>(local.categories);
        } else if (gemini.categories != null) {
            merged.categories = new ArrayList<>(gemini.categories);
        }

        merged.people = local.people != null ? local.people : gemini.people;

        if (local.sortBy != null && !"NONE".equalsIgnoreCase(local.sortBy)) {
            merged.sortBy = local.sortBy;
        } else {
            merged.sortBy = gemini.sortBy != null ? gemini.sortBy : "NONE";
        }

        merged.language = local.language != null ? local.language : (gemini.language != null ? gemini.language : "EN");

        // Intent: if local is GREETING, GREETING wins!
        if ("GREETING".equalsIgnoreCase(local.intent)) {
            merged.intent = "GREETING";
        } else if (gemini.intent != null && !gemini.intent.trim().isEmpty()) {
            merged.intent = gemini.intent.toUpperCase();
        } else {
            merged.intent = "RECOMMEND";
        }

        if (local.infoTopic != null && !"UNKNOWN".equalsIgnoreCase(local.infoTopic)) {
            merged.intent = "INFO";
            merged.infoTopic = local.infoTopic;
        } else if (gemini.infoTopic != null && !"UNKNOWN".equalsIgnoreCase(gemini.infoTopic)) {
            merged.infoTopic = gemini.infoTopic;
        }

        return merged;
    }

    private void processAndReply(String userMessage, ChatQuery query, ChatCallback callback) {
        Log.d(TAG, "Merged Query JSON: " + gson.toJson(query));

        List<Dish> availableList = cachedAvailableMenu != null ? new ArrayList<>(cachedAvailableMenu.values()) : new ArrayList<>();
        RecommendationEngine.Result engineResult = RecommendationEngine.process(availableList, query, cachedPopularityMap);

        Log.d(TAG, "Engine Status: " + engineResult.status + ", Returned Dishes Count: " + (engineResult.dishes != null ? engineResult.dishes.size() : 0));

        List<String> chosenNames = new ArrayList<>();
        if (engineResult.dishes != null) {
            for (Dish d : engineResult.dishes) {
                chosenNames.add(d.name + " (Rs " + (int) d.price + ")");
            }
        }
        Log.d(TAG, "Final Chosen Dishes: " + chosenNames);

        String replyText = ReplyBuilder.buildReply(query, engineResult);

        // Requirement 9: Save message to Firestore collection "chat_unmatched" if intent/status is OTHER or NO_MATCH
        if ("OTHER".equalsIgnoreCase(query.intent) || "NO_MATCH".equalsIgnoreCase(engineResult.status)) {
            saveUnmatchedMessage(userMessage);
        }

        List<Dish> returnedDishes = ("GREETING".equalsIgnoreCase(query.intent) || "INFO".equalsIgnoreCase(query.intent) || "OTHER".equalsIgnoreCase(query.intent))
                ? Collections.emptyList()
                : (engineResult.dishes != null ? engineResult.dishes : Collections.emptyList());

        if (callback != null) {
            callback.onResponse(replyText, returnedDishes);
        }
    }

    private void saveUnmatchedMessage(String message) {
        try {
            Map<String, Object> map = new HashMap<>();
            map.put("message", message);
            map.put("createdAt", Timestamp.now());
            db.collection("chat_unmatched").add(map)
                    .addOnSuccessListener(ref -> Log.d(TAG, "Saved unmatched message to chat_unmatched: " + message))
                    .addOnFailureListener(e -> Log.w(TAG, "Failed to save unmatched message: " + e.getMessage()));
        } catch (Exception e) {
            Log.w(TAG, "Error saving unmatched message: " + e.getMessage());
        }
    }
}
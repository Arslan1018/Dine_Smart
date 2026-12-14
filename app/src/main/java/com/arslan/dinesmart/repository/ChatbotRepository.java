package com.arslan.dinesmart.repository;

import android.content.Context;
import android.util.Log;

import com.arslan.dinesmart.model.ChatQuery;
import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.model.Order;
import com.arslan.dinesmart.model.OrderItem;
import com.arslan.dinesmart.util.ChatNlu;
import com.arslan.dinesmart.util.ItemResolver;
import com.arslan.dinesmart.util.QueryParser;
import com.arslan.dinesmart.util.RecommendationEngine;
import com.arslan.dinesmart.util.ReplyBuilder;
import com.arslan.dinesmart.util.RestaurantInfo;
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
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class ChatbotRepository {

    private static final String TAG = "DineSmart";
    private final FirebaseFirestore db;
    private final Gson gson;

    private Map<String, Dish> cachedAvailableMenu = null;
    private Map<String, Integer> cachedPopularityMap = null;

    public enum LastOffer {
        NONE, POPULAR, CATEGORY, BUDGET
    }

    private LastOffer lastOffer = LastOffer.NONE;
    private String lastLanguage = "EN";

    public interface ChatCallback {
        void onResponse(String reply, List<Dish> recommendedDishes);
        void onError(String error);
    }

    public ChatbotRepository() {
        this.db = FirebaseFirestore.getInstance();
        this.gson = new Gson();
    }

    public void sendMessage(Context context, String userMessage, List<String> conversationHistory, ChatCallback callback) {
        loadMenuAndPopularityIfNeeded(() -> {
            performOfflineNluRecommendation(context, userMessage, conversationHistory, callback);
        }, error -> {
            if (callback != null) callback.onError(error);
        });
    }

    public void sendMessage(String userMessage, List<String> conversationHistory, ChatCallback callback) {
        sendMessage(null, userMessage, conversationHistory, callback);
    }

    private void loadMenuAndPopularityIfNeeded(Runnable onDone, Consumer<String> onError) {
        if (cachedAvailableMenu != null && cachedPopularityMap != null) {
            if (onDone != null) onDone.run();
            return;
        }

        db.collection("menu").get()
                .addOnSuccessListener(querySnapshot -> {
                    Map<String, Dish> menuMap = new LinkedHashMap<>();
                    if (querySnapshot != null) {
                        for (QueryDocumentSnapshot doc : querySnapshot) {
                            try {
                                Dish dish = doc.toObject(Dish.class);
                                dish.id = doc.getId();
                                if (dish.available) {
                                    menuMap.put(dish.id, dish);
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing menu dish: " + e.getMessage());
                            }
                        }
                    }
                    cachedAvailableMenu = menuMap;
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

    private void performOfflineNluRecommendation(Context context, String userMessage, List<String> conversationHistory, ChatCallback callback) {
        String rawText = userMessage != null ? userMessage.trim() : "";
        String lower = rawText.toLowerCase(Locale.ROOT);
        String cleanedAlpha = lower.replaceAll("[^a-z\\s]", " ").replaceAll("\\s+", " ").trim();
        String[] tokens = cleanedAlpha.isEmpty() ? new String[0] : cleanedAlpha.split("\\s+");

        // Language Detection (English default, Strong Urdu markers -> UR, Context Persistence)
        String detectedLang = QueryParser.detectLanguage(rawText, lastLanguage);
        lastLanguage = detectedLang;

        boolean isUr = "UR".equalsIgnoreCase(detectedLang);

        // Check Follow-up State (Affirmative / Negative / Closing)
        if (handleFollowupMessage(lower, isUr, callback)) {
            return;
        }

        // 1. Local QueryParser FIRST
        ChatQuery localQuery = QueryParser.parse(userMessage, cachedAvailableMenu, lastLanguage);

        // 2. Pre-process text for ChatNlu by removing price and people phrases
        String cleanedText = QueryParser.removePriceAndPeoplePhrases(userMessage);

        // 3. Offline TFLite ChatNlu Classifier & Facts Loader
        ChatNlu.NluResult nluResult = null;
        if (context != null) {
            RestaurantInfo.loadFacts(context);
            ChatNlu chatNlu = ChatNlu.getInstance(context);
            String textForNlu = cleanedText.trim().isEmpty() ? userMessage : cleanedText;
            nluResult = chatNlu.analyze(textForNlu);
        }

        // 4. Greeting Guard Evaluation
        boolean isGreetingGuardTriggered = false;
        if (nluResult != null && "GREETING".equalsIgnoreCase(nluResult.topIntent)) {
            if (!QueryParser.isGreetingByGuard(userMessage)) {
                isGreetingGuardTriggered = true;
                nluResult.topIntent = "RECOMMEND"; // Force non-greeting if any token is outside greeting vocab
            }
        }

        // 5. Construct & Merge into final ChatQuery
        ChatQuery finalQuery = buildFinalQuery(localQuery, nluResult, cleanedText, isGreetingGuardTriggered);
        finalQuery.language = lastLanguage;

        // 6. ItemResolver BEFORE final intent decision
        ItemResolver.ResolutionResult itemRes = ItemResolver.resolve(userMessage, finalQuery, cachedAvailableMenu);

        if (itemRes.isItemNotOnMenu && (itemRes.knownItemsFound == null || itemRes.knownItemsFound.isEmpty())) {
            finalQuery.intent = "RECOMMEND"; // Trigger recommendation pipeline for ITEM_NOT_ON_MENU
        }

        // 7. Process in RecommendationEngine
        List<Dish> availableList = cachedAvailableMenu != null ? new ArrayList<>(cachedAvailableMenu.values()) : new ArrayList<>();
        RecommendationEngine.Result engineResult = RecommendationEngine.process(availableList, finalQuery, cachedPopularityMap);

        if (itemRes.isItemNotOnMenu && (itemRes.knownItemsFound == null || itemRes.knownItemsFound.isEmpty())) {
            engineResult.status = "ITEM_NOT_ON_MENU";
            engineResult.dishes = Collections.emptyList();
            if (finalQuery.include == null || finalQuery.include.isEmpty()) {
                finalQuery.include = itemRes.unknownItems;
            }
        }

        // 8. Reply Building
        String replyText = ReplyBuilder.buildReply(finalQuery, engineResult, itemRes);

        // Update LastOffer State
        if ("ITEM_NOT_ON_MENU".equalsIgnoreCase(engineResult.status) || replyText.contains("popular dishes") || replyText.contains("popular menu items")) {
            lastOffer = LastOffer.POPULAR;
        } else {
            lastOffer = LastOffer.NONE;
        }

        // 9. Requirement 4 Logging
        List<String> returnedDishNames = new ArrayList<>();
        if (engineResult.dishes != null) {
            for (Dish d : engineResult.dishes) {
                returnedDishNames.add(d.name + " (Rs " + (int) d.price + ")");
            }
        }

        Log.d("DineSmart", "Raw Message: '" + userMessage + "'");
        Log.d("DineSmart", "Tokens: " + Arrays.toString(tokens));
        Log.d("DineSmart", "Detected Language: " + finalQuery.language);
        Log.d("DineSmart", "NLU Top Intent: " + (nluResult != null ? nluResult.topIntent : "NULL") + " (Conf: " + (nluResult != null ? nluResult.intentConfidence : 0.0f) + ")");
        Log.d("DineSmart", "Greeting Guard Triggered: " + isGreetingGuardTriggered);
        Log.d("DineSmart", "ItemResolver Unknown: " + itemRes.unknownItems + ", Known: " + itemRes.knownItemsFound + ", Status: " + itemRes.status);
        Log.d("DineSmart", "Final Intent/Status: " + finalQuery.intent + " / " + engineResult.status);
        Log.d("DineSmart", "Returned Dishes: " + returnedDishNames);

        // Requirement 7: Log unmatched message
        if ("OTHER".equalsIgnoreCase(finalQuery.intent) || "NO_MATCH".equalsIgnoreCase(engineResult.status)) {
            saveUnmatchedMessage(userMessage);
        }

        List<Dish> returnedDishes = ("GREETING".equalsIgnoreCase(finalQuery.intent) || "INFO".equalsIgnoreCase(finalQuery.intent) || "OTHER".equalsIgnoreCase(finalQuery.intent) || "ITEM_NOT_ON_MENU".equalsIgnoreCase(engineResult.status) && (itemRes.knownItemsFound == null || itemRes.knownItemsFound.isEmpty()))
                ? Collections.emptyList()
                : (engineResult.dishes != null ? engineResult.dishes : Collections.emptyList());

        if (callback != null) {
            callback.onResponse(replyText, returnedDishes);
        }
    }

    private boolean handleFollowupMessage(String lower, boolean isUr, ChatCallback callback) {
        String alphaOnly = lower.replaceAll("[^a-z]", "");

        // Negative check
        if (alphaOnly.equals("no") || alphaOnly.equals("nope") || lower.contains("nahi") || lower.contains("rehne do") || lower.contains("dont")) {
            lastOffer = LastOffer.NONE;
            String reply = isUr ? "Koi baat nahi! Jab bhi zarurat ho mujhe batayein." : "No problem! Let me know if you need anything else.";
            if (callback != null) callback.onResponse(reply, Collections.emptyList());
            return true;
        }

        // Affirmative check with active lastOffer
        boolean isAffirmative = alphaOnly.equals("ok") || alphaOnly.equals("okay") || alphaOnly.equals("yes") || alphaOnly.equals("yeah")
                || alphaOnly.equals("yep") || alphaOnly.equals("sure") || lower.contains("haan") || lower.contains("han")
                || lower.contains("show me") || lower.contains("dikhao") || lower.contains("theek hai") || lower.contains("zaroor");

        if (isAffirmative && lastOffer == LastOffer.POPULAR) {
            lastOffer = LastOffer.NONE;
            ChatQuery popQuery = new ChatQuery();
            popQuery.intent = "POPULAR";
            popQuery.sortBy = "POPULAR";
            popQuery.language = lastLanguage;

            List<Dish> availableList = cachedAvailableMenu != null ? new ArrayList<>(cachedAvailableMenu.values()) : new ArrayList<>();
            RecommendationEngine.Result engineResult = RecommendationEngine.process(availableList, popQuery, cachedPopularityMap);

            String reply = isUr ? "Ye dekhiye, Spice Garden ki sab se popular dishes:" : "Here are our most popular dishes for you:";
            if (callback != null) callback.onResponse(reply, engineResult.dishes);
            return true;
        }

        // Closing / Thanks without lastOffer
        if (lastOffer == LastOffer.NONE && (alphaOnly.equals("ok") || alphaOnly.equals("okay") || alphaOnly.equals("thanks") || alphaOnly.equals("thankyou") || lower.contains("shukriya"))) {
            String reply = isUr ? "Aap ka shukriya! Spice Garden me khana enjoy karein." : "You're welcome! Enjoy your meal at Spice Garden.";
            if (callback != null) callback.onResponse(reply, Collections.emptyList());
            return true;
        }

        return false;
    }

    private ChatQuery buildFinalQuery(ChatQuery local, ChatNlu.NluResult nlu, String cleanedText, boolean isGreetingGuardTriggered) {
        ChatQuery query = new ChatQuery();
        if (nlu == null) nlu = new ChatNlu.NluResult();

        float minConf = 0.5f;
        String topIntent = nlu.topIntent != null ? nlu.topIntent : "OTHER";
        float conf = nlu.intentConfidence;

        switch (topIntent) {
            case "GREETING":
                query.intent = isGreetingGuardTriggered ? "RECOMMEND" : "GREETING";
                break;
            case "RECOMMEND":
                query.intent = "RECOMMEND";
                break;
            case "POPULAR":
                query.intent = "POPULAR";
                query.sortBy = "POPULAR";
                break;
            case "INFO_NAME":
                query.intent = "INFO";
                query.infoTopic = "NAME";
                break;
            case "INFO_HOURS":
                query.intent = "INFO";
                query.infoTopic = "HOURS";
                break;
            case "INFO_PAYMENT":
                query.intent = "INFO";
                query.infoTopic = "PAYMENT";
                break;
            case "WHO_ARE_YOU":
                query.intent = "INFO";
                query.infoTopic = "WHO_ARE_YOU";
                break;
            case "OTHER":
            default:
                query.intent = "OTHER";
                break;
        }

        // Active attributes (prob >= threshold 0.5)
        Set<String> activeAttrs = nlu.activeAttrs != null ? nlu.activeAttrs : new HashSet<>();
        List<String> modelCats = new ArrayList<>();
        if (activeAttrs.contains("cat_burgers")) modelCats.add("Burgers");
        if (activeAttrs.contains("cat_pizza")) modelCats.add("Pizza");
        if (activeAttrs.contains("cat_desi")) modelCats.add("Desi");
        if (activeAttrs.contains("cat_sides")) modelCats.add("Sides");
        if (activeAttrs.contains("cat_drinks")) modelCats.add("Drinks");
        if (activeAttrs.contains("cat_desserts")) modelCats.add("Desserts");

        query.categories = modelCats;

        if (activeAttrs.contains("spice_hot")) query.spice = "HOT";
        else if (activeAttrs.contains("spice_mild")) query.spice = "MILD";

        if (activeAttrs.contains("veg")) query.vegOnly = true;
        if (activeAttrs.contains("cheapest")) query.sortBy = "CHEAPEST";

        // Local QueryParser rules ALWAYS WIN for numbers (maxPrice, minPrice, people) and boolean safety filters (vegOnly, exclude)
        if (local.maxPrice != null) query.maxPrice = local.maxPrice;
        if (local.minPrice != null) query.minPrice = local.minPrice;
        if (local.budgetIsTotal) query.budgetIsTotal = true;
        if (local.vegOnly) query.vegOnly = true;
        if (local.people != null) query.people = local.people;

        if (local.exclude != null && !local.exclude.isEmpty()) {
            query.exclude = new ArrayList<>(local.exclude);
        }

        if (local.spice != null && !"NONE".equalsIgnoreCase(local.spice)) {
            query.spice = local.spice;
        }

        if (local.categories != null && !local.categories.isEmpty()) {
            query.categories = new ArrayList<>(local.categories);
        }

        if (local.include != null && !local.include.isEmpty()) {
            query.include = new ArrayList<>(local.include);
        }

        if (local.sortBy != null && !"NONE".equalsIgnoreCase(local.sortBy)) {
            query.sortBy = local.sortBy;
        }

        if (local.language != null) {
            query.language = local.language;
        }

        // Rule Override: If parser found a price, a category, or a food word, AND top intent is OTHER or conf < 0.5, force RECOMMEND!
        boolean parserFoundSignal = (local.maxPrice != null || local.minPrice != null || (local.categories != null && !local.categories.isEmpty()) || (local.include != null && !local.include.isEmpty()));
        if (parserFoundSignal && ("OTHER".equalsIgnoreCase(query.intent) || conf < minConf)) {
            query.intent = "RECOMMEND";
        }

        // If confidence is below min_intent_conf and nothing found by parser, treat as OTHER
        if (conf < minConf && !parserFoundSignal && !"GREETING".equalsIgnoreCase(local.intent) && !"INFO".equalsIgnoreCase(local.intent)) {
            query.intent = "OTHER";
        }

        // Pure Local GREETING or INFO override
        if ("GREETING".equalsIgnoreCase(local.intent)) {
            query.intent = "GREETING";
        } else if ("INFO".equalsIgnoreCase(local.intent)) {
            query.intent = "INFO";
            query.infoTopic = local.infoTopic;
        }

        return query;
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
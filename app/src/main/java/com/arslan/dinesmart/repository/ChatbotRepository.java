package com.arslan.dinesmart.repository;

import android.util.Log;

import com.arslan.dinesmart.model.Dish;
import com.arslan.dinesmart.util.GeminiClient;
import com.arslan.dinesmart.util.Session;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatbotRepository {

    private static final String TAG = "DineSmart";
    private final FirebaseFirestore db;
    private final GeminiClient geminiClient;
    private final Gson gson;

    private Map<String, Dish> cachedAvailableMenu = null;

    public interface MenuCallback {
        void onMenuLoaded(Map<String, Dish> menu);
        void onError(String error);
    }

    public interface ChatCallback {
        void onResponse(String reply, List<Dish> recommendedDishes);
        void onError(String error);
    }

    public static class BotJsonResponse {
        public String reply;
        public List<String> dishIds;
    }

    public ChatbotRepository() {
        this.db = FirebaseFirestore.getInstance();
        this.geminiClient = GeminiClient.getInstance();
        this.gson = new Gson();
    }

    public void loadMenuIfNeeded(MenuCallback callback) {
        if (cachedAvailableMenu != null) {
            if (callback != null) callback.onMenuLoaded(cachedAvailableMenu);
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
                    if (callback != null) callback.onMenuLoaded(cachedAvailableMenu);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to load menu for chatbot: " + e.getMessage());
                    if (callback != null) callback.onError("Failed to load menu: " + e.getMessage());
                });
    }

    public void sendMessage(String userMessage, List<String> conversationHistory, ChatCallback callback) {
        loadMenuIfNeeded(new MenuCallback() {
            @Override
            public void onMenuLoaded(Map<String, Dish> menuMap) {
                String compactMenuJson = buildCompactMenuJson(menuMap);
                int tableNum = Session.getInstance().tableNumber;
                String tableStr = tableNum > 0 ? String.valueOf(tableNum) : "Walk-in";

                StringBuilder historyBuilder = new StringBuilder();
                if (conversationHistory != null && !conversationHistory.isEmpty()) {
                    int start = Math.max(0, conversationHistory.size() - 4);
                    for (int i = start; i < conversationHistory.size(); i++) {
                        historyBuilder.append(conversationHistory.get(i)).append(" | ");
                    }
                }
                String historyStr = historyBuilder.length() > 0 ? historyBuilder.toString() : "None";

                String prompt = "You are a friendly waiter at Spice Garden restaurant. Recommend ONLY dishes from this menu: "
                        + compactMenuJson + ". Customer table: " + tableStr
                        + ". Conversation so far: " + historyStr
                        + ". Customer says: " + userMessage
                        + ". Rules: understand English and Roman Urdu and reply in the customer's language; "
                        + "respect budget, spice level and vegetarian requests; "
                        + "CRITICAL: If the customer asks if an item or cuisine NOT on the menu is available (e.g. sushi, fish, ice cream, pasta, steak, Chinese), reply politely 'No, we don't serve [item]. We specialize in Desi, Burgers, Pizza, Sides, and Drinks' AND return an empty dishIds array []; "
                        + "DO NOT recommend unrelated dishes when the user asks for unavailable items; "
                        + "for 'for two people' suggest 2 to 3 dishes from the menu; "
                        + "never invent dishes or prices; keep the reply under 35 words. "
                        + "Reply ONLY as JSON: {\"reply\":\"...\",\"dishIds\":[\"id1\",\"id2\"]}";

                geminiClient.generate(prompt, true, new GeminiClient.Callback() {
                    @Override
                    public void onSuccess(String rawResult) {
                        processGeminiResponse(rawResult, userMessage, menuMap, callback);
                    }

                    @Override
                    public void onError(String error) {
                        Log.w(TAG, "Gemini API call failed (" + error + "), providing smart local menu recommendation.");
                        generateLocalFallback(userMessage, menuMap, callback);
                    }
                });
            }

            @Override
            public void onError(String error) {
                if (callback != null) callback.onError(error);
            }
        });
    }

    private String buildCompactMenuJson(Map<String, Dish> menuMap) {
        JsonArray array = new JsonArray();
        for (Dish dish : menuMap.values()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("id", dish.id != null ? dish.id : "");
            obj.addProperty("name", dish.name != null ? dish.name : "");
            obj.addProperty("price", dish.price);
            obj.addProperty("category", dish.category != null ? dish.category : "");
            obj.addProperty("spiceLevel", dish.spiceLevel);
            obj.addProperty("isVeg", dish.isVeg);
            JsonArray tagsArr = new JsonArray();
            if (dish.tags != null) {
                for (String t : dish.tags) {
                    tagsArr.add(t);
                }
            }
            obj.add("tags", tagsArr);
            array.add(obj);
        }
        return gson.toJson(array);
    }

    private void processGeminiResponse(String rawResult, String userMessage, Map<String, Dish> menuMap, ChatCallback callback) {
        String replyText = rawResult;
        List<Dish> recommendedDishes = new ArrayList<>();

        try {
            // Clean potential markdown wrappers if model returned ```json ... ```
            String cleanJson = rawResult.trim();
            if (cleanJson.startsWith("```json")) {
                cleanJson = cleanJson.substring(7);
            } else if (cleanJson.startsWith("```")) {
                cleanJson = cleanJson.substring(3);
            }
            if (cleanJson.endsWith("```")) {
                cleanJson = cleanJson.substring(0, cleanJson.length() - 3);
            }
            cleanJson = cleanJson.trim();

            BotJsonResponse botResponse = gson.fromJson(cleanJson, BotJsonResponse.class);
            if (botResponse != null && botResponse.reply != null && !botResponse.reply.trim().isEmpty()) {
                replyText = botResponse.reply.trim();

                if (botResponse.dishIds != null) {
                    for (String dishId : botResponse.dishIds) {
                        if (dishId != null && menuMap.containsKey(dishId)) {
                            Dish dish = menuMap.get(dishId);
                            if (dish != null && !recommendedDishes.contains(dish)) {
                                recommendedDishes.add(dish);
                            }
                        }
                        if (recommendedDishes.size() >= 3) break;
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse JSON response from Gemini, using raw text: " + e.getMessage());
            // Raw text fallback as plain reply with no recommended dishes
            replyText = rawResult;
            recommendedDishes.clear();
        }

        // Java Budget Filtering
        double extractedBudget = extractBudget(userMessage);
        if (extractedBudget > 0 && !recommendedDishes.isEmpty()) {
            recommendedDishes = applyBudgetFilter(recommendedDishes, extractedBudget);
        }

        if (callback != null) {
            callback.onResponse(replyText, recommendedDishes);
        }
    }

    private double extractBudget(String userMessage) {
        if (userMessage == null) return -1;
        String lower = userMessage.toLowerCase();

        // Patterns like "under 1000", "below 1500", "1000 se kam", "budget 800", "less than 1200", "1000 tak"
        Pattern pattern = Pattern.compile("(?:under|below|less than|budget|se kam|tak)\\s*:?\\s*(\\d+)|(\\d+)\\s*(?:se kam|tak|rs|pkr|budget)");
        Matcher matcher = pattern.matcher(lower);
        if (matcher.find()) {
            String valStr = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            if (valStr != null) {
                try {
                    return Double.parseDouble(valStr);
                } catch (NumberFormatException ignored) {}
            }
        }
        return -1;
    }

    private List<Dish> applyBudgetFilter(List<Dish> dishes, double budget) {
        List<Dish> filtered = new ArrayList<>();
        double total = 0;

        for (Dish d : dishes) {
            // Remove single dishes exceeding budget
            if (d.price > budget) continue;

            // Keep within total budget limit
            if (total + d.price <= budget || filtered.isEmpty()) {
                filtered.add(d);
                total += d.price;
            }
        }
        return filtered;
    }

    private void generateLocalFallback(String userMessage, Map<String, Dish> menuMap, ChatCallback callback) {
        String lower = userMessage != null ? userMessage.toLowerCase() : "";
        double budget = extractBudget(userMessage);

        List<Dish> matches = new ArrayList<>();

        if (menuMap != null) {
            for (Dish d : menuMap.values()) {
                if (d == null || !d.available) continue;

                String dishName = d.name != null ? d.name.toLowerCase() : "";
                String category = d.category != null ? d.category.toLowerCase() : "";

                boolean matchCategory = (lower.contains("burger") && category.contains("burger"))
                        || (lower.contains("pizza") && category.contains("pizza"))
                        || ((lower.contains("desi") || lower.contains("biryani") || lower.contains("karahi") || lower.contains("handi")) && (category.contains("desi") || dishName.contains("biryani") || dishName.contains("karahi")))
                        || ((lower.contains("drink") || lower.contains("beverage") || lower.contains("lassi") || lower.contains("soda")) && category.contains("drink"))
                        || ((lower.contains("side") || lower.contains("fries") || lower.contains("naan")) && category.contains("side"));

                boolean matchVeg = (lower.contains("veg") || lower.contains("sabzi") || lower.contains("paneer") || lower.contains("daal")) && d.isVeg;
                boolean matchSpicy = (lower.contains("spicy") || lower.contains("mirch") || lower.contains("tez")) && d.spiceLevel >= 2;

                if (matchCategory || matchVeg || matchSpicy) {
                    matches.add(d);
                }
            }

            if (matches.isEmpty()) {
                matches.addAll(menuMap.values());
            }
        }

        if (budget > 0 && !matches.isEmpty()) {
            matches = applyBudgetFilter(matches, budget);
        }

        List<Dish> finalRecommendations = new ArrayList<>();
        for (Dish d : matches) {
            finalRecommendations.add(d);
            if (finalRecommendations.size() >= 3) break;
        }

        StringBuilder reply = new StringBuilder();
        if (finalRecommendations.isEmpty()) {
            reply.append("Aap ke budget ya preference ke mutabiq filhal koi dish nahi mili, lekin hmare top specials zaroor try karein!");
        } else if (budget > 0) {
            reply.append(String.format(Locale.US, "Rs %.0f ke budget me ye hmare top recommended dishes hain!", budget));
        } else if (lower.contains("two") || lower.contains("2")) {
            reply.append("2 logon ke liye ye hmare sab se popular combos hain!");
        } else {
            reply.append("Spice Garden ki ye top recommended dishes hain! Aap zaroor try karein.");
        }

        if (callback != null) {
            callback.onResponse(reply.toString(), finalRecommendations);
        }
    }
}
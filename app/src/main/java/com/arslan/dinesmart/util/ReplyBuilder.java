package com.arslan.dinesmart.util;

import com.arslan.dinesmart.model.ChatQuery;

import java.util.Random;

public class ReplyBuilder {

    private static final Random random = new Random();

    public static String buildReply(ChatQuery query, RecommendationEngine.Result result) {
        return buildReply(query, result, null);
    }

    public static String buildReply(ChatQuery query, RecommendationEngine.Result result, ItemResolver.ResolutionResult itemRes) {
        boolean isUr = query != null && ("UR".equalsIgnoreCase(query.language) || "roman_urdu".equalsIgnoreCase(query.language));

        if (query != null && "GREETING".equalsIgnoreCase(query.intent)) {
            return isUr ? getRandomString(
                    "Assalam-o-Alaikum! Main Sami hoon, aap ka AI Waiter. Aaj aap kya khana pasand karein ge?",
                    "Walaikum Assalam! Spice Garden me khush-amdeed. Main aap ki kya madad kar sakta hoon?",
                    "Assalam-o-Alaikum! Main Sami hoon. Aap menu, recommendations ya budget deals ke baare me pooch sakte hain!"
            ) : getRandomString(
                    "Hello! I am Sami, your AI Waiter at Spice Garden. How can I help you today?",
                    "Welcome to Spice Garden! Feel free to ask for menu recommendations, budget deals, or specials!",
                    "Hi there! What would you like to order today?"
            );
        }

        if (query != null && "INFO".equalsIgnoreCase(query.intent)) {
            return RestaurantInfo.getInfoAnswer(query.infoTopic, query.language);
        }

        if (query != null && "OTHER".equalsIgnoreCase(query.intent)) {
            return isUr
                    ? "Main Spice Garden ka AI Waiter hoon. Main aap ko menu recommendations, budget deals aur dish details batane me madad kar sakta hoon!"
                    : "I am the AI Waiter at Spice Garden. I can help you with menu recommendations, budget deals, and dish details!";
        }

        // Check Mixed Request (e.g. "sushi and pizza"): unknown item + known dishes returned
        if (itemRes != null && itemRes.unknownItems != null && !itemRes.unknownItems.isEmpty()
                && result != null && result.dishes != null && !result.dishes.isEmpty()) {
            String unk = itemRes.unknownItems.get(0);
            return isUr
                    ? "Maaf kijiye, hamare menu mein " + unk + " nahi hai. Lekin ye rahe aap ke liye options:"
                    : "Sorry, we don't have " + unk + " on our menu. But here are our recommended options:";
        }

        // Recommend / Popular intents
        String status = result != null ? result.status : "NO_MATCH";

        if ("ITEM_NOT_ON_MENU".equalsIgnoreCase(status)) {
            String item = (itemRes != null && itemRes.unknownItems != null && !itemRes.unknownItems.isEmpty())
                    ? itemRes.unknownItems.get(0)
                    : ((query != null && query.include != null && !query.include.isEmpty()) ? query.include.get(0) : "that item");

            return isUr ? getRandomString(
                    "Maaf kijiye, hamare menu mein " + item + " nahi hai. Kya aap hamari popular dishes dekhna chahenge?",
                    "Afsos, hmare menu me " + item + " available nahi hai. Kya main aap ko hmare top specials dikhaoon?",
                    "Maaf kijiyega, " + item + " hmare paas nahi hai. Kya aap hmare popular menu items dekhna chahenge?"
            ) : getRandomString(
                    "Sorry, we don't have " + item + " on our menu. Would you like to see our popular dishes?",
                    "Unfortunately, " + item + " is not available on our menu. Shall I show you our top recommended dishes?",
                    "We don't serve " + item + " at Spice Garden. Would you like to check out our specials instead?"
            );
        }

        if ("NOTHING_UNDER_BUDGET".equalsIgnoreCase(status)) {
            int budget = (query != null && query.maxPrice != null) ? query.maxPrice : 0;
            return isUr
                    ? "Rs " + budget + " se kam me koi dish nahi hai, lekin sab se kam price wali options ye hain:"
                    : "Nothing under Rs " + budget + ", but these are our cheapest options:";
        }

        if ("NO_MATCH".equalsIgnoreCase(status) || result == null || result.dishes == null || result.dishes.isEmpty()) {
            return isUr
                    ? "Maaf kijiyega, aap ki specific preferences ya budget ke mutabiq koi dish nahi mili. Baraye meharbani budget ya taste preferences change karke dekhein!"
                    : "Sorry, no dishes match your specific criteria. Please try adjusting your budget or preferences!";
        }

        // OK status with recommendations
        if (query != null && query.maxPrice != null) {
            int budget = query.maxPrice;
            return isUr ? getRandomString(
                    "Rs " + budget + " se kam ye options hain:",
                    "Aap ke Rs " + budget + " ke budget ke mutabiq ye top recommendations hain:",
                    "Ye dekhiye, Rs " + budget + " ke andar hmare best picks:"
            ) : getRandomString(
                    "Here are options under Rs " + budget + ":",
                    "Matching your Rs " + budget + " budget, here are our top recommendations:",
                    "Check out these top picks under Rs " + budget + ":"
            );
        }

        return isUr ? getRandomString(
                "Aap ke liye hmare menu se ye behtareen suggestions hain:",
                "Ye dekhiye, Spice Garden ki sab se popular aur zaiqedar dishes:",
                "Aap ki choice ke mutabiq ye top recommendations hain:"
        ) : getRandomString(
                "Here are my top suggestions for you:",
                "Check out these delicious recommendations from our menu:",
                "Here are the best choices matching your request:"
        );
    }

    private static String getRandomString(String... options) {
        if (options == null || options.length == 0) return "";
        return options[random.nextInt(options.length)];
    }
}
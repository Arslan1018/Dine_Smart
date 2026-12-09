package com.arslan.dinesmart.util;

import com.arslan.dinesmart.model.ChatQuery;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class QueryParser {

    public static ChatQuery parse(String userMessage) {
        ChatQuery query = new ChatQuery();
        if (userMessage == null || userMessage.trim().isEmpty()) {
            query.intent = "RECOMMEND";
            query.language = "EN";
            return query;
        }

        String raw = userMessage.trim();
        String lower = raw.toLowerCase();

        // 1. Language detection
        boolean isRomanUrdu = containsAnyWord(lower, "kuch", "batao", "bataoo", "sa", "ma", "kam", "chahiye", "mein", "me", "hai", "hain", "ko", "ka", "ke", "ki", "par", "parh", "wali", "wala", "do", "bhi", "yeh", "ye", "mera", "meri", "hum", "sab", "andar", "se", "tak", "tum", "kon", "kaun", "bhook", "lagi", "bina", "mithai", "mujh", "mujhe");
        query.language = isRomanUrdu ? "UR" : "EN";

        // 2. Greeting check - ONLY if message is purely a greeting and contains nothing else!
        if (isPureGreeting(lower)) {
            query.intent = "GREETING";
            return query;
        }

        // 3. Info Topic check
        String infoTopic = detectInfoTopic(lower);
        if (infoTopic != null) {
            query.intent = "INFO";
            query.infoTopic = infoTopic;
            return query;
        }

        // 4. Popular intent check
        if (containsAnyWord(lower, "most popular", "popular dish", "best dish", "sab se accha", "special dish") || lower.equals("popular") || lower.equals("best")) {
            query.intent = "POPULAR";
            query.sortBy = "POPULAR";
        } else {
            query.intent = "RECOMMEND";
        }

        // 5. maxPrice & minPrice extraction
        Double maxP = extractMaxPrice(lower);
        if (maxP != null) {
            query.maxPrice = (int) Math.round(maxP);
        }

        Double minP = extractMinPrice(lower);
        if (minP != null) {
            query.minPrice = (int) Math.round(minP);
        }

        // 6. budgetIsTotal check
        if (lower.contains("total") || lower.contains("sab ka") || lower.contains("dono ka") || lower.contains("teeno ka") || lower.contains("combine")) {
            query.budgetIsTotal = true;
        }

        // 7. vegOnly extraction
        if (containsAnyWord(lower, "veg", "vegetarian", "sabzi", "sabziyan") || lower.contains("bina gosht") || lower.contains("no meat")) {
            query.vegOnly = true;
        }

        // 8. Spice extraction
        if (containsAnyWord(lower, "spicy", "teekha", "tikha", "masaledar", "mirchi", "tez")) {
            query.spice = "HOT";
        } else if (containsAnyWord(lower, "mild") || lower.contains("kam mirch") || lower.contains("not spicy") || lower.contains("no spice")) {
            query.spice = "MILD";
        }

        // 9. Categories extraction
        List<String> cats = new ArrayList<>();
        if (containsAnyWord(lower, "meetha", "metha", "sweet", "dessert", "desserts", "mithai")) {
            cats.add("Desserts");
        }
        if (containsAnyWord(lower, "thanda", "drink", "drinks", "pani", "juice", "lassi", "soda", "beverage", "beverages") || lower.contains("cold drink")) {
            cats.add("Drinks");
        }
        if (containsAnyWord(lower, "burger", "burgers", "zinger", "patty")) {
            cats.add("Burgers");
        }
        if (containsAnyWord(lower, "pizza", "pizzas", "cheesy")) {
            cats.add("Pizza");
        }
        if (containsAnyWord(lower, "desi", "biryani", "karahi", "handi", "salan", "roti", "naan", "daal", "paneer")) {
            cats.add("Desi");
        }
        if (containsAnyWord(lower, "fries", "sides", "side", "wings", "chips")) {
            cats.add("Sides");
        }
        query.categories = cats;

        // 10. Exclude extraction (e.g. "no chicken", "bina gosht")
        List<String> excludes = extractExcludes(lower);
        query.exclude = excludes;

        // 11. Keywords/Include extraction
        List<String> kws = new ArrayList<>();
        String[] foodKeywords = {
                "chicken", "beef", "mutton", "rice", "cheese", "garlic",
                "butter", "pepperoni", "veggie", "spinach", "paneer", "biryani", "karahi",
                "sushi", "fish", "pasta", "steak", "chinese", "momo", "shawarma", "noodles",
                "fries", "naan", "lassi", "margaritta", "wings", "tikka", "margherita", "daal",
                "halwa", "kheer", "shake", "coffee", "roll", "kabab", "handi", "nihari", "bhaipuri", "ice cream"
        };
        for (String kw : foodKeywords) {
            if (lower.contains(kw) && !excludes.contains(kw)) {
                kws.add(kw);
            }
        }
        if (cats.contains("Desserts") && !kws.contains("sweet")) {
            kws.add("sweet");
        }
        query.include = kws;

        // 12. People count extraction
        Integer pCount = extractPeopleCount(lower);
        if (pCount != null) {
            query.people = pCount;
        }

        // 13. SortBy extraction
        if (containsAnyWord(lower, "cheapest", "sasta", "lowest price")) {
            query.sortBy = "CHEAPEST";
        } else if (containsAnyWord(lower, "popular", "best")) {
            query.sortBy = "POPULAR";
        }

        // Check OTHER intent (chit-chat or non-food questions like "tell me a joke", "asdfgh")
        if (query.maxPrice == null && query.categories.isEmpty() && query.include.isEmpty()
                && !query.vegOnly && query.people == null && !"HOT".equalsIgnoreCase(query.spice) && !"MILD".equalsIgnoreCase(query.spice)) {
            boolean hasFoodSignal = containsAnyWord(lower, "bhook", "khana", "food", "eat", "hungry", "order", "menu", "suggest", "recommend", "options", "something", "kuch", "item", "dishes");
            if (!hasFoodSignal && !"POPULAR".equals(query.intent)) {
                query.intent = "OTHER";
            }
        }

        return query;
    }

    private static boolean isPureGreeting(String lower) {
        String cleaned = lower.replaceAll("[^a-z\\s]", "").trim();
        return cleaned.equals("hello") || cleaned.equals("hi") || cleaned.equals("hey")
                || cleaned.equals("salam") || cleaned.equals("assalam o alaikum")
                || cleaned.equals("assalamu alaikum") || cleaned.equals("assalamoalaikum")
                || cleaned.equals("how are you") || cleaned.equals("good morning")
                || cleaned.equals("good evening") || cleaned.equals("good afternoon");
    }

    private static String detectInfoTopic(String lower) {
        if (lower.contains("restaurant name") || lower.contains("name of restaurant") || lower.contains("naam kya hai") || lower.equals("your name")) {
            return "NAME";
        }
        if (lower.contains("time") || lower.contains("hours") || lower.contains("timing") || lower.contains("open") || lower.contains("close") || lower.contains("kab tak")) {
            return "HOURS";
        }
        if (lower.contains("payment") || lower.contains("card") || lower.contains("cash") || lower.contains("pay")) {
            return "PAYMENT";
        }
        if (lower.contains("order status") || lower.contains("mera order") || lower.contains("order kahan")) {
            return "ORDER_STATUS";
        }
        if (lower.contains("who are you") || lower.contains("tum kon ho") || lower.contains("tu kaun") || lower.contains("who is sami")) {
            return "WHO_ARE_YOU";
        }
        return null;
    }

    private static Double extractMaxPrice(String lower) {
        Pattern[] patterns = new Pattern[]{
                Pattern.compile("(?:under|below|less than|within|upto|up to|max|maximum|budget)(?:\\s+(?:is|of))?\\s*:?\\s*(\\d+)"),
                Pattern.compile("(\\d+)\\s*(?:rs|rupees|pkr)?\\s*(?:se|sa|say)\\s*(?:kam|km|andar|tak)"),
                Pattern.compile("(\\d+)\\s*(?:ke\\s+)?(?:andar|tak|ma|mein|me)"),
                Pattern.compile("(?:rs|pkr)\\.?\\s*(\\d+)"),
                Pattern.compile("(\\d+)\\s*(?:rs|rupees|pkr)")
        };

        for (Pattern p : patterns) {
            Matcher m = p.matcher(lower);
            if (m.find()) {
                try {
                    String val = m.group(1);
                    if (val != null) return Double.parseDouble(val);
                } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private static Double extractMinPrice(String lower) {
        Pattern p = Pattern.compile("(?:above|more than|min|minimum|over)\\s*:?\\s*(\\d+)");
        Matcher m = p.matcher(lower);
        if (m.find()) {
            try {
                String val = m.group(1);
                if (val != null) return Double.parseDouble(val);
            } catch (Exception ignored) {}
        }
        return null;
    }

    private static List<String> extractExcludes(String lower) {
        List<String> excludes = new ArrayList<>();
        Pattern[] patterns = new Pattern[]{
                Pattern.compile("(?:no|without|bina)\\s+([a-z]+)"),
                Pattern.compile("([a-z]+)\\s+nahi")
        };

        for (Pattern p : patterns) {
            Matcher m = p.matcher(lower);
            while (m.find()) {
                String item = m.group(1);
                if (item != null && !item.equals("meat") && !item.equals("gosht")) {
                    excludes.add(item);
                }
            }
        }
        return excludes;
    }

    private static Integer extractPeopleCount(String lower) {
        if (lower.contains("for 2") || lower.contains("for two") || lower.contains("2 log") || lower.contains("do log") || lower.contains("2 people")) {
            return 2;
        }
        if (lower.contains("for 3") || lower.contains("for three") || lower.contains("3 log") || lower.contains("teen log") || lower.contains("3 people")) {
            return 3;
        }
        if (lower.contains("for 4") || lower.contains("for four") || lower.contains("4 log") || lower.contains("char log") || lower.contains("4 people")) {
            return 4;
        }
        return null;
    }

    private static boolean containsAnyWord(String text, String... words) {
        for (String w : words) {
            if (Pattern.compile("\\b" + Pattern.quote(w) + "\\b", Pattern.CASE_INSENSITIVE).matcher(text).find() || text.contains(w)) {
                return true;
            }
        }
        return false;
    }
}
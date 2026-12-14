package com.arslan.dinesmart.util;

import com.arslan.dinesmart.model.ChatQuery;
import com.arslan.dinesmart.model.Dish;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class QueryParser {

    public static final Set<String> GREETING_VOCAB = new HashSet<>(Arrays.asList(
            "hi", "hello", "hey", "hii", "salam", "salaam", "assalam", "assalamu", "alaikum", "o", "aoa",
            "good", "morning", "afternoon", "evening", "night", "how", "are", "you", "doing", "kaise", "ho",
            "kya", "haal", "hal", "hai", "kia", "sami", "bro", "yar", "bhai", "jee", "there", "sup", "yo",
            "howdy", "namaste", "wassup"
    ));

    public static final Set<String> STRONG_URDU_MARKERS = new HashSet<>(Arrays.asList(
            "kuch", "batao", "bataoo", "chahiye", "hai", "hain", "hmare", "hamare", "nahi", "kya", "aap", "tum",
            "mujhe", "meetha", "metha", "thanda", "teekha", "bhook", "khana", "milega", "milegi", "dikhao",
            "sa", "se", "ma", "mein", "kam", "tak", "log", "haan", "shukriya", "theek", "thik"
    ));

    public static ChatQuery parse(String userMessage, Map<String, Dish> availableMenu) {
        return parse(userMessage, availableMenu, null);
    }

    public static ChatQuery parse(String userMessage, Map<String, Dish> availableMenu, String previousLanguage) {
        ChatQuery query = new ChatQuery();
        if (userMessage == null || userMessage.trim().isEmpty()) {
            query.intent = "RECOMMEND";
            query.language = previousLanguage != null ? previousLanguage : "EN";
            return query;
        }

        String raw = userMessage.trim();
        String lower = raw.toLowerCase(Locale.ROOT);

        // 1. Language detection with Strong Urdu Markers & Context Persistence
        query.language = detectLanguage(lower, previousLanguage);

        // 2. Greeting check - ONLY if EVERY token is in GREETING_VOCAB
        if (isGreetingByGuard(lower)) {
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
        if (containsAnyWord(lower, "most popular", "popular dish", "best dish", "sab se accha", "special dish", "mashhoor") || lower.equals("popular") || lower.equals("best")) {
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
        if (containsAnyWord(lower, "desi", "biryani", "karahi", "handi", "salan", "roti", "naan", "daal", "paneer", "pakistani")) {
            cats.add("Desi");
        }
        if (containsAnyWord(lower, "fries", "sides", "side", "wings", "chips") || lower.contains("halka")) {
            cats.add("Sides");
        }
        query.categories = cats;

        // 10. Exclude extraction (e.g. "no chicken", "bina gosht", "without onions", "no nuts")
        List<String> excludes = extractExcludes(lower);
        query.exclude = excludes;

        // 11. Keywords/Include extraction (food words + matching cached menu names/tags)
        Set<String> incSet = new HashSet<>();
        String[] foodKeywords = {
                "chicken", "beef", "mutton", "rice", "cheese", "garlic",
                "butter", "pepperoni", "veggie", "spinach", "paneer", "biryani", "karahi",
                "sushi", "fish", "pasta", "steak", "chinese", "momo", "shawarma", "noodles",
                "fries", "naan", "lassi", "margaritta", "wings", "tikka", "margherita", "daal",
                "halwa", "kheer", "shake", "coffee", "roll", "kabab", "handi", "nihari", "bhaipuri", "ice cream"
        };
        for (String kw : foodKeywords) {
            if (lower.contains(kw) && !excludes.contains(kw)) {
                incSet.add(kw);
            }
        }

        // Match cached menu dish names & tags
        if (availableMenu != null && !availableMenu.isEmpty()) {
            for (Dish dish : availableMenu.values()) {
                if (dish == null || dish.name == null) continue;
                String dName = dish.name.toLowerCase(Locale.ROOT);
                String[] parts = dName.split("\\s+");
                for (String p : parts) {
                    if (p.length() > 2 && lower.contains(p) && !excludes.contains(p) && !isStopWord(p)) {
                        incSet.add(p);
                    }
                }
                if (dish.tags != null) {
                    for (String t : dish.tags) {
                        if (t != null && t.length() > 2 && lower.contains(t.toLowerCase(Locale.ROOT)) && !excludes.contains(t.toLowerCase(Locale.ROOT)) && !isStopWord(t.toLowerCase(Locale.ROOT))) {
                            incSet.add(t.toLowerCase(Locale.ROOT));
                        }
                    }
                }
            }
        }

        query.include = new ArrayList<>(incSet);

        // 12. People count extraction
        Integer pCount = extractPeopleCount(lower);
        if (pCount != null) {
            query.people = pCount;
        }

        // 13. SortBy extraction
        if (containsAnyWord(lower, "cheapest", "sasta", "lowest price", "jaldi", "quick")) {
            query.sortBy = "CHEAPEST";
        } else if (containsAnyWord(lower, "popular", "best", "special", "mashhoor")) {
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

    public static boolean isGreetingByGuard(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z\\s]", " ").replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) return false;

        String[] tokens = cleaned.split("\\s+");
        for (String t : tokens) {
            if (!GREETING_VOCAB.contains(t)) {
                return false;
            }
        }
        return true;
    }

    public static String detectLanguage(String text, String previousLanguage) {
        if (text == null || text.trim().isEmpty()) {
            return previousLanguage != null ? previousLanguage : "EN";
        }
        String lower = text.toLowerCase(Locale.ROOT);
        String[] tokens = lower.replaceAll("[^a-z\\s]", " ").split("\\s+");

        for (String tok : tokens) {
            if (STRONG_URDU_MARKERS.contains(tok)) {
                return "UR";
            }
        }

        String alphaOnly = lower.replaceAll("[^a-z]", "");
        if (isAffirmativeOrNegative(alphaOnly) && previousLanguage != null) {
            return previousLanguage;
        }

        return "EN";
    }

    private static boolean isAffirmativeOrNegative(String alphaOnly) {
        return alphaOnly.equals("ok") || alphaOnly.equals("okay") || alphaOnly.equals("yes") || alphaOnly.equals("yeah")
                || alphaOnly.equals("yep") || alphaOnly.equals("sure") || alphaOnly.equals("no") || alphaOnly.equals("nope")
                || alphaOnly.equals("thanks") || alphaOnly.equals("thankyou");
    }

    public static String removePriceAndPeoplePhrases(String text) {
        if (text == null) return "";
        String result = text;

        Pattern[] pricePatterns = new Pattern[]{
                Pattern.compile("(?:under|below|less than|within|upto|up to|max|maximum|budget)(?:\\s+(?:is|of))?\\s*:?\\s*\\d+", Pattern.CASE_INSENSITIVE),
                Pattern.compile("\\d+\\s*(?:rs|rupees|pkr)?\\s*(?:se|sa|say)\\s*(?:kam|km|andar|tak)", Pattern.CASE_INSENSITIVE),
                Pattern.compile("\\d+\\s*(?:ke\\s+)?(?:andar|tak|ma|mein|me)", Pattern.CASE_INSENSITIVE),
                Pattern.compile("(?:rs|pkr)\\.?\\s*\\d+", Pattern.CASE_INSENSITIVE),
                Pattern.compile("\\d+\\s*(?:rs|rupees|pkr)", Pattern.CASE_INSENSITIVE)
        };

        for (Pattern p : pricePatterns) {
            result = p.matcher(result).replaceAll("");
        }

        Pattern[] peoplePatterns = new Pattern[]{
                Pattern.compile("for\\s+(?:\\d+|two|three|four)\\s*(?:people|person|log)?", Pattern.CASE_INSENSITIVE),
                Pattern.compile("(?:\\d+|do|teen|char)\\s+log", Pattern.CASE_INSENSITIVE)
        };

        for (Pattern p : peoplePatterns) {
            result = p.matcher(result).replaceAll("");
        }

        return result.trim().replaceAll("\\s+", " ");
    }

    private static String detectInfoTopic(String lower) {
        if (lower.contains("water") || lower.contains("pani")) return "WATER";
        if (lower.contains("tissue")) return "TISSUES";
        if (lower.contains("spoon") || lower.contains("fork") || lower.contains("cutlery") || lower.contains("chamach") || lower.contains("kanta")) return "CUTLERY";
        if (lower.contains("clean table") || lower.contains("dirty table") || lower.contains("table saaf")) return "CLEAN_TABLE";
        if (lower.contains("chair") || lower.contains("kursi")) return "CHAIR";
        if (lower.contains("wifi password") || lower.contains("wi-fi password") || lower.contains("password")) return "WIFI_PASSWORD";
        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("internet")) return "WIFI";
        if (lower.contains("washroom") || lower.contains("toilet") || lower.contains("bathroom")) return "WASHROOM";
        if (lower.contains("chinese")) return "CUISINE";
        if (lower.contains("kids menu") || lower.contains("children menu") || lower.contains("bachon ka menu")) return "KIDS_MENU";
        if (lower.contains("kids") || lower.contains("child") || lower.contains("bachon")) return "KIDS_ALLOWED";
        if (lower.contains("discount") || lower.contains("deal") || lower.contains("offer")) return "DEALS";
        if (lower.contains("tax") || lower.contains("gst")) return "TAX";
        if (lower.contains("fresh")) return "FRESHNESS";
        if (lower.contains("halal")) return "HALAL";
        if (lower.contains("nut") || lower.contains("allergy") || lower.contains("badam") || lower.contains("moongphali")) return "ALLERGEN";
        if (lower.contains("customize") || lower.contains("sauce") || lower.contains("ketchup")) return "CUSTOMIZATION";
        if (lower.contains("cancel order") || lower.contains("change order")) return "ORDER_CHANGE";
        if (lower.contains("reservation") || lower.contains("reserve") || lower.contains("book a table") || lower.contains("table book") || lower.contains("bookings")) return "RESERVATION";
        if (lower.contains("outdoor") || lower.contains("outside seating") || lower.contains("bahar")) return "OUTDOOR_SEATING";
        if (lower.contains("family area") || lower.contains("family hall") || lower.contains("family section")) return "FAMILY_AREA";
        if (lower.contains("window")) return "WINDOW_SEATING";
        if (lower.contains("capacity") || lower.contains("how many people can sit") || lower.contains("seats per table")) return "TABLE_CAPACITY";
        if (lower.contains("waiting time") || lower.contains("wait for a table") || lower.contains("intezar")) return "WAITING_TIME";
        if (lower.contains("delivery") || lower.contains("deliver")) return "DELIVERY";
        if (lower.contains("takeaway") || lower.contains("parcel") || lower.contains("pick up")) return "TAKEAWAY";
        if (lower.contains("jazzcash") || lower.contains("easypaisa") || lower.contains("card") || lower.contains("cash") || lower.contains("payment")) return "PAYMENT_METHODS";
        if (lower.contains("split bill") || lower.contains("separate bills") || lower.contains("bill divide") || lower.contains("bantna")) return "SPLIT_BILL";
        if (lower.contains("receipt") || lower.contains("parchi")) return "RECEIPT";
        if (lower.contains("pay after") || lower.contains("pay first") || lower.contains("baad mein payment")) return "PAY_AFTER";
        if (lower.contains("parking") || lower.contains("park")) return "PARKING";
        if (lower.contains("ac") || lower.contains("air condition")) return "AC_INFO";
        if (lower.contains("prayer") || lower.contains("namaz")) return "PRAYER_AREA";
        if (lower.contains("cake")) return "OUTSIDE_CAKE";
        if (lower.contains("birthday")) return "BIRTHDAY";
        if (lower.contains("restaurant name") || lower.contains("name of restaurant") || lower.contains("naam kya hai") || lower.equals("your name") || lower.contains("restaurant ka naam")) return "NAME";
        if (lower.contains("time") || lower.contains("hours") || lower.contains("timing") || lower.contains("open") || lower.contains("close") || lower.contains("kab tak") || lower.contains("sunday")) return "HOURS";
        if (lower.contains("location") || lower.contains("where is") || lower.contains("kahan hai") || lower.contains("address") || lower.contains("pata")) return "LOCATION";
        if (lower.contains("manager") || lower.contains("complain") || lower.contains("complaint") || lower.contains("problem") || lower.contains("satisfied") || lower.contains("cold") || lower.contains("late")) return "MANAGER_COMPLAINT";
        if (lower.contains("order status") || lower.contains("mera order") || lower.contains("order kahan") || lower.contains("confirm")) return "ORDER_STATUS";
        if (lower.contains("who are you") || lower.contains("tum kon ho") || lower.contains("tu kaun") || lower.contains("who is sami")) return "WHO_ARE_YOU";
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
                if (item != null && !item.equals("meat") && !item.equals("gosht") && !item.equals("piyaz") && !item.equals("onions") && !item.equals("nuts")) {
                    excludes.add(item);
                } else if (item != null && (item.equals("piyaz") || item.equals("onions"))) {
                    excludes.add("onions");
                } else if (item != null && item.equals("nuts")) {
                    excludes.add("nuts");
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

    private static boolean isStopWord(String word) {
        if (word == null) return true;
        String w = word.toLowerCase(Locale.ROOT);
        return w.equals("with") || w.equals("and") || w.equals("the") || w.equals("for") || w.equals("deluxe") || w.equals("special") || w.equals("fresh") || w.equals("hot") || w.equals("cold");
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
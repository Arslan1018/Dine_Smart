package com.arslan.dinesmart.util;

import android.util.Log;

import com.arslan.dinesmart.model.ChatQuery;
import com.arslan.dinesmart.model.Dish;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ChatbotSelfTest {

    private static final String TAG = "DineSmart";

    public static class TestResult {
        public int passed;
        public int total;
        public List<String> failures = new ArrayList<>();
    }

    public static class TestCase {
        public String message;
        public String expectedIntent;
        public Integer expectedMaxPrice;
        public Boolean expectedVeg;
        public String expectedStatus; // null if any OK/NO_MATCH allowed
        public String expectedLanguage;

        public TestCase(String message, String expectedIntent, Integer expectedMaxPrice, Boolean expectedVeg, String expectedStatus) {
            this(message, expectedIntent, expectedMaxPrice, expectedVeg, expectedStatus, null);
        }

        public TestCase(String message, String expectedIntent, Integer expectedMaxPrice, Boolean expectedVeg, String expectedStatus, String expectedLanguage) {
            this.message = message;
            this.expectedIntent = expectedIntent;
            this.expectedMaxPrice = expectedMaxPrice;
            this.expectedVeg = expectedVeg;
            this.expectedStatus = expectedStatus;
            this.expectedLanguage = expectedLanguage;
        }
    }

    public static TestResult runSelfTest(List<Dish> menu, Map<String, Integer> popularityMap) {
        if (menu == null || menu.isEmpty()) {
            menu = getMockMenu();
        }

        Map<String, Dish> menuMap = new LinkedHashMap<>();
        for (Dish d : menu) {
            if (d != null && d.id != null) menuMap.put(d.id, d);
        }

        List<TestCase> testCases = get40TestCases();
        TestResult result = new TestResult();
        result.total = testCases.size();

        for (int i = 0; i < testCases.size(); i++) {
            TestCase tc = testCases.get(i);
            try {
                ChatQuery query = QueryParser.parse(tc.message, menuMap);

                // Greeting guard check
                if (QueryParser.isGreetingByGuard(tc.message)) {
                    query.intent = "GREETING";
                }

                ItemResolver.ResolutionResult itemRes = ItemResolver.resolve(tc.message, query, menuMap);

                RecommendationEngine.Result engineResult = RecommendationEngine.process(menu, query, popularityMap);

                if (itemRes.isItemNotOnMenu && (itemRes.knownItemsFound == null || itemRes.knownItemsFound.isEmpty() || engineResult.dishes == null || engineResult.dishes.isEmpty())) {
                    engineResult.status = "ITEM_NOT_ON_MENU";
                    engineResult.dishes = Collections.emptyList();
                }

                boolean pass = true;
                StringBuilder failReason = new StringBuilder();

                // Intent check
                if (tc.expectedIntent != null && !tc.expectedIntent.equalsIgnoreCase(query.intent)) {
                    pass = false;
                    failReason.append("Expected intent ").append(tc.expectedIntent).append(" got ").append(query.intent).append("; ");
                }

                // Language check
                if (tc.expectedLanguage != null && !tc.expectedLanguage.equalsIgnoreCase(query.language)) {
                    pass = false;
                    failReason.append("Expected language ").append(tc.expectedLanguage).append(" got ").append(query.language).append("; ");
                }

                // Max price check
                if (tc.expectedMaxPrice != null && (query.maxPrice == null || !tc.expectedMaxPrice.equals(query.maxPrice))) {
                    pass = false;
                    failReason.append("Expected maxPrice ").append(tc.expectedMaxPrice).append(" got ").append(query.maxPrice).append("; ");
                }

                // Veg check
                if (tc.expectedVeg != null && query.vegOnly != tc.expectedVeg) {
                    pass = false;
                    failReason.append("Expected vegOnly ").append(tc.expectedVeg).append(" got ").append(query.vegOnly).append("; ");
                }

                // Status check
                if (tc.expectedStatus != null && !tc.expectedStatus.equalsIgnoreCase(engineResult.status)) {
                    pass = false;
                    failReason.append("Expected status ").append(tc.expectedStatus).append(" got ").append(engineResult.status).append("; ");
                }

                // Invariant checks on returned dishes
                if (engineResult.dishes != null && !engineResult.dishes.isEmpty()) {
                    List<Dish> dishes = engineResult.dishes;

                    if (dishes.size() > 3) {
                        pass = false;
                        failReason.append("Returned > 3 dishes (").append(dishes.size()).append("); ");
                    }

                    Set<String> seenIds = new HashSet<>();
                    double sum = 0;
                    for (Dish d : dishes) {
                        if (d.id != null) {
                            if (seenIds.contains(d.id)) {
                                pass = false;
                                failReason.append("Duplicate dish ").append(d.name).append("; ");
                            }
                            seenIds.add(d.id);
                        }

                        if (!d.available) {
                            pass = false;
                            failReason.append("Returned unavailable dish ").append(d.name).append("; ");
                        }

                        if (!query.budgetIsTotal && query.maxPrice != null && d.price > query.maxPrice && !"NOTHING_UNDER_BUDGET".equals(engineResult.status)) {
                            pass = false;
                            failReason.append("Dish ").append(d.name).append(" price Rs ").append((int)d.price).append(" > maxPrice Rs ").append(query.maxPrice).append("; ");
                        }

                        if (query.vegOnly && !d.isVeg) {
                            pass = false;
                            failReason.append("Non-veg dish ").append(d.name).append(" returned for veg query; ");
                        }

                        if ("HOT".equalsIgnoreCase(query.spice) && d.spiceLevel < 2) {
                            pass = false;
                            failReason.append("Mild dish ").append(d.name).append(" returned for HOT spice query; ");
                        }

                        if ("MILD".equalsIgnoreCase(query.spice) && d.spiceLevel > 1) {
                            pass = false;
                            failReason.append("Hot dish ").append(d.name).append(" returned for MILD spice query; ");
                        }

                        if (query.exclude != null && !query.exclude.isEmpty()) {
                            for (String ex : query.exclude) {
                                String dName = d.name != null ? d.name.toLowerCase() : "";
                                if (dName.contains(ex.toLowerCase())) {
                                    pass = false;
                                    failReason.append("Excluded keyword ").append(ex).append(" present in ").append(d.name).append("; ");
                                }
                            }
                        }

                        sum += d.price;
                    }

                    if (query.budgetIsTotal && query.maxPrice != null && sum > query.maxPrice) {
                        pass = false;
                        failReason.append("Total sum Rs ").append((int)sum).append(" > budgetIsTotal maxPrice Rs ").append(query.maxPrice).append("; ");
                    }
                }

                if (pass) {
                    result.passed++;
                } else {
                    String msg = "Test #" + (i + 1) + " ['" + tc.message + "'] FAILED: " + failReason.toString();
                    result.failures.add(msg);
                    logE(TAG, msg);
                }

            } catch (Exception ex) {
                String msg = "Test #" + (i + 1) + " ['" + tc.message + "'] EXCEPTION: " + ex.getMessage();
                result.failures.add(msg);
                logE(TAG, msg, ex);
            }
        }

        logI(TAG, "Chatbot Self-Test Completed: " + result.passed + "/" + result.total + " PASSED.");
        return result;
    }

    private static void logE(String tag, String msg) {
        try { Log.e(tag, msg); } catch (Throwable ignored) { System.err.println(msg); }
    }

    private static void logE(String tag, String msg, Throwable t) {
        try { Log.e(tag, msg, t); } catch (Throwable ignored) { System.err.println(msg + ": " + t.getMessage()); }
    }

    private static void logI(String tag, String msg) {
        try { Log.i(tag, msg); } catch (Throwable ignored) { System.out.println(msg); }
    }

    private static List<TestCase> get40TestCases() {
        List<TestCase> list = new ArrayList<>();

        // Specified required test cases
        list.add(new TestCase("Sushi hai", "RECOMMEND", null, null, "ITEM_NOT_ON_MENU"));
        list.add(new TestCase("Sushi ha", "RECOMMEND", null, null, "ITEM_NOT_ON_MENU"));
        list.add(new TestCase("sushi", "RECOMMEND", null, null, "ITEM_NOT_ON_MENU"));
        list.add(new TestCase("pasta?", "RECOMMEND", null, null, "ITEM_NOT_ON_MENU", "EN"));
        list.add(new TestCase("do you have pasta", "RECOMMEND", null, null, "ITEM_NOT_ON_MENU", "EN"));
        list.add(new TestCase("ok", "OTHER", null, null, null));
        list.add(new TestCase("hello", "GREETING", null, null, null));
        list.add(new TestCase("salam", "GREETING", null, null, null));
        list.add(new TestCase("assalam o alaikum", "GREETING", null, null, null));
        list.add(new TestCase("hi sami", "GREETING", null, null, null));
        list.add(new TestCase("kya haal hai", "GREETING", null, null, null));
        list.add(new TestCase("pizza hai", "RECOMMEND", null, null, "OK"));
        list.add(new TestCase("biryani hai?", "RECOMMEND", null, null, "OK"));
        list.add(new TestCase("burger ha", "RECOMMEND", null, null, "OK"));
        list.add(new TestCase("noodles hain", "RECOMMEND", null, null, "ITEM_NOT_ON_MENU"));

        // Few-shot examples & Budget/Veg/Spice/Categories/Info variants
        list.add(new TestCase("Something under 500", "RECOMMEND", 500, null, null));
        list.add(new TestCase("1000 sa kam ma kuch batao", "RECOMMEND", 1000, null, null));
        list.add(new TestCase("My budget is 300", "RECOMMEND", 300, null, null));
        list.add(new TestCase("spicy but vegetarian under 700", "RECOMMEND", 700, true, null));
        list.add(new TestCase("kuch meetha batao", "RECOMMEND", null, null, null));
        list.add(new TestCase("for two people total under 2000", "RECOMMEND", 2000, null, null));
        list.add(new TestCase("no chicken please", "RECOMMEND", null, null, null));
        list.add(new TestCase("mild chicken dish", "RECOMMEND", null, null, null));
        list.add(new TestCase("cheapest thing you have", "RECOMMEND", null, null, null));
        list.add(new TestCase("what is your most popular dish", "POPULAR", null, null, null));
        list.add(new TestCase("mujhe bhook lagi hai", "RECOMMEND", null, null, null));
        list.add(new TestCase("Your restaurant name", "INFO", null, null, null));
        list.add(new TestCase("what time do you close", "INFO", null, null, null));
        list.add(new TestCase("tum kon ho", "INFO", null, null, null));
        list.add(new TestCase("tell me a joke", "OTHER", null, null, null));

        list.add(new TestCase("below Rs 500", "RECOMMEND", 500, null, null));
        list.add(new TestCase("500 se kam", "RECOMMEND", 500, null, null));
        list.add(new TestCase("500 tak", "RECOMMEND", 500, null, null));
        list.add(new TestCase("budget 300", "RECOMMEND", 300, null, null));
        list.add(new TestCase("Rs 300 mein", "RECOMMEND", 300, null, null));
        list.add(new TestCase("max 800", "RECOMMEND", 800, null, null));

        list.add(new TestCase("vegitarian dishes", "RECOMMEND", null, true, null));
        list.add(new TestCase("sabziyan under 600", "RECOMMEND", 600, true, null));
        list.add(new TestCase("bina gosht 400 tak", "RECOMMEND", 400, true, null));

        list.add(new TestCase("spicey food", "RECOMMEND", null, null, null));
        list.add(new TestCase("teekha biryani", "RECOMMEND", null, null, null));
        list.add(new TestCase("mild burger", "RECOMMEND", null, null, null));

        list.add(new TestCase("cheesy pizza", "RECOMMEND", null, null, null));
        list.add(new TestCase("zinger burger", "RECOMMEND", null, null, null));
        list.add(new TestCase("thanda drink", "RECOMMEND", null, null, null));

        list.add(new TestCase("bina chicken karahi", "RECOMMEND", null, null, null));
        list.add(new TestCase("for 3 people", "RECOMMEND", null, null, null));
        list.add(new TestCase("sasta khana", "RECOMMEND", null, null, null));

        list.add(new TestCase("payment method", "INFO", null, null, null));
        list.add(new TestCase("order status", "INFO", null, null, null));
        list.add(new TestCase("asdfgh", "OTHER", null, null, null));
        list.add(new TestCase("under 100", "RECOMMEND", 100, null, "NOTHING_UNDER_BUDGET"));

        return list;
    }

    private static List<Dish> getMockMenu() {
        List<Dish> list = new ArrayList<>();
        list.add(new Dish("Garlic Naan", "Sides", 120.0, "Freshly baked tandoori naan", 0, true, "vegetarian", "sides"));
        list.add(new Dish("Mint Margaritta", "Drinks", 200.0, "Chilled sparkling mint drink", 0, true, "vegetarian", "drink"));
        list.add(new Dish("Mango Lassi", "Drinks", 220.0, "Refreshing yogurt sweet drink", 0, true, "vegetarian", "drink", "sweet"));
        list.add(new Dish("French Fries", "Sides", 250.0, "Golden crispy potato fries", 0, true, "vegetarian", "sides"));
        list.add(new Dish("Daal Makhani", "Desi", 450.0, "Slow-cooked black lentils", 1, true, "vegetarian", "desi"));
        list.add(new Dish("Chicken Wings", "Sides", 450.0, "Spicy buffalo glazed wings", 3, false, "chicken", "spicy", "sides"));
        list.add(new Dish("Palak Paneer", "Desi", 520.0, "Spinach with paneer", 1, true, "vegetarian", "paneer"));
        list.add(new Dish("Zinger Burger", "Burgers", 550.0, "Crispy fried chicken burger", 1, false, "chicken", "burger"));
        list.add(new Dish("Chicken Biryani", "Desi", 650.0, "Traditional chicken biryani", 2, false, "chicken", "spicy", "desi"));
        list.add(new Dish("Smash Beef Burger", "Burgers", 750.0, "Double smashed beef burger", 1, false, "beef", "burger"));
        return list;
    }
}
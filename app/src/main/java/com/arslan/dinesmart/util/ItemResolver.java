package com.arslan.dinesmart.util;

import android.util.Log;

import com.arslan.dinesmart.model.ChatQuery;
import com.arslan.dinesmart.model.Dish;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class ItemResolver {

    private static final String TAG = "DineSmart";

    public static class ResolutionResult {
        public boolean isItemNotOnMenu = false;
        public List<String> unknownItems = new ArrayList<>();
        public List<String> knownItemsFound = new ArrayList<>();
        public String status = "OK";
    }

    private static final Set<String> STOPWORDS = new HashSet<>(Arrays.asList(
            "i", "me", "my", "we", "you", "your", "a", "an", "the", "some", "any", "anything", "something",
            "please", "plz", "have", "has", "do", "does", "can", "could", "would", "will", "is", "are", "was",
            "there", "got", "what", "which", "give", "show", "get", "want", "wanna", "like", "need", "order",
            "try", "looking", "for", "to", "of", "in", "on", "at", "with", "and", "or", "hi", "hello", "tell",
            "about", "good", "nice", "best", "tasty", "food", "dish", "dishes", "item", "items", "option",
            "options", "menu", "hungry", "eat", "hai", "hain", "kya", "kuch", "koi", "milega", "milegi", "milta",
            "chahiye", "chahiya", "mujhe", "mera", "mere", "aap", "tum", "ka", "ki", "ke", "ko", "se", "sa",
            "ma", "mein", "me", "tak", "bhi", "ye", "wo", "aur", "ya", "batao", "dikhao", "de", "dena",
            "lagwa", "lagao", "wala", "wali", "acha", "achi", "accha", "bhook", "lagi", "khana", "khane",
            "yar", "bhai", "jee", "available", "under", "below", "budget", "rs", "rupees", "rupay", "people",
            "log", "two", "three", "four", "five"
    ));

    private static final Set<String> LEXICON = new HashSet<>(Arrays.asList(
            "spicy", "teekha", "tikha", "masaledar", "mirchi", "tez", "mild", "veg", "vegetarian", "sabzi",
            "sweet", "meetha", "metha", "mithai", "dessert", "desserts", "thanda", "drink", "drinks", "pani",
            "juice", "lassi", "soda", "beverage", "cheapest", "sasta", "burger", "burgers", "pizza", "pizzas",
            "desi", "fries", "sides", "side", "wings", "chips", "popular"
    ));

    public static ResolutionResult resolve(String text, ChatQuery query, Map<String, Dish> menuMap) {
        ResolutionResult res = new ResolutionResult();
        if (text == null || text.trim().isEmpty()) {
            return res;
        }

        List<Dish> availableDishes = menuMap != null ? new ArrayList<>(menuMap.values()) : new ArrayList<>();

        // 1. Build KNOWN vocabulary (menu dish words, tags, categories + lexicon)
        Set<String> knownVocab = buildKnownVocabulary(availableDishes);

        // 2. Pre-process text (remove price & people phrases, numbers, punctuation)
        String cleaned = QueryParser.removePriceAndPeoplePhrases(text);
        cleaned = cleaned.toLowerCase(Locale.ROOT)
                .replaceAll("[0-9]+", " ")
                .replaceAll("[^a-z\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        if (cleaned.isEmpty()) {
            return res;
        }

        String[] tokens = cleaned.split("\\s+");

        // 3. Process tokens -> candidate items vs known words vs typos
        List<String> unknownTokens = new ArrayList<>();
        List<String> knownTokens = new ArrayList<>();

        for (String rawToken : tokens) {
            if (rawToken == null || rawToken.length() < 3) continue;

            String token = stripPlural(rawToken);

            if (STOPWORDS.contains(token) || STOPWORDS.contains(rawToken)) {
                continue;
            }

            if (knownVocab.contains(token) || knownVocab.contains(rawToken) || LEXICON.contains(token) || LEXICON.contains(rawToken)) {
                knownTokens.add(token);
                continue;
            }

            // Candidate unknown item -> Try typo correction against known menu words
            String corrected = findTypoCorrection(token, knownVocab);
            if (corrected != null) {
                logD(TAG, "ItemResolver: Typo corrected '" + token + "' -> '" + corrected + "'");
                knownTokens.add(corrected);
                if (query != null && query.include != null && !query.include.contains(corrected)) {
                    query.include.add(corrected);
                }
            } else {
                unknownTokens.add(token);
            }
        }

        // 4. Pattern check for Item Request
        boolean isItemRequest = isItemRequestPattern(text, query, unknownTokens, tokens);

        // 5. Evaluation
        if (isItemRequest && !unknownTokens.isEmpty()) {
            res.isItemNotOnMenu = true;
            res.unknownItems = unknownTokens;
            res.knownItemsFound = knownTokens;
            res.status = "ITEM_NOT_ON_MENU";
        } else {
            res.knownItemsFound = knownTokens;
            res.status = "OK";
        }

        logD(TAG, "ItemResolver: Unknown tokens=" + unknownTokens + ", Corrected/Known=" + knownTokens + ", Status=" + res.status);
        return res;
    }

    private static void logD(String tag, String msg) {
        try { Log.d(tag, msg); } catch (Throwable ignored) { System.out.println("[" + tag + "] " + msg); }
    }

    private static Set<String> buildKnownVocabulary(List<Dish> dishes) {
        Set<String> vocab = new HashSet<>(LEXICON);
        if (dishes == null) return vocab;

        for (Dish d : dishes) {
            if (d == null || !d.available) continue;

            if (d.name != null) {
                addWordsToVocab(vocab, d.name);
            }
            if (d.category != null) {
                addWordsToVocab(vocab, d.category);
            }
            if (d.description != null) {
                addWordsToVocab(vocab, d.description);
            }
            if (d.tags != null) {
                for (String t : d.tags) {
                    if (t != null) addWordsToVocab(vocab, t);
                }
            }
        }
        return vocab;
    }

    private static void addWordsToVocab(Set<String> vocab, String text) {
        String[] parts = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z\\s]", " ").split("\\s+");
        for (String p : parts) {
            if (p.length() >= 2 && !STOPWORDS.contains(p)) {
                vocab.add(p);
                vocab.add(stripPlural(p));
            }
        }
    }

    private static String stripPlural(String word) {
        if (word == null) return "";
        String w = word.toLowerCase(Locale.ROOT);
        if (w.endsWith("es") && w.length() > 4) {
            return w.substring(0, w.length() - 2);
        }
        if (w.endsWith("s") && w.length() > 3 && !w.endsWith("ss")) {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }

    private static String findTypoCorrection(String candidate, Set<String> knownVocab) {
        if (candidate == null || candidate.length() < 4) return null;

        int maxDist = candidate.length() <= 7 ? 1 : 2;
        String bestMatch = null;
        int minObservedDist = Integer.MAX_VALUE;

        for (String known : knownVocab) {
            if (known.length() < 3) continue;
            if (Math.abs(known.length() - candidate.length()) > maxDist) continue;

            int dist = levenshteinDistance(candidate, known);
            if (dist <= maxDist && dist < minObservedDist) {
                minObservedDist = dist;
                bestMatch = known;
            }
        }
        return bestMatch;
    }

    public static int levenshteinDistance(String s1, String s2) {
        int len1 = s1.length();
        int len2 = s2.length();
        int[][] dp = new int[len1 + 1][len2 + 1];

        for (int i = 0; i <= len1; i++) dp[i][0] = i;
        for (int j = 0; j <= len2; j++) dp[0][j] = j;

        for (int i = 1; i <= len1; i++) {
            for (int j = 1; j <= len2; j++) {
                int cost = s1.charAt(i - 1) == s2.charAt(j - 1) ? 0 : 1;
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost
                );
            }
        }
        return dp[len1][len2];
    }

    private static boolean isItemRequestPattern(String text, ChatQuery query, List<String> unknownTokens, String[] allTokens) {
        if (query != null && "RECOMMEND".equalsIgnoreCase(query.intent)) {
            return true;
        }

        if (text == null) return false;
        String lower = text.toLowerCase(Locale.ROOT).trim();

        Pattern urduPattern = Pattern.compile("(?:\\b|\\s)(?:hai|ha|hain|hy|milega|milegi|available|chahiye)\\b\\??", Pattern.CASE_INSENSITIVE);
        if (urduPattern.matcher(lower).find()) {
            return true;
        }

        Pattern engPattern = Pattern.compile(
                "(?:do you have|have you got|is there|got any|hai kya|kya\\s+.*\\s+hai|i want|i'd like|order|give me|show me|dikhao|lagwa)",
                Pattern.CASE_INSENSITIVE
        );
        if (engPattern.matcher(lower).find()) {
            return true;
        }

        // 1 to 3 words with an UNKNOWN word and no greeting word
        if (allTokens != null && allTokens.length >= 1 && allTokens.length <= 3 && unknownTokens != null && !unknownTokens.isEmpty()) {
            boolean hasGreetingWord = false;
            for (String tok : allTokens) {
                if (QueryParser.GREETING_VOCAB.contains(tok.toLowerCase(Locale.ROOT))) {
                    hasGreetingWord = true;
                    break;
                }
            }
            if (!hasGreetingWord) {
                return true;
            }
        }

        return false;
    }
}
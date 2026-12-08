package com.arslan.dinesmart.util;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import com.arslan.dinesmart.BuildConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiAdviceService {

    private static final String TAG = "DineSmart";

    private static String getApiKey() {
        return BuildConfig.GEMINI_KEY != null ? BuildConfig.GEMINI_KEY.trim() : "";
    }

    private static String getModelName() {
        return (BuildConfig.GEMINI_MODEL != null && !BuildConfig.GEMINI_MODEL.trim().isEmpty())
                ? BuildConfig.GEMINI_MODEL.trim()
                : "gemini-2.5-flash";
    }

    public static class DemandChangeItem {
        public String dishName;
        public float pastAvg;
        public float predictedNextWeekAvg;
        public float change; // predictedNextWeekAvg - pastAvg

        public DemandChangeItem(String dishName, float pastAvg, float predictedNextWeekAvg) {
            this.dishName = dishName;
            this.pastAvg = pastAvg;
            this.predictedNextWeekAvg = predictedNextWeekAvg;
            this.change = predictedNextWeekAvg - pastAvg;
        }
    }

    public interface AdviceCallback {
        void onAdviceReady(List<String> adviceLines);
    }

    public static void fetchAdvice(List<DemandChangeItem> topChanges, AdviceCallback callback) {
        Executors.newSingleThreadExecutor().execute(() -> {
            List<String> adviceLines = null;

            if (!getApiKey().isEmpty()) {
                adviceLines = callGeminiApi(topChanges);
            }

            if (adviceLines == null || adviceLines.isEmpty()) {
                adviceLines = generateLocalFallbackAdvice(topChanges);
            }

            List<String> finalAdvice = adviceLines;
            new Handler(Looper.getMainLooper()).post(() -> callback.onAdviceReady(finalAdvice));
        });
    }

    private static List<String> callGeminiApi(List<DemandChangeItem> topChanges) {
        String apiKey = getApiKey();
        if (apiKey.isEmpty()) return null;

        String modelName = getModelName();
        String requestUrl = "https://generativelanguage.googleapis.com/v1beta/models/" + modelName + ":generateContent?key=" + apiKey;

        try {
            OkHttpClient client = new OkHttpClient();
            MediaType JSON = MediaType.get("application/json; charset=utf-8");

            StringBuilder prompt = new StringBuilder();
            prompt.append("You are an expert restaurant operations consultant for DineSmart. ");
            prompt.append("Based on the following top 5 predicted demand changes for next week, ");
            prompt.append("provide EXACTLY 3 short, actionable, plain-language advice lines for the owner (inventory, prep, staffing).\n");
            prompt.append("Do NOT use markdown headers or bullet symbols like *, just return 3 plain numbered lines.\n\n");

            for (int i = 0; i < topChanges.size(); i++) {
                DemandChangeItem item = topChanges.get(i);
                prompt.append(String.format(Locale.US, "%d. %s: past avg %.1f/day -> predicted %.1f/day (change: %+.1f/day)\n",
                        i + 1, item.dishName, item.pastAvg, item.predictedNextWeekAvg, item.change));
            }

            JsonObject textPart = new JsonObject();
            textPart.addProperty("text", prompt.toString());

            JsonArray partsArray = new JsonArray();
            partsArray.add(textPart);

            JsonObject contentObj = new JsonObject();
            contentObj.add("parts", partsArray);

            JsonArray contentsArray = new JsonArray();
            contentsArray.add(contentObj);

            JsonObject requestJson = new JsonObject();
            requestJson.add("contents", contentsArray);

            RequestBody body = RequestBody.create(requestJson.toString(), JSON);
            Request request = new Request.Builder()
                    .url(requestUrl)
                    .post(body)
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (response.isSuccessful() && response.body() != null) {
                    String responseStr = response.body().string();
                    Gson gson = new Gson();
                    JsonObject respJson = gson.fromJson(responseStr, JsonObject.class);
                    JsonArray candidates = respJson.getAsJsonArray("candidates");
                    if (candidates != null && !candidates.isEmpty()) {
                        JsonObject candidate = candidates.get(0).getAsJsonObject();
                        JsonObject content = candidate.getAsJsonObject("content");
                        JsonArray parts = content.getAsJsonArray("parts");
                        if (parts != null && !parts.isEmpty()) {
                            String rawText = parts.get(0).getAsJsonObject().get("text").getAsString();
                            return parseAdviceLines(rawText);
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Gemini API call error: " + e.getMessage(), e);
        }
        return null;
    }

    private static List<String> parseAdviceLines(String text) {
        List<String> lines = new ArrayList<>();
        String[] split = text.split("\n");
        for (String s : split) {
            String trimmed = s.trim().replaceAll("^[0-9]+\\.\\s*", "").replaceAll("^[*•-]\\s*", "");
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
            if (lines.size() >= 3) break;
        }
        return lines;
    }

    private static List<String> generateLocalFallbackAdvice(List<DemandChangeItem> topChanges) {
        List<String> lines = new ArrayList<>();

        if (topChanges == null || topChanges.isEmpty()) {
            lines.add("Demand predictions show steady baseline orders across all menu categories.");
            lines.add("Maintain standard ingredient inventory levels for the upcoming week.");
            lines.add("Review kitchen staffing during weekend peak hours to ensure fast order fulfillment.");
            return lines;
        }

        DemandChangeItem topIncreasing = null;
        DemandChangeItem topDecreasing = null;

        for (DemandChangeItem item : topChanges) {
            if (item.change > 0) {
                if (topIncreasing == null || item.change > topIncreasing.change) {
                    topIncreasing = item;
                }
            } else if (item.change < 0) {
                if (topDecreasing == null || item.change < topDecreasing.change) {
                    topDecreasing = item;
                }
            }
        }

        if (topIncreasing != null) {
            lines.add("Stock +20% extra prep for " + topIncreasing.dishName + " due to expected demand surge.");
        } else {
            lines.add("Stock prep ingredients for top-selling menu items ahead of peak weekday shifts.");
        }

        if (topDecreasing != null) {
            lines.add("Reduce perishables order for " + topDecreasing.dishName + " to prevent wastage.");
        } else {
            lines.add("Optimize storage for high-turnover ingredients to minimize kitchen waste.");
        }

        lines.add("Schedule 1 extra kitchen staff member during predicted high-volume lunch and dinner hours.");

        return lines;
    }
}

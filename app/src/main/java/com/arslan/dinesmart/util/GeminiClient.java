package com.arslan.dinesmart.util;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.arslan.dinesmart.BuildConfig;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class GeminiClient {

    private static final String TAG = "DineSmart";
    private static GeminiClient instance;

    private final OkHttpClient httpClient;
    private final Handler mainHandler;
    private final Gson gson;

    public interface Callback {
        void onSuccess(String result);
        void onError(String error);
    }

    private GeminiClient() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.gson = new Gson();
    }

    public static synchronized GeminiClient getInstance() {
        if (instance == null) {
            instance = new GeminiClient();
        }
        return instance;
    }

    public void generate(String prompt, boolean json, Callback cb) {
        generate(prompt, json, null, cb);
    }

    public void generate(String prompt, boolean json, Double temperature, Callback cb) {
        String apiKey = BuildConfig.GEMINI_KEY != null ? BuildConfig.GEMINI_KEY.trim() : "";
        String modelName = (BuildConfig.GEMINI_MODEL != null && !BuildConfig.GEMINI_MODEL.trim().isEmpty())
                ? BuildConfig.GEMINI_MODEL.trim()
                : "gemini-2.5-flash";

        if (apiKey.isEmpty()) {
            postError(cb, "Gemini API key is not configured in local.properties.");
            return;
        }

        String requestUrl = "https://generativelanguage.googleapis.com/v1beta/models/" + modelName + ":generateContent";

        try {
            JsonObject textPart = new JsonObject();
            textPart.addProperty("text", prompt);

            JsonArray partsArray = new JsonArray();
            partsArray.add(textPart);

            JsonObject contentObj = new JsonObject();
            contentObj.add("parts", partsArray);

            JsonArray contentsArray = new JsonArray();
            contentsArray.add(contentObj);

            JsonObject requestJson = new JsonObject();
            requestJson.add("contents", contentsArray);

            if (json || temperature != null) {
                JsonObject genConfig = new JsonObject();
                if (json) {
                    genConfig.addProperty("responseMimeType", "application/json");
                }
                if (temperature != null) {
                    genConfig.addProperty("temperature", temperature);
                }
                requestJson.add("generationConfig", genConfig);
            }

            MediaType JSON = MediaType.get("application/json; charset=utf-8");
            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            Request request = new Request.Builder()
                    .url(requestUrl)
                    .addHeader("x-goog-api-key", apiKey)
                    .post(body)
                    .build();

            httpClient.newCall(request).enqueue(new okhttp3.Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Gemini call network error: " + e.getMessage(), e);
                    postError(cb, "Network error. Please check your internet connection.");
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    String respBodyStr = response.body() != null ? response.body().string() : "";

                    if (!response.isSuccessful()) {
                        Log.e(TAG, "Gemini HTTP Error " + response.code() + ": " + respBodyStr);
                        String friendlyMsg;
                        switch (response.code()) {
                            case 400:
                                friendlyMsg = "API key or request format invalid (HTTP 400).";
                                break;
                            case 401:
                            case 403:
                                friendlyMsg = "Authentication error: Bad API key (HTTP " + response.code() + ").";
                                break;
                            case 404:
                                friendlyMsg = "Model not found (" + modelName + "). Check model configuration.";
                                break;
                            case 429:
                                friendlyMsg = "Rate limit exceeded. Try again in a moment.";
                                break;
                            default:
                                friendlyMsg = "Server error (HTTP " + response.code() + "). Please try again.";
                                break;
                        }
                        postError(cb, friendlyMsg);
                        return;
                    }

                    try {
                        JsonObject respJson = gson.fromJson(respBodyStr, JsonObject.class);
                        if (respJson != null && respJson.has("candidates")) {
                            JsonArray candidates = respJson.getAsJsonArray("candidates");
                            if (candidates != null && !candidates.isEmpty()) {
                                JsonObject firstCandidate = candidates.get(0).getAsJsonObject();
                                JsonObject content = firstCandidate.getAsJsonObject("content");
                                if (content != null && content.has("parts")) {
                                    JsonArray parts = content.getAsJsonArray("parts");
                                    if (parts != null && !parts.isEmpty()) {
                                        String generatedText = parts.get(0).getAsJsonObject().get("text").getAsString();
                                        postSuccess(cb, generatedText);
                                        return;
                                    }
                                }
                            }
                        }
                        Log.e(TAG, "Gemini response structure invalid: " + respBodyStr);
                        postError(cb, "Received empty or unexpected response from AI Waiter.");
                    } catch (Exception parseEx) {
                        Log.e(TAG, "Error parsing Gemini response: " + parseEx.getMessage(), parseEx);
                        postError(cb, "Failed to parse AI response.");
                    }
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Error preparing Gemini request: " + e.getMessage(), e);
            postError(cb, "Error preparing AI request: " + e.getMessage());
        }
    }

    public void generateStructured(String prompt, JsonObject responseSchema, Callback cb) {
        String apiKey = BuildConfig.GEMINI_KEY != null ? BuildConfig.GEMINI_KEY.trim() : "";
        String modelName = (BuildConfig.GEMINI_MODEL != null && !BuildConfig.GEMINI_MODEL.trim().isEmpty())
                ? BuildConfig.GEMINI_MODEL.trim()
                : "gemini-2.5-flash";

        if (apiKey.isEmpty()) {
            postError(cb, "Gemini API key is not configured in local.properties.");
            return;
        }

        String requestUrl = "https://generativelanguage.googleapis.com/v1beta/models/" + modelName + ":generateContent";

        try {
            JsonObject textPart = new JsonObject();
            textPart.addProperty("text", prompt);

            JsonArray partsArray = new JsonArray();
            partsArray.add(textPart);

            JsonObject contentObj = new JsonObject();
            contentObj.add("parts", partsArray);

            JsonArray contentsArray = new JsonArray();
            contentsArray.add(contentObj);

            JsonObject requestJson = new JsonObject();
            requestJson.add("contents", contentsArray);

            JsonObject genConfig = new JsonObject();
            genConfig.addProperty("responseMimeType", "application/json");
            genConfig.addProperty("temperature", 0);
            if (responseSchema != null) {
                genConfig.add("responseSchema", responseSchema);
            }
            requestJson.add("generationConfig", genConfig);

            MediaType JSON = MediaType.get("application/json; charset=utf-8");
            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            Request request = new Request.Builder()
                    .url(requestUrl)
                    .addHeader("x-goog-api-key", apiKey)
                    .post(body)
                    .build();

            httpClient.newCall(request).enqueue(new okhttp3.Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    Log.e(TAG, "Gemini structured call network error: " + e.getMessage(), e);
                    postError(cb, "Network error. Please check your internet connection.");
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    String respBodyStr = response.body() != null ? response.body().string() : "";

                    if (!response.isSuccessful()) {
                        Log.e(TAG, "Gemini HTTP Error " + response.code() + ": " + respBodyStr);
                        String friendlyMsg;
                        switch (response.code()) {
                            case 400:
                                friendlyMsg = "API key or request format invalid (HTTP 400).";
                                break;
                            case 401:
                            case 403:
                                friendlyMsg = "Authentication error: Bad API key (HTTP " + response.code() + ").";
                                break;
                            case 404:
                                friendlyMsg = "Model not found (" + modelName + "). Check model configuration.";
                                break;
                            case 429:
                                friendlyMsg = "Rate limit exceeded. Try again in a moment.";
                                break;
                            default:
                                friendlyMsg = "Server error (HTTP " + response.code() + "). Please try again.";
                                break;
                        }
                        postError(cb, friendlyMsg);
                        return;
                    }

                    try {
                        JsonObject respJson = gson.fromJson(respBodyStr, JsonObject.class);
                        if (respJson != null && respJson.has("candidates")) {
                            JsonArray candidates = respJson.getAsJsonArray("candidates");
                            if (candidates != null && !candidates.isEmpty()) {
                                JsonObject firstCandidate = candidates.get(0).getAsJsonObject();
                                JsonObject content = firstCandidate.getAsJsonObject("content");
                                if (content != null && content.has("parts")) {
                                    JsonArray parts = content.getAsJsonArray("parts");
                                    if (parts != null && !parts.isEmpty()) {
                                        String generatedText = parts.get(0).getAsJsonObject().get("text").getAsString();
                                        postSuccess(cb, generatedText);
                                        return;
                                    }
                                }
                            }
                        }
                        Log.e(TAG, "Gemini response structure invalid: " + respBodyStr);
                        postError(cb, "Received empty or unexpected response from AI Waiter.");
                    } catch (Exception parseEx) {
                        Log.e(TAG, "Error parsing Gemini response: " + parseEx.getMessage(), parseEx);
                        postError(cb, "Failed to parse AI response.");
                    }
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Error preparing Gemini structured request: " + e.getMessage(), e);
            postError(cb, "Error preparing AI request: " + e.getMessage());
        }
    }

    private void postSuccess(Callback cb, String result) {
        if (cb != null) {
            mainHandler.post(() -> cb.onSuccess(result));
        }
    }

    private void postError(Callback cb, String error) {
        if (cb != null) {
            mainHandler.post(() -> cb.onError(error));
        }
    }
}
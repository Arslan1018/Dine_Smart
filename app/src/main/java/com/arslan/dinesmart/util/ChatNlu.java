package com.arslan.dinesmart.util;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.util.Log;

import com.google.gson.Gson;

import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChatNlu {

    private static final String TAG = "DineSmart";
    private static final String MODEL_FILE = "chat_nlu.tflite";
    private static final String VOCAB_FILE = "vocab.txt";
    private static final String LABELS_FILE = "labels.txt";
    private static final String NORM_FILE = "normalization.json";

    private static ChatNlu instance;

    private Interpreter interpreter;
    private List<String> labels = new ArrayList<>();
    private Map<String, Integer> vocabMap = new HashMap<>();
    private NormalizationConfig normConfig;

    public static class NormalizationConfig {
        public int max_len = 32;
        public int pad_id = 0;
        public int unknown_id = 1;
        public boolean lowercase = true;
        public boolean remove_non_ascii_alphanumeric = true;
        public boolean collapse_whitespace = true;
        public Map<String, String> spelling_map = new HashMap<>();
    }

    public static class NluResult {
        public String topIntent = "out_of_scope";
        public float intentConfidence = 0.0f;
        public Map<String, Float> intentProbabilities = new HashMap<>();
    }

    private ChatNlu(Context context) {
        try {
            MappedByteBuffer buffer = loadModelFile(context);
            if (buffer != null) {
                interpreter = new Interpreter(buffer);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading TFLite chat_nlu model: " + e.getMessage(), e);
        }

        try {
            loadVocab(context);
        } catch (Exception e) {
            Log.e(TAG, "Error loading vocab.txt: " + e.getMessage(), e);
        }

        try {
            loadLabels(context);
        } catch (Exception e) {
            Log.e(TAG, "Error loading labels.txt: " + e.getMessage(), e);
        }

        try {
            loadNormalization(context);
        } catch (Exception e) {
            Log.e(TAG, "Error loading normalization.json: " + e.getMessage(), e);
        }
    }

    public static synchronized ChatNlu getInstance(Context context) {
        if (instance == null && context != null) {
            instance = new ChatNlu(context.getApplicationContext());
        }
        return instance;
    }

    private MappedByteBuffer loadModelFile(Context context) throws IOException {
        AssetFileDescriptor fileDescriptor = context.getAssets().openFd(MODEL_FILE);
        FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
        FileChannel fileChannel = inputStream.getChannel();
        long startOffset = fileDescriptor.getStartOffset();
        long declaredLength = fileDescriptor.getDeclaredLength();
        MappedByteBuffer buffer = fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
        fileDescriptor.close();
        return buffer;
    }

    private void loadVocab(Context context) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(context.getAssets().open(VOCAB_FILE), StandardCharsets.UTF_8));
        String line;
        int id = 0;
        while ((line = reader.readLine()) != null) {
            vocabMap.put(line.trim(), id++);
        }
        reader.close();
    }

    private void loadLabels(Context context) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(context.getAssets().open(LABELS_FILE), StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            String label = line.trim();
            if (!label.isEmpty()) {
                labels.add(label);
            }
        }
        reader.close();
    }

    private void loadNormalization(Context context) throws IOException {
        InputStream is = context.getAssets().open(NORM_FILE);
        int size = is.available();
        byte[] buffer = new byte[size];
        is.read(buffer);
        is.close();
        String jsonStr = new String(buffer, StandardCharsets.UTF_8);
        Gson gson = new Gson();
        normConfig = gson.fromJson(jsonStr, NormalizationConfig.class);
    }

    public NluResult analyze(String text) {
        NluResult result = new NluResult();
        if (text == null || text.trim().isEmpty() || interpreter == null || labels.isEmpty()) {
            return result;
        }

        int maxLen = normConfig != null ? normConfig.max_len : 32;
        int padId = normConfig != null ? normConfig.pad_id : 0;
        int unknownId = normConfig != null ? normConfig.unknown_id : 1;
        Map<String, String> spellingMap = normConfig != null ? normConfig.spelling_map : new HashMap<>();

        // 1. Preprocessing as per integration notes
        String processed = text.toLowerCase(Locale.ROOT);
        processed = processed.replaceAll("[^a-z0-9\\s]", " ");
        processed = processed.replaceAll("\\s+", " ").trim();

        String[] rawTokens = processed.isEmpty() ? new String[0] : processed.split("\\s+");
        int[] tokenIds = new int[maxLen];
        for (int i = 0; i < maxLen; i++) {
            tokenIds[i] = padId;
        }

        int count = Math.min(rawTokens.length, maxLen);
        for (int i = 0; i < count; i++) {
            String token = rawTokens[i];
            if (spellingMap.containsKey(token)) {
                token = spellingMap.get(token);
            }
            if (vocabMap.containsKey(token)) {
                tokenIds[i] = vocabMap.get(token);
            } else {
                tokenIds[i] = unknownId;
            }
        }

        int[][] input = new int[1][maxLen];
        System.arraycopy(tokenIds, 0, input[0], 0, maxLen);

        float[][] output = new float[1][labels.size()];

        try {
            interpreter.run(input, output);
        } catch (Exception e) {
            Log.e(TAG, "Error running TFLite sequence model: " + e.getMessage(), e);
            return result;
        }

        float maxProb = -1.0f;
        String bestIntent = labels.get(0);

        for (int i = 0; i < labels.size(); i++) {
            String intent = labels.get(i);
            float prob = output[0][i];
            result.intentProbabilities.put(intent, prob);
            if (prob > maxProb) {
                maxProb = prob;
                bestIntent = intent;
            }
        }

        result.topIntent = bestIntent;
        result.intentConfidence = maxProb;

        Log.d(TAG, "NLU Text: '" + text + "' | Intent: " + bestIntent + " (Conf: " + maxProb + ")");
        return result;
    }

    public void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
        instance = null;
    }
}

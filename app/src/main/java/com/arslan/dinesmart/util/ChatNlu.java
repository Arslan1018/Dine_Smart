package com.arslan.dinesmart.util;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.util.Log;

import com.google.gson.Gson;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ChatNlu {

    private static final String TAG = "DineSmart";
    private static final String MODEL_FILE = "chat_nlu.tflite";
    private static final String META_FILE = "chat_nlu_meta.json";

    private static ChatNlu instance;

    private Interpreter interpreter;
    private MetaData metaData;

    public static class MetaData {
        public List<String> intents;
        public List<String> attrs;
        public int n_feat = 4096;
        public List<Integer> ngrams;
        public float threshold = 0.5f;
        public float min_intent_conf = 0.5f;
    }

    public static class NluResult {
        public String topIntent = "OTHER";
        public float intentConfidence = 0.0f;
        public Map<String, Float> intentProbabilities = new HashMap<>();
        public Map<String, Float> attrProbabilities = new HashMap<>();
        public Set<String> activeAttrs = new HashSet<>();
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
            loadMetadata(context);
        } catch (Exception e) {
            Log.e(TAG, "Error loading chat_nlu metadata: " + e.getMessage(), e);
        }
    }

    public static synchronized ChatNlu getInstance(Context context) {
        if (instance == null && context != null) {
            instance = new ChatNlu(context.getApplicationContext());
        }
        return instance;
    }

    public MetaData getMetaData() {
        return metaData;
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

    private void loadMetadata(Context context) throws IOException {
        InputStream is = context.getAssets().open(META_FILE);
        int size = is.available();
        byte[] buffer = new byte[size];
        int readBytes = is.read(buffer);
        is.close();

        if (readBytes > 0) {
            String jsonStr = new String(buffer, 0, readBytes, StandardCharsets.UTF_8);
            Gson gson = new Gson();
            this.metaData = gson.fromJson(jsonStr, MetaData.class);
        }
    }

    public NluResult analyze(String text) {
        NluResult result = new NluResult();
        if (text == null || text.trim().isEmpty()) {
            return result;
        }

        float[] inputFeatures = extractFeatures(text);

        if (interpreter == null || metaData == null) {
            Log.w(TAG, "ChatNlu TFLite interpreter or metadata is null.");
            return result;
        }

        float[][] input = new float[1][4096];
        System.arraycopy(inputFeatures, 0, input[0], 0, 4096);

        float[][] output = new float[1][18]; // 8 intents + 10 attrs

        try {
            interpreter.run(input, output);
        } catch (Exception e) {
            Log.e(TAG, "Error running TFLite ChatNlu interpreter: " + e.getMessage(), e);
            return result;
        }

        // Parse 8 Intent Probabilities (indexes 0 to 7)
        List<String> intentNames = metaData.intents;
        float maxProb = -1.0f;
        String bestIntent = "OTHER";

        List<Map.Entry<String, Float>> intentList = new ArrayList<>();

        if (intentNames != null) {
            for (int i = 0; i < Math.min(8, intentNames.size()); i++) {
                String intentName = intentNames.get(i);
                float prob = output[0][i];
                result.intentProbabilities.put(intentName, prob);
                intentList.add(new AbstractMap.SimpleEntry<>(intentName, prob));

                if (prob > maxProb) {
                    maxProb = prob;
                    bestIntent = intentName;
                }
            }
        }

        result.topIntent = bestIntent;
        result.intentConfidence = maxProb;

        // Parse 10 Attribute Probabilities (indexes 8 to 17)
        List<String> attrNames = metaData.attrs;
        float thresh = metaData.threshold > 0 ? metaData.threshold : 0.5f;

        if (attrNames != null) {
            for (int i = 0; i < Math.min(10, attrNames.size()); i++) {
                String attrName = attrNames.get(i);
                float prob = output[0][8 + i];
                result.attrProbabilities.put(attrName, prob);
                if (prob >= thresh) {
                    result.activeAttrs.add(attrName);
                }
            }
        }

        // Log top-3 intents and active attributes
        intentList.sort((e1, e2) -> Float.compare(e2.getValue(), e1.getValue()));
        StringBuilder top3Log = new StringBuilder();
        for (int i = 0; i < Math.min(3, intentList.size()); i++) {
            top3Log.append(intentList.get(i).getKey()).append(": ").append(String.format(Locale.US, "%.3f", intentList.get(i).getValue())).append(", ");
        }

        Log.d(TAG, "NLU Text: '" + text + "' | Top Intents: [" + top3Log + "] | Active Attrs (>= " + thresh + "): " + result.activeAttrs);

        return result;
    }

    public static float[] extractFeatures(String text) {
        String t = " " + text.toLowerCase(Locale.ROOT)
                .replaceAll("[0-9]+", "0")
                .replaceAll("[^a-z0 ]", " ")
                .replaceAll("\\s+", " ")
                .trim() + " ";

        float[] v = new float[4096];
        byte[] bytes = t.getBytes(StandardCharsets.UTF_8);

        for (int n = 2; n <= 4; n++) {
            for (int i = 0; i + n <= t.length(); i++) {
                long h = 2166136261L;
                for (int bIdx = i; bIdx < i + n; bIdx++) {
                    h ^= (bytes[bIdx] & 0xFF);
                    h = (h * 16777619L) & 0xFFFFFFFFL;
                }
                v[(int) (h % 4096)] += 1.0f;
            }
        }

        for (int i = 0; i < 4096; i++) {
            v[i] = (float) Math.log1p(v[i]);
        }

        return v;
    }

    public void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
        instance = null;
    }
}
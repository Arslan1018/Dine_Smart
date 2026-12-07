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
import java.util.HashMap;
import java.util.Map;

public class DemandPredictor {

    private static final String TAG = "DineSmart";
    private static final String MODEL_FILE = "demand_model.tflite";
    private static final String META_FILE = "demand_meta.json";

    private Interpreter interpreter;
    private Map<String, Double> dishMean = new HashMap<>();
    private double defaultMean = 6.3;

    public DemandPredictor(Context context) {
        try {
            MappedByteBuffer tfliteModel = loadModelFile(context);
            if (tfliteModel != null) {
                interpreter = new Interpreter(tfliteModel);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading TFLite model: " + e.getMessage(), e);
        }

        try {
            loadMetadata(context);
        } catch (Exception e) {
            Log.e(TAG, "Error loading demand metadata: " + e.getMessage(), e);
        }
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
            MetaData meta = gson.fromJson(jsonStr, MetaData.class);
            if (meta != null) {
                this.defaultMean = meta.default_mean;
                if (meta.dish_mean != null) {
                    this.dishMean = meta.dish_mean;
                }
            }
        }
    }

    private static class MetaData {
        public Map<String, Double> dish_mean;
        public double default_mean;
    }

    public float predict(String dishId, int dayOfWeekMonday0, float avgDow4, float lag7, float avg7) {
        if (interpreter == null) {
            Log.e(TAG, "Interpreter is null. Returning avgDow4 fallback for dish: " + dishId);
            return Math.max(0f, avgDow4);
        }

        Double rawDm = dishMean.get(dishId);
        float dm = (float) Math.max(1.0, rawDm != null ? rawDm : defaultMean);

        float[][] input = new float[1][10];
        // Weekday one-hot (Mon=0 .. Sun=6)
        for (int i = 0; i < 7; i++) {
            input[0][i] = (i == dayOfWeekMonday0) ? 1.0f : 0.0f;
        }
        input[0][7] = avgDow4 / dm;
        input[0][8] = lag7 / dm;
        input[0][9] = avg7 / dm;

        float[][] output = new float[1][1];
        try {
            interpreter.run(input, output);
        } catch (Exception e) {
            Log.e(TAG, "Error running TFLite interpreter: " + e.getMessage(), e);
            return Math.max(0f, avgDow4);
        }

        float out = output[0][0];
        return Math.max(0f, avgDow4 + out * dm);
    }

    public float blend(String dishId, int dayOfWeekMonday0, float avgDow4, float lag7, float avg7) {
        float p = predict(dishId, dayOfWeekMonday0, avgDow4, lag7, avg7);
        return 0.5f * p + 0.5f * avgDow4;
    }

    public void close() {
        if (interpreter != null) {
            interpreter.close();
            interpreter = null;
        }
    }
}

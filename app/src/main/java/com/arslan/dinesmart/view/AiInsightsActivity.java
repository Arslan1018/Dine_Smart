package com.arslan.dinesmart.view;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.repository.InsightsRepository;
import com.arslan.dinesmart.util.GeminiAdviceService;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class AiInsightsActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private ProgressBar progressBarLoading, progressBarAdvice;
    private View layoutEmpty, scrollViewContent;

    private BarChart barChartTomorrowTop8;
    private TextView tvAdvice1, tvAdvice2, tvAdvice3;
    private TableLayout tableDemandForecast;

    private InsightsRepository repository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_insights);

        btnBack = findViewById(R.id.btnBack);
        progressBarLoading = findViewById(R.id.progressBarLoading);
        progressBarAdvice = findViewById(R.id.progressBarAdvice);
        layoutEmpty = findViewById(R.id.layoutEmpty);
        scrollViewContent = findViewById(R.id.scrollViewContent);

        barChartTomorrowTop8 = findViewById(R.id.barChartTomorrowTop8);
        tvAdvice1 = findViewById(R.id.tvAdvice1);
        tvAdvice2 = findViewById(R.id.tvAdvice2);
        tvAdvice3 = findViewById(R.id.tvAdvice3);
        tableDemandForecast = findViewById(R.id.tableDemandForecast);

        btnBack.setOnClickListener(v -> finish());

        setupBarChartConfig();

        repository = new InsightsRepository();
        loadInsightsData();
    }

    private void setupBarChartConfig() {
        int textColor = Color.parseColor("#374151");
        int noDataTextColor = Color.parseColor("#9CA3AF");

        barChartTomorrowTop8.getDescription().setEnabled(false);
        barChartTomorrowTop8.setNoDataText("No forecast data available");
        barChartTomorrowTop8.setNoDataTextColor(noDataTextColor);
        barChartTomorrowTop8.getLegend().setEnabled(false);

        XAxis xAxis = barChartTomorrowTop8.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setTextColor(textColor);
        xAxis.setGranularity(1f);

        barChartTomorrowTop8.getAxisLeft().setTextColor(textColor);
        barChartTomorrowTop8.getAxisLeft().setDrawGridLines(true);
        barChartTomorrowTop8.getAxisLeft().setAxisMinimum(0f);
        barChartTomorrowTop8.getAxisRight().setEnabled(false);
    }

    private void loadInsightsData() {
        progressBarLoading.setVisibility(View.VISIBLE);
        layoutEmpty.setVisibility(View.GONE);
        scrollViewContent.setVisibility(View.GONE);

        repository.predictNextWeek(this, new InsightsRepository.InsightsCallback() {
            @Override
            public void onSuccess(InsightsRepository.PredictionResult result) {
                if (result == null || result.predictions == null || result.predictions.isEmpty()) {
                    progressBarLoading.setVisibility(View.GONE);
                    layoutEmpty.setVisibility(View.VISIBLE);
                    return;
                }

                progressBarLoading.setVisibility(View.GONE);
                scrollViewContent.setVisibility(View.VISIBLE);

                populateTomorrowTop8Chart(result);
                populateForecastTable(result);
                fetchAndDisplayGeminiAdvice(result);
            }

            @Override
            public void onError(Exception e) {
                progressBarLoading.setVisibility(View.GONE);
                layoutEmpty.setVisibility(View.VISIBLE);
                Toast.makeText(AiInsightsActivity.this, "Error generating AI insights", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static class TomorrowDishItem {
        public String dishName;
        public float tomorrowQty;

        public TomorrowDishItem(String dishName, float tomorrowQty) {
            this.dishName = dishName;
            this.tomorrowQty = tomorrowQty;
        }
    }

    private void populateTomorrowTop8Chart(InsightsRepository.PredictionResult result) {
        List<TomorrowDishItem> itemList = new ArrayList<>();

        for (Map.Entry<String, float[]> entry : result.predictions.entrySet()) {
            String dishId = entry.getKey();
            float[] next7 = entry.getValue();
            String name = result.dishNames.getOrDefault(dishId, dishId);
            float tomorrowQty = (next7 != null && next7.length > 0) ? next7[0] : 0f;

            itemList.add(new TomorrowDishItem(name, tomorrowQty));
        }

        itemList.sort((a, b) -> Float.compare(b.tomorrowQty, a.tomorrowQty));

        List<BarEntry> barEntries = new ArrayList<>();
        List<String> dishLabels = new ArrayList<>();

        int topLimit = Math.min(8, itemList.size());
        for (int i = 0; i < topLimit; i++) {
            TomorrowDishItem item = itemList.get(i);
            barEntries.add(new BarEntry(i, Math.round(item.tomorrowQty)));
            dishLabels.add(item.dishName);
        }

        BarDataSet dataSet = new BarDataSet(barEntries, "Tomorrow Predicted Qty");
        dataSet.setColor(Color.parseColor("#7C3AED"));
        dataSet.setValueTextColor(Color.parseColor("#374151"));
        dataSet.setValueTextSize(10f);
        dataSet.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                return String.valueOf(Math.round(value));
            }
        });

        BarData barData = new BarData(dataSet);
        barData.setBarWidth(0.5f);
        barChartTomorrowTop8.setData(barData);
        barChartTomorrowTop8.getXAxis().setValueFormatter(new IndexAxisValueFormatter(dishLabels));
        barChartTomorrowTop8.animateY(500);
        barChartTomorrowTop8.invalidate();
    }

    private void fetchAndDisplayGeminiAdvice(InsightsRepository.PredictionResult result) {
        if (progressBarAdvice != null) progressBarAdvice.setVisibility(View.VISIBLE);

        List<GeminiAdviceService.DemandChangeItem> changeItems = new ArrayList<>();

        for (Map.Entry<String, float[]> entry : result.predictions.entrySet()) {
            String dishId = entry.getKey();
            float[] next7 = entry.getValue();
            String name = result.dishNames.getOrDefault(dishId, dishId);

            Float pastAvgVal = result.historicalAvg != null ? result.historicalAvg.get(dishId) : null;
            float pastAvg = pastAvgVal != null ? pastAvgVal : 0f;

            float sumNext7 = 0;
            if (next7 != null) {
                for (float v : next7) sumNext7 += v;
            }
            float predictedNextWeekAvg = (next7 != null && next7.length > 0) ? (sumNext7 / next7.length) : 0f;

            changeItems.add(new GeminiAdviceService.DemandChangeItem(name, pastAvg, predictedNextWeekAvg));
        }

        // Sort by absolute change magnitude descending
        changeItems.sort((a, b) -> Float.compare(Math.abs(b.change), Math.abs(a.change)));

        List<GeminiAdviceService.DemandChangeItem> top5Changes = new ArrayList<>();
        int limit = Math.min(5, changeItems.size());
        for (int i = 0; i < limit; i++) {
            top5Changes.add(changeItems.get(i));
        }

        GeminiAdviceService.fetchAdvice(top5Changes, adviceLines -> {
            if (progressBarAdvice != null) progressBarAdvice.setVisibility(View.GONE);

            if (adviceLines != null && !adviceLines.isEmpty()) {
                tvAdvice1.setText(adviceLines.get(0));
                if (adviceLines.size() > 1) tvAdvice2.setText(adviceLines.get(1));
                if (adviceLines.size() > 2) tvAdvice3.setText(adviceLines.get(2));
            }
        });
    }

    private void populateForecastTable(InsightsRepository.PredictionResult result) {
        tableDemandForecast.removeAllViews();

        int headerBg = Color.parseColor("#7C3AED");
        int headerTextColor = Color.WHITE;
        int rowEvenBg = Color.parseColor("#FFFFFF");
        int rowOddBg = Color.parseColor("#F3F4F6");
        int textColor = Color.parseColor("#1F2937");

        // Header Row
        TableRow headerRow = new TableRow(this);
        headerRow.setBackgroundColor(headerBg);
        headerRow.setPadding(8, 12, 8, 12);

        TextView tvHeaderDish = createTableCell("Dish Name", headerTextColor, true);
        tvHeaderDish.setMinWidth(280);
        headerRow.addView(tvHeaderDish);

        List<String> dayLabels = result.dateLabels != null ? result.dateLabels : Collections.emptyList();
        for (int i = 0; i < 7; i++) {
            String label = (i < dayLabels.size()) ? dayLabels.get(i) : ("Day " + (i + 1));
            TextView tvHeaderDay = createTableCell(label, headerTextColor, true);
            tvHeaderDay.setMinWidth(160);
            tvHeaderDay.setGravity(Gravity.CENTER);
            headerRow.addView(tvHeaderDay);
        }

        tableDemandForecast.addView(headerRow);

        // Content Rows per Dish
        int rowIndex = 0;
        for (Map.Entry<String, float[]> entry : result.predictions.entrySet()) {
            String dishId = entry.getKey();
            float[] next7 = entry.getValue();
            String name = result.dishNames.getOrDefault(dishId, dishId);

            TableRow row = new TableRow(this);
            row.setBackgroundColor(rowIndex % 2 == 0 ? rowEvenBg : rowOddBg);
            row.setPadding(8, 10, 8, 10);

            TextView tvName = createTableCell(name, textColor, false);
            tvName.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            row.addView(tvName);

            if (next7 != null) {
                for (float val : next7) {
                    int rounded = Math.round(val);
                    TextView tvVal = createTableCell(String.valueOf(rounded), textColor, false);
                    tvVal.setGravity(Gravity.CENTER);
                    row.addView(tvVal);
                }
            }

            tableDemandForecast.addView(row);
            rowIndex++;
        }
    }

    private TextView createTableCell(String text, int textColor, boolean isBold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(textColor);
        tv.setTextSize(13f);
        tv.setPadding(12, 10, 12, 10);
        if (isBold) {
            tv.setTypeface(null, Typeface.BOLD);
        }
        return tv;
    }
}

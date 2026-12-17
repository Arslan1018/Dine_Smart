package com.arslan.dinesmart.view;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.arslan.dinesmart.R;
import com.arslan.dinesmart.util.PdfReportGenerator;
import com.arslan.dinesmart.viewmodel.SalesViewModel;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.XAxis;

import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.google.android.material.button.MaterialButtonToggleGroup;

public class SalesDashboardActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private ProgressBar progressBarLoading;
    private View layoutEmpty, scrollViewContent;

    private TextView tvTodaySales, tvMonthSales, tvMonthOrders, tvAvgOrderValue;

    private MaterialButtonToggleGroup toggleTrendGroup;
    private LineChart lineChartTrend;
    private BarChart barChartTopDishes;
    private BarChart barChartDayOfWeek;

    private SalesViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sales_dashboard);

        btnBack = findViewById(R.id.btnBack);
        progressBarLoading = findViewById(R.id.progressBarLoading);
        layoutEmpty = findViewById(R.id.layoutEmpty);
        scrollViewContent = findViewById(R.id.scrollViewContent);

        tvTodaySales = findViewById(R.id.tvTodaySales);
        tvMonthSales = findViewById(R.id.tvMonthSales);
        tvMonthOrders = findViewById(R.id.tvMonthOrders);
        tvAvgOrderValue = findViewById(R.id.tvAvgOrderValue);

        toggleTrendGroup = findViewById(R.id.toggleTrendGroup);
        lineChartTrend = findViewById(R.id.lineChartTrend);
        barChartTopDishes = findViewById(R.id.barChartTopDishes);
        barChartDayOfWeek = findViewById(R.id.barChartDayOfWeek);

        btnBack.setOnClickListener(v -> finish());

        ImageButton btnExportPdf = findViewById(R.id.btnExportPdf);
        btnExportPdf.setOnClickListener(v -> {
            PdfReportGenerator.generateSalesAndProjectReport(
                    this,
                    viewModel.getTodaySales().getValue() != null ? viewModel.getTodaySales().getValue() : 0.0,
                    viewModel.getMonthSales().getValue() != null ? viewModel.getMonthSales().getValue() : 0.0,
                    viewModel.getMonthOrdersCount().getValue() != null ? viewModel.getMonthOrdersCount().getValue() : 0,
                    viewModel.getAvgOrderValue().getValue() != null ? viewModel.getAvgOrderValue().getValue() : 0.0,
                    viewModel.getCachedOrders()
            );
        });

        setupChartsConfig();

        viewModel = new ViewModelProvider(this).get(SalesViewModel.class);

        observeViewModel();

        toggleTrendGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                viewModel.setTrendMode(checkedId == R.id.btnToggleDaily);
            }
        });
    }

    private void setupChartsConfig() {
        int textColor = Color.parseColor("#374151");
        int noDataTextColor = Color.parseColor("#9CA3AF");

        // Config LineChart Trend
        lineChartTrend.getDescription().setEnabled(false);
        lineChartTrend.setNoDataText("No trend data available");
        lineChartTrend.setNoDataTextColor(noDataTextColor);
        lineChartTrend.getLegend().setTextColor(textColor);

        XAxis lineX = lineChartTrend.getXAxis();
        lineX.setPosition(XAxis.XAxisPosition.BOTTOM);
        lineX.setDrawGridLines(false);
        lineX.setTextColor(textColor);
        lineX.setGranularity(1f);

        lineChartTrend.getAxisLeft().setTextColor(textColor);
        lineChartTrend.getAxisLeft().setDrawGridLines(true);
        lineChartTrend.getAxisRight().setEnabled(false);

        // Config BarChart Top Dishes
        setupBarChartConfig(barChartTopDishes, textColor, noDataTextColor);

        // Config BarChart Day of Week
        setupBarChartConfig(barChartDayOfWeek, textColor, noDataTextColor);
    }

    private void setupBarChartConfig(BarChart barChart, int textColor, int noDataTextColor) {
        barChart.getDescription().setEnabled(false);
        barChart.setNoDataText("No data available");
        barChart.setNoDataTextColor(noDataTextColor);
        barChart.getLegend().setEnabled(false);

        XAxis xAxis = barChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setTextColor(textColor);
        xAxis.setGranularity(1f);

        barChart.getAxisLeft().setTextColor(textColor);
        barChart.getAxisLeft().setDrawGridLines(true);
        barChart.getAxisLeft().setAxisMinimum(0f);
        barChart.getAxisRight().setEnabled(false);
    }

    private void observeViewModel() {
        viewModel.getIsLoading().observe(this, isLoading -> {
            if (isLoading != null && isLoading) {
                progressBarLoading.setVisibility(View.VISIBLE);
                layoutEmpty.setVisibility(View.GONE);
                scrollViewContent.setVisibility(View.GONE);
            } else {
                progressBarLoading.setVisibility(View.GONE);
            }
        });

        viewModel.getIsEmpty().observe(this, isEmpty -> {
            if (isEmpty != null && isEmpty) {
                layoutEmpty.setVisibility(View.VISIBLE);
                scrollViewContent.setVisibility(View.GONE);
            } else {
                layoutEmpty.setVisibility(View.GONE);
                scrollViewContent.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getTodaySales().observe(this, amount -> {
            tvTodaySales.setText("Rs " + (amount != null ? amount.intValue() : 0));
        });

        viewModel.getMonthSales().observe(this, amount -> {
            tvMonthSales.setText("Rs " + (amount != null ? amount.intValue() : 0));
        });

        viewModel.getMonthOrdersCount().observe(this, count -> {
            tvMonthOrders.setText(String.valueOf(count != null ? count : 0));
        });

        viewModel.getAvgOrderValue().observe(this, amount -> {
            tvAvgOrderValue.setText("Rs " + (amount != null ? amount.intValue() : 0));
        });

        viewModel.getTrendChartData().observe(this, data -> {
            if (data == null || data.entries == null || data.entries.isEmpty()) {
                lineChartTrend.clear();
                lineChartTrend.invalidate();
                return;
            }

            LineDataSet dataSet = new LineDataSet(data.entries, data.isDaily ? "Daily Revenue (Rs)" : "Monthly Revenue (Rs)");
            dataSet.setColor(Color.parseColor("#E8590C"));
            dataSet.setCircleColor(Color.parseColor("#E8590C"));
            dataSet.setLineWidth(2.5f);
            dataSet.setCircleRadius(4f);
            dataSet.setDrawCircleHole(false);
            dataSet.setValueTextColor(Color.parseColor("#374151"));
            dataSet.setValueTextSize(10f);

            LineData lineData = new LineData(dataSet);
            lineChartTrend.setData(lineData);
            lineChartTrend.getXAxis().setValueFormatter(new IndexAxisValueFormatter(data.xLabels));
            lineChartTrend.animateY(500);
            lineChartTrend.invalidate();
        });

        viewModel.getTopDishesData().observe(this, data -> {
            if (data == null || data.entries == null || data.entries.isEmpty()) {
                barChartTopDishes.clear();
                barChartTopDishes.invalidate();
                return;
            }

            BarDataSet dataSet = new BarDataSet(data.entries, "Quantity Sold");
            dataSet.setColor(Color.parseColor("#E8590C"));
            dataSet.setValueTextColor(Color.parseColor("#374151"));
            dataSet.setValueTextSize(10f);
            dataSet.setValueFormatter(new ValueFormatter() {
                @Override
                public String getFormattedValue(float value) {
                    return String.valueOf((int) value);
                }
            });

            BarData barData = new BarData(dataSet);
            barData.setBarWidth(0.5f);
            barChartTopDishes.setData(barData);
            barChartTopDishes.getXAxis().setValueFormatter(new IndexAxisValueFormatter(data.dishNames));
            barChartTopDishes.animateY(500);
            barChartTopDishes.invalidate();
        });

        viewModel.getDayOfWeekData().observe(this, data -> {
            if (data == null || data.entries == null || data.entries.isEmpty()) {
                barChartDayOfWeek.clear();
                barChartDayOfWeek.invalidate();
                return;
            }

            BarDataSet dataSet = new BarDataSet(data.entries, "Orders");
            dataSet.setColor(Color.parseColor("#2563EB"));
            dataSet.setValueTextColor(Color.parseColor("#374151"));
            dataSet.setValueTextSize(10f);
            dataSet.setValueFormatter(new ValueFormatter() {
                @Override
                public String getFormattedValue(float value) {
                    return String.valueOf((int) value);
                }
            });

            BarData barData = new BarData(dataSet);
            barData.setBarWidth(0.5f);
            barChartDayOfWeek.setData(barData);
            barChartDayOfWeek.getXAxis().setValueFormatter(new IndexAxisValueFormatter(data.dayLabels));
            barChartDayOfWeek.animateY(500);
            barChartDayOfWeek.invalidate();
        });
    }
}
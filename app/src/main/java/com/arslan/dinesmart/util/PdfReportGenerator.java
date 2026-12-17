package com.arslan.dinesmart.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.os.Environment;
import android.widget.Toast;

import com.arslan.dinesmart.model.Order;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class PdfReportGenerator {

    public static void generateSalesAndProjectReport(Context context, double todaySales, double monthSales, int monthOrders, double avgOrderValue, List<Order> orders) {
        PdfDocument document = new PdfDocument();
        PdfDocument.PageInfo pageInfo1 = new PdfDocument.PageInfo.Builder(595, 842, 1).create(); // A4 size
        PdfDocument.PageInfo pageInfo2 = new PdfDocument.PageInfo.Builder(595, 842, 2).create(); // A4 size page 2

        // ================= PAGE 1 =================
        PdfDocument.Page page1 = document.startPage(pageInfo1);
        Canvas canvas1 = page1.getCanvas();
        Paint paint = new Paint();
        paint.setColor(Color.BLACK);

        // Title
        paint.setTextSize(20);
        paint.setFakeBoldText(true);
        canvas1.drawText("Dine Smart - Project, Analytics & Report", 40, 45, paint);

        // Subtitle / Date
        paint.setTextSize(11);
        paint.setFakeBoldText(false);
        paint.setColor(Color.DKGRAY);
        String dateStr = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date());
        canvas1.drawText("Generated on: " + dateStr, 40, 65, paint);

        // Divider
        paint.setColor(Color.LTGRAY);
        canvas1.drawLine(40, 75, 555, 75, paint);

        // Section 1: Metrics
        paint.setColor(Color.BLACK);
        paint.setTextSize(14);
        paint.setFakeBoldText(true);
        canvas1.drawText("1. Executive Summary & Key Metrics", 40, 95, paint);

        paint.setTextSize(11);
        paint.setFakeBoldText(false);
        canvas1.drawText("• Today's Sales: Rs " + String.format(Locale.getDefault(), "%.2f", todaySales), 50, 115, paint);
        canvas1.drawText("• Month's Sales: Rs " + String.format(Locale.getDefault(), "%.2f", monthSales) + " | Orders: " + monthOrders, 50, 132, paint);
        canvas1.drawText("• Average Order Value (AOV): Rs " + String.format(Locale.getDefault(), "%.2f", avgOrderValue), 50, 149, paint);

        // Section 2: Architecture
        paint.setTextSize(14);
        paint.setFakeBoldText(true);
        canvas1.drawText("2. Architecture & Tech Stack", 40, 180, paint);
        paint.setTextSize(11);
        paint.setFakeBoldText(false);
        canvas1.drawText("• Platform: Android (Min SDK 26, Target/Compile SDK 36), Java/Kotlin.", 50, 200, paint);
        canvas1.drawText("• Architecture: MVVM (Model-View-ViewModel) with Material 3 Design System.", 50, 217, paint);
        canvas1.drawText("• Backend: Firebase Firestore (Cloud Database) & Firebase Authentication.", 50, 234, paint);
        canvas1.drawText("• AI & NLU: TensorFlow Lite (.tflite) for NLU & Demand Forecast + Gemini AI Client.", 50, 251, paint);
        canvas1.drawText("• Analytics: MPAndroidChart (Daily/Monthly Trends, Top Dishes, Day of Week).", 50, 268, paint);

        // Section 3: Recent Orders Sample
        paint.setTextSize(14);
        paint.setFakeBoldText(true);
        canvas1.drawText("3. Recent Orders Overview (Sample)", 40, 300, paint);

        paint.setTextSize(10);
        paint.setFakeBoldText(false);
        int y1 = 325;
        int count = 0;
        if (orders != null) {
            for (Order order : orders) {
                if (count >= 8) break;
                String orderSummary = String.format(Locale.getDefault(), "ID: %s | Table: %d | Total: Rs %.2f | Status: %s",
                        order.id != null && order.id.length() > 10 ? order.id.substring(0, 10) + "..." : order.id,
                        order.tableNumber,
                        order.total,
                        order.status != null ? order.status : "Served");
                canvas1.drawText(orderSummary, 50, y1, paint);
                y1 += 20;
                count++;
            }
        }

        paint.setColor(Color.GRAY);
        paint.setTextSize(9);
        canvas1.drawText("Page 1 of 2 - Dine Smart Report", 40, 810, paint);
        document.finishPage(page1);

        // ================= PAGE 2 (VIVA Q&A) =================
        PdfDocument.Page page2 = document.startPage(pageInfo2);
        Canvas canvas2 = page2.getCanvas();
        paint.setColor(Color.BLACK);

        paint.setTextSize(16);
        paint.setFakeBoldText(true);
        canvas2.drawText("4. Important Viva Questions & Answers", 40, 45, paint);

        paint.setTextSize(10);
        int y2 = 75;

        String[][] vivaQA = {
            {"Q1: How are AI/ML models trained and integrated into the app?",
             "A: TFLite models (.tflite) are trained offline on historical restaurant order & intent datasets in Python using TensorFlow.\n" +
             "   They are quantized for mobile efficiency, stored in assets/, and loaded locally at runtime via TFLite Interpreter\n" +
             "   for fast zero-latency on-device inference without cloud server dependency."},

            {"Q2: Explain MVVM Architecture and State Management in Dine Smart.",
             "A: Dine Smart follows MVVM strictly. Models are data classes, Repositories fetch data from Firestore/assets,\n" +
             "   ViewModels hold business logic and survive screen rotations using LiveData, and Views observe LiveData\n" +
             "   to update UI reactively and safely."},

            {"Q3: How does real-time synchronization work with Firebase Firestore?",
             "A: Firestore snapshot listeners (addSnapshotListener) are attached in repositories and views (e.g. StaffHomeActivity).\n" +
             "   When an order is placed, Firestore immediately pushes updates to all active listeners on staff and owner devices,\n" +
             "   enabling real-time table order tracking without manual refreshing."},

            {"Q4: How is sales analytics data consistency maintained across previous weeks?",
             "A: DemoDataGenerator populates 180 days (6 months) of realistic historical orders with peak hours, weekend multipliers,\n" +
             "   and item combo rules. SalesRepository queries the last 180 days (fetchOrdersLast180Days()), feeding MPAndroidChart\n" +
             "   to display continuous, consistent daily and monthly trends."},

            {"Q5: What challenges were faced during implementation and how were they solved?",
             "A: Handling complex multi-month date range aggregations was solved by combining Firestore date queries with ViewModel\n" +
             "   filtering. Offline robustness was achieved via Firestore local caching and local TFLite fallback assets."}
        };

        for (String[] qa : vivaQA) {
            paint.setFakeBoldText(true);
            canvas2.drawText(qa[0], 40, y2, paint);
            y2 += 18;
            paint.setFakeBoldText(false);
            for (String line : qa[1].split("\n")) {
                canvas2.drawText(line, 55, y2, paint);
                y2 += 15;
            }
            y2 += 10;
        }

        paint.setColor(Color.GRAY);
        paint.setTextSize(9);
        canvas2.drawText("Page 2 of 2 - Dine Smart Viva Q&A", 40, 810, paint);
        document.finishPage(page2);

        // Save PDF file
        File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (dir != null && !dir.exists()) {
            dir.mkdirs();
        }
        File file = new File(dir, "DineSmart_Complete_Viva_Report.pdf");

        try {
            document.writeTo(new FileOutputStream(file));
            document.close();
            Toast.makeText(context, "PDF saved to: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            document.close();
            Toast.makeText(context, "Error generating PDF: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}

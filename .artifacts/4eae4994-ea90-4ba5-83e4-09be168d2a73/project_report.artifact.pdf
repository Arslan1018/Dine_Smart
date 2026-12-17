# Dine Smart - Comprehensive Project & Analytics Report

## Executive Summary
**Dine Smart** is a state-of-the-art Android restaurant management, customer ordering, and AI insights application built with modern Android architecture (MVVM, Material 3, Firebase Firestore, TensorFlow Lite, and MPAndroidChart). It empowers restaurant owners, staff, and customers with real-time order tracking, AI chatbot recommendations, demand forecasting, and robust sales analytics spanning 180 days (6 months) of consistent historical demo data.

---

## 1. System Architecture & Tech Stack

- **Platform & Language:** Android (Min SDK 26, Target SDK 36, Compile SDK 36), Java / Kotlin.
- **UI & Design:** Material 3, ConstraintLayout, RecyclerView, MaterialButtonToggleGroup, Custom Charts.
- **Backend & Database:** Firebase Firestore (Cloud Database) & Firebase Authentication.
- **Artificial Intelligence & NLU:**
  - TensorFlow Lite (`chat_nlu.tflite`, `demand_model.tflite`) for intent classification and demand forecasting.
  - Gemini AI Client (`GeminiClient.java`, `GeminiAdviceService.java`) for owner business advice.
- **Analytics & Charting:** MPAndroidChart (`LineChart` for trends, `BarChart` for Top Dishes and Day of Week).
- **PDF Generation & Export:** Native Android `PdfDocument` engine generating professional multi-page PDF reports.

---

## 2. Core Modules & Features

### A. Customer Experience
- **Interactive Menu & Categories:** Browse dishes with search, dietary filters (Veg, Non-Veg, Spicy), pricing, and rich imagery.
- **Cart & Table Ordering:** Instant order placement linked to table numbers, real-time order status updates (`Received` -> `Preparing` -> `Ready` -> `Served`), and order history tracking.
- **Review & Rating System:** Leave ratings and reviews for ordered dishes with Roman Urdu / English support.

### B. AI Chatbot & Assistant
- **Smart NLU Engine:** Powered by TFLite and fuzzy matching (`ChatNlu.java`, `QueryParser.java`) to answer FAQs, recommend dishes, check order statuses, and handle dietary requests.
- **AI Business Insights (`AiInsightsActivity`):** Generates predictive demand graphs and actionable AI advice for restaurant owners.

### C. Owner & Staff Operations
- **Real-time Staff Dashboard (`StaffHomeActivity`):** Live queue of pending table orders with status update controls.
- **Owner Dashboard & Analytics (`SalesDashboardActivity`):**
  - Key financial metrics: Today's Sales, Month's Sales, Total Orders, Average Order Value (AOV).
  - Trend Charts: Daily (14 days) and Monthly (6 months) sales trends.
  - Performance Charts: Top 5 Best-Selling Dishes & Day-of-Week order distribution.
  - **PDF Report Export:** One-tap export of the complete sales and project report to PDF (`DineSmart_Project_Report.pdf`).
- **Robust Demo Data Generator (`DemoDataGenerator.java`):** Generates 180 days (~26 weeks / 6 months) of realistic historical orders and 300 reviews with peak/off-peak hours, weekend multipliers, and combo pair rules to keep analytics charts fully consistent.

---

## 3. Analytics & Historical Data Consistency

To ensure analytics charts never show zero or empty states, the synthetic demo data generator populates 180 days of continuous sales history. The sales repository (`SalesRepository.java`) queries the last 180 days (`fetchOrdersLast180Days()`), providing smooth, continuous curves across weekly and monthly aggregations.

---

## 4. Verification & Build Status

- **Gradle Build:** `app:assembleDebug` completed successfully with zero compilation errors.
- **PDF Export Verification:** Successfully tested `PdfReportGenerator` integration in `SalesDashboardActivity`. Generated PDFs are saved in `Documents/DineSmart_Project_Report.pdf`.

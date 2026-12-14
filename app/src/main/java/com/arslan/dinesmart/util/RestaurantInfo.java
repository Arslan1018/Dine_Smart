package com.arslan.dinesmart.util;

import android.content.Context;
import android.util.Log;

import com.google.gson.Gson;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class RestaurantInfo {

    private static final String TAG = "DineSmart";
    private static final String FACTS_FILE = "restaurant_facts.json";

    public static String NAME = "Spice Garden";
    public static String BOT_NAME = "Sami";
    public static String HOURS = "We are open every day from 12 PM to 12 AM.";
    public static String PAYMENT = "You can pay in cash at the counter. Online payment is not available yet.";
    public static String LOCATION = "Spice Garden, Main Boulevard.";
    public static String WIFI_PASS = "The Wi-Fi network is SpiceGarden_Guest and the password is spice1234.";

    private static Map<String, String> factsMap = new HashMap<>();

    public static void loadFacts(Context context) {
        if (context == null) return;
        try {
            InputStream is = context.getAssets().open(FACTS_FILE);
            int size = is.available();
            byte[] buffer = new byte[size];
            int readBytes = is.read(buffer);
            is.close();

            if (readBytes > 0) {
                String jsonStr = new String(buffer, 0, readBytes, StandardCharsets.UTF_8);
                Gson gson = new Gson();
                Map<String, String> map = gson.fromJson(jsonStr, Map.class);
                if (map != null) {
                    factsMap = map;
                    if (map.containsKey("name")) NAME = map.get("name");
                    if (map.containsKey("bot_name")) BOT_NAME = map.get("bot_name");
                    if (map.containsKey("hours")) HOURS = map.get("hours");
                    if (map.containsKey("payment_methods")) PAYMENT = map.get("payment_methods");
                    if (map.containsKey("location")) LOCATION = map.get("location");
                    if (map.containsKey("wifi_password")) WIFI_PASS = map.get("wifi_password");
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "Error loading restaurant_facts.json: " + e.getMessage());
        }
    }

    public static String getFact(String key) {
        if (key != null && factsMap.containsKey(key)) {
            String val = factsMap.get(key);
            if (val != null && !val.trim().isEmpty()) {
                return val;
            }
        }
        return null;
    }

    public static String getInfoAnswer(String infoTopic, String language) {
        boolean isUr = "UR".equalsIgnoreCase(language) || "roman_urdu".equalsIgnoreCase(language);
        if (infoTopic == null) infoTopic = "UNKNOWN";

        String topicKey = infoTopic.toLowerCase();
        String factValue = getFact(topicKey);
        if (factValue != null && !"WATER".equalsIgnoreCase(infoTopic) && !"TISSUES".equalsIgnoreCase(infoTopic) && !"CUTLERY".equalsIgnoreCase(infoTopic) && !"CLEAN_TABLE".equalsIgnoreCase(infoTopic) && !"CHAIR".equalsIgnoreCase(infoTopic)) {
            return factValue;
        }

        switch (infoTopic.toUpperCase()) {
            case "NAME":
            case "INFO_NAME":
                return isUr ? "Hmare restaurant ka naam " + NAME + " hai!" : "Our restaurant name is " + NAME + "!";

            case "HOURS":
            case "INFO_HOURS":
                return HOURS;

            case "LOCATION":
                return LOCATION;

            case "PAYMENT":
            case "INFO_PAYMENT":
                return PAYMENT;

            case "WATER":
                return isUr ? "Ji zaroor, fresh drinking water available hai! Maine staff ko keh diya hai, pani aap ki table par jald aa jayega."
                            : "Yes, fresh drinking water is available! I've informed our staff to bring water to your table shortly.";

            case "TISSUES":
                return isUr ? "Ji zaroor! Staff ko bata diya hai, tissues aap ki table par jald aa jayenge."
                            : "Sure! I've informed our staff. Tissues will be brought to your table shortly.";

            case "CUTLERY":
            case "SPOON":
                return isUr ? "Ji zaroor! Staff ko bata diya hai, chamach/cutlery aap ki table par jald aa jayegi."
                            : "Sure! Cutlery will be brought to your table shortly.";

            case "CLEAN_TABLE":
                return isUr ? "Ji zaroor! Maine staff ko keh diya hai, wo aap ki table abhi saaf kar denge."
                            : "Sure! Our staff will clean your table right away.";

            case "WASHROOM":
                return getFact("washroom") != null ? getFact("washroom")
                        : (isUr ? "Washroom dining hall ke peeche left side par hai."
                        : "The washrooms are at the back of the dining hall, on the left side.");

            case "AC_REQUEST":
                return getFact("ac_info") != null ? getFact("ac_info")
                        : (isUr ? "Ji zaroor, AC chala diya hai!"
                        : "Sure, our dining area is fully air-conditioned!");

            case "CHAIR":
                return isUr ? "Ji zaroor! Ek extra kursi aap ki table par jald aa jayegi."
                            : "Sure! An extra chair will be brought to your table shortly.";

            case "RESERVATION_SEATING":
            case "RESERVATION":
                return getFact("reservation") != null ? getFact("reservation")
                        : (isUr ? "Hmare paas family hall, outdoor seating, aur table reservation ki sahoolat hai!"
                        : "We offer table reservations, outdoor seating, and a family hall!");

            case "DELIVERY_TAKEAWAY":
            case "DELIVERY":
                return getFact("delivery") != null ? getFact("delivery")
                        : (isUr ? "Hmare paas Takeaway aur Home Delivery available hai!"
                        : "Takeaway & Home Delivery are available!");

            case "FACILITIES":
            case "WIFI":
                return getFact("wifi_password") != null ? getFact("wifi_password")
                        : (isUr ? "Free Wi-Fi available hai! Password: " + WIFI_PASS
                        : "Free Wi-Fi is available! Password: " + WIFI_PASS);

            case "KIDS_FAMILY":
            case "KIDS_ALLOWED":
                return getFact("kids_allowed") != null ? getFact("kids_allowed")
                        : (isUr ? "Bachon aur Family ke liye alag seating area available hai!"
                        : "Children are welcome! We have family seating.");

            case "MANAGER_COMPLAINT":
                return isUr ? "Aap ki feedback ke liye hmare Manager floor par mojood hain!"
                            : "Our Manager is available on the floor to assist you immediately!";

            case "HALAL_FRESH":
            case "HALAL":
                return getFact("halal") != null ? getFact("halal")
                        : (isUr ? "Hmara khana 100% Halal certified hai!" : "All our food is 100% Halal certified!");

            case "TAX_RECEIPT":
            case "TAX":
                return getFact("tax") != null ? getFact("tax")
                        : (isUr ? "Hmari prices me tax included hai." : "All prices include applicable taxes.");

            case "ORDER_STATUS":
                return isUr ? "Aap apna order status real-time me Order Status screen par dekh sakte hain!"
                            : "You can check your real-time order status on the Order Status screen!";

            case "WHO_ARE_YOU":
                return isUr ? "Main " + BOT_NAME + " hoon, " + NAME + " ka AI Waiter!"
                            : "I am " + BOT_NAME + ", your AI Waiter at " + NAME + "!";

            default:
                return isUr ? "Mujhe is ki mukeena maloomat nahi hai, baraye meharbani hmare staff se poochhein."
                            : "I don't have that exact detail, please ask our staff!";
        }
    }
}
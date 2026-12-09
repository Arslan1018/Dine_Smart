package com.arslan.dinesmart.util;

public class RestaurantInfo {

    public static final String NAME = "Spice Garden";
    public static final String BOT_NAME = "Sami";
    public static final String HOURS = "12 PM to 12 AM, daily";
    public static final String PAYMENT = "cash at the counter (online payment is not available yet)";

    public static String getInfoAnswer(String infoTopic, String language) {
        boolean isUr = "UR".equalsIgnoreCase(language) || "roman_urdu".equalsIgnoreCase(language);
        if (infoTopic == null) infoTopic = "UNKNOWN";

        switch (infoTopic.toUpperCase()) {
            case "NAME":
                return isUr ? "Hmare restaurant ka naam " + NAME + " hai!" : "Our restaurant name is " + NAME + "!";
            case "HOURS":
                return isUr ? NAME + " daily " + HOURS + " tak khula hota hai." : NAME + " is open " + HOURS + ".";
            case "PAYMENT":
                return isUr ? "Hmare paas payment " + PAYMENT + "." : "Payment mode is " + PAYMENT + ".";
            case "ORDER_STATUS":
                return isUr ? "Aap apna order status Order Status screen par dekh sakte hain!" : "You can check your real-time order status on the Order Status screen!";
            case "WHO_ARE_YOU":
                return isUr ? "Main " + BOT_NAME + " hoon, " + NAME + " ka AI Waiter!" : "I am " + BOT_NAME + ", your AI Waiter at " + NAME + "!";
            default:
                return isUr ? "Mujhe is ki maloomat nahi hai, baraye meharbani hmare staff se poochhein." : "I don't have that information, please ask our staff.";
        }
    }
}
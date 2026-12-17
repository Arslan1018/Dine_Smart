package com.arslan.dinesmart.util;

public class RestaurantInfo {

    public static final String NAME = "Spice Garden";
    public static final String BOT_NAME = "Sami";
    public static final String HOURS = "12 PM to 12 AM, daily (Open on Sundays)";
    public static final String PAYMENT = "Cash at counter, Credit/Debit Cards, JazzCash, and Easypaisa";
    public static final String LOCATION = "Main Food Street, F-7 Markaz, Islamabad (Free parking available)";
    public static final String WIFI_PASS = "SpiceGardenGuest";

    public static String getInfoAnswer(String infoTopic, String language) {
        boolean isUr = "UR".equalsIgnoreCase(language) || "roman_urdu".equalsIgnoreCase(language);
        if (infoTopic == null) infoTopic = "UNKNOWN";

        switch (infoTopic.toUpperCase()) {
            case "NAME":
            case "INFO_NAME":
                return isUr ? "Hmare restaurant ka naam " + NAME + " hai!" : "Our restaurant name is " + NAME + "!";

            case "HOURS":
            case "INFO_HOURS":
                return isUr ? NAME + " daily " + HOURS + " khula hota hai." : NAME + " is open " + HOURS + ".";

            case "LOCATION":
                return isUr ? "Hmara restaurant " + LOCATION + " par waqia hai." : "We are located at " + LOCATION + ".";

            case "PAYMENT":
            case "INFO_PAYMENT":
                return isUr ? "Hmare paas payment " + PAYMENT + " se accept hoti hai." : "We accept " + PAYMENT + ".";

            case "RESERVATION_SEATING":
                return isUr ? "Hmare paas family hall, outdoor seating, aur table reservation ki sahoolat hai! Booking ke liye hmare staff se raabta karein."
                            : "We offer table reservations, outdoor seating, and a dedicated family hall! Ask our staff to reserve a table.";

            case "DELIVERY_TAKEAWAY":
                return isUr ? "Hmare paas Takeaway aur 5km radius me Home Delivery available hai (~30 mins delivery time)!"
                            : "Takeaway & Home Delivery (within 5km) are available! Delivery time is around 30 minutes.";

            case "FACILITIES":
                return isUr ? "Hmare paas Washroom, AC, Prayer area, aur Free Wi-Fi available hai (Password: " + WIFI_PASS + ")!"
                            : "Washroom, AC, Prayer area, and Free Wi-Fi are available! (Wi-Fi password: " + WIFI_PASS + ")";

            case "KIDS_FAMILY":
                return isUr ? "Bachon aur Family ke liye alag seating area available hai! Birthday celebrations aur own cake allow hain."
                            : "We have family seating, kids-friendly options, and allow birthday celebrations & own cakes!";

            case "MANAGER_COMPLAINT":
                return isUr ? "Aap ki service ya bill feedback ke liye hmare Manager floor par mojood hain, wo zaroor aap ki madad karein ge!"
                            : "Our Manager is available on the floor to assist you immediately with any service or billing feedback!";

            case "HALAL_FRESH":
                return isUr ? "Hmara tamaam khana 100% Halal certified aur daily fresh prepare hota hai!"
                            : "All our food is 100% Halal certified and prepared fresh daily!";

            case "TAX_RECEIPT":
                return isUr ? "Hmari prices me tax included hai aur har order ke sath printed receipt milti hai."
                            : "All prices include applicable taxes, and a printed receipt is provided with every order.";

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
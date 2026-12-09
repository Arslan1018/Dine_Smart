package com.arslan.dinesmart.model;

import java.util.ArrayList;
import java.util.List;

public class ChatQuery {
    public String intent; // GREETING, RECOMMEND, POPULAR, INFO, OTHER
    public String infoTopic; // NAME, HOURS, PAYMENT, ORDER_STATUS, WHO_ARE_YOU, UNKNOWN
    public Integer maxPrice;
    public Integer minPrice;
    public boolean budgetIsTotal;
    public boolean vegOnly;
    public String spice; // HOT, MILD, NONE
    public List<String> categories;
    public List<String> include; // food words the dish must match
    public List<String> exclude; // e.g. "no chicken", "bina gosht"
    public Integer people;
    public String sortBy; // CHEAPEST, POPULAR, NONE
    public String language; // EN, UR

    public ChatQuery() {
        this.intent = "RECOMMEND";
        this.infoTopic = "UNKNOWN";
        this.budgetIsTotal = false;
        this.vegOnly = false;
        this.spice = "NONE";
        this.categories = new ArrayList<>();
        this.include = new ArrayList<>();
        this.exclude = new ArrayList<>();
        this.sortBy = "NONE";
        this.language = "EN";
    }
}
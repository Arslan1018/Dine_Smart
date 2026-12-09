package com.arslan.dinesmart.util;

import com.arslan.dinesmart.model.ChatQuery;
import com.arslan.dinesmart.model.Dish;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RecommendationEngine {

    public static class Result {
        public List<Dish> dishes;
        public String status; // OK, NOTHING_UNDER_BUDGET, ITEM_NOT_ON_MENU, NO_MATCH

        public Result(List<Dish> dishes, String status) {
            this.dishes = dishes != null ? dishes : new ArrayList<>();
            this.status = status != null ? status : "NO_MATCH";
        }
    }

    public static Result process(List<Dish> availableDishes, ChatQuery query, Map<String, Integer> popularityMap) {
        if (availableDishes == null || availableDishes.isEmpty()) {
            return new Result(Collections.emptyList(), "NO_MATCH");
        }

        if (query == null) {
            query = new ChatQuery();
        }

        // Return empty dishes for Non-Recommendation intents (GREETING, INFO, OTHER)
        if (query.intent != null && ("GREETING".equalsIgnoreCase(query.intent) || "INFO".equalsIgnoreCase(query.intent) || "OTHER".equalsIgnoreCase(query.intent))) {
            return new Result(Collections.emptyList(), "OK");
        }

        // 1. Hard Filter Step: Filter availableDishes by Hard Filters (available, maxPrice, minPrice, vegOnly, exclude, spice)
        List<Dish> hardFiltered = new ArrayList<>();
        for (Dish d : availableDishes) {
            if (d == null || !d.available) continue;

            // Hard Filter: Price (maxPrice & minPrice)
            if (!query.budgetIsTotal) {
                if (query.maxPrice != null && d.price > query.maxPrice) continue;
            }
            if (query.minPrice != null && d.price < query.minPrice) continue;

            // Hard Filter: Veg Only
            if (query.vegOnly && !d.isVeg) continue;

            // Hard Filter: Exclude
            if (query.exclude != null && !query.exclude.isEmpty() && matchesAnyKeyword(d, query.exclude)) continue;

            // Hard Filter: Spice
            if ("HOT".equalsIgnoreCase(query.spice) && d.spiceLevel < 2) continue;
            if ("MILD".equalsIgnoreCase(query.spice) && d.spiceLevel > 1) continue;

            hardFiltered.add(d);
        }

        // Check Hard Filter Budget Failure (NOTHING_UNDER_BUDGET)
        if (query.maxPrice != null && hardFiltered.isEmpty()) {
            // Find up to 2 cheapest available dishes (respecting vegOnly & exclude if set)
            List<Dish> cheapestList = new ArrayList<>();
            for (Dish d : availableDishes) {
                if (d == null || !d.available) continue;
                if (query.vegOnly && !d.isVeg) continue;
                if (query.exclude != null && !query.exclude.isEmpty() && matchesAnyKeyword(d, query.exclude)) continue;
                cheapestList.add(d);
            }
            cheapestList.sort((d1, d2) -> Double.compare(d1.price, d2.price));

            List<Dish> closestOptions = new ArrayList<>();
            for (Dish d : cheapestList) {
                closestOptions.add(d);
                if (closestOptions.size() >= 2) break;
            }

            return new Result(closestOptions, "NOTHING_UNDER_BUDGET");
        }

        // Check Unavailable Item (ITEM_NOT_ON_MENU):
        // If query.include has keywords, check if AT LEAST ONE keyword matches ANY dish in the WHOLE menu
        if (query.include != null && !query.include.isEmpty()) {
            boolean matchesAnyMenuDish = false;
            for (Dish d : availableDishes) {
                if (d != null && countMatches(d, query.include) > 0) {
                    matchesAnyMenuDish = true;
                    break;
                }
            }
            if (!matchesAnyMenuDish) {
                return new Result(Collections.emptyList(), "ITEM_NOT_ON_MENU");
            }
        }

        // 2. Soft Filters Cascade (Categories -> Include)
        List<Dish> currentCandidates = new ArrayList<>(hardFiltered);

        // Soft Filter: Categories
        if (query.categories != null && !query.categories.isEmpty()) {
            List<Dish> catFiltered = new ArrayList<>();
            for (Dish d : currentCandidates) {
                if (d.category != null) {
                    for (String cat : query.categories) {
                        if (d.category.equalsIgnoreCase(cat.trim())) {
                            catFiltered.add(d);
                            break;
                        }
                    }
                }
            }
            if (!catFiltered.isEmpty()) {
                currentCandidates = catFiltered;
            }
        }

        // Soft Filter: Include Keywords
        if (query.include != null && !query.include.isEmpty()) {
            List<Dish> incFiltered = new ArrayList<>();
            for (Dish d : currentCandidates) {
                if (countMatches(d, query.include) > 0) {
                    incFiltered.add(d);
                }
            }
            if (!incFiltered.isEmpty()) {
                currentCandidates = incFiltered;
            }
        }

        if (currentCandidates.isEmpty()) {
            return new Result(Collections.emptyList(), "NO_MATCH");
        }

        // 3. Ranking
        final List<String> includes = query.include;
        final Map<String, Integer> popMap = popularityMap != null ? popularityMap : Collections.emptyMap();
        final String sortBy = query.sortBy != null ? query.sortBy : "NONE";
        final String intent = query.intent != null ? query.intent : "RECOMMEND";

        currentCandidates.sort((d1, d2) -> {
            if ("CHEAPEST".equalsIgnoreCase(sortBy)) {
                return Double.compare(d1.price, d2.price);
            }
            if ("POPULAR".equalsIgnoreCase(sortBy) || "POPULAR".equalsIgnoreCase(intent)) {
                int p1 = d1.id != null ? popMap.getOrDefault(d1.id, 0) : 0;
                int p2 = d2.id != null ? popMap.getOrDefault(d2.id, 0) : 0;
                if (p1 != p2) return Integer.compare(p2, p1);
            }

            int match1 = countMatches(d1, includes);
            int match2 = countMatches(d2, includes);
            if (match1 != match2) {
                return Integer.compare(match2, match1);
            }

            int pop1 = d1.id != null ? popMap.getOrDefault(d1.id, 0) : 0;
            int pop2 = d2.id != null ? popMap.getOrDefault(d2.id, 0) : 0;
            if (pop1 != pop2) {
                return Integer.compare(pop2, pop1);
            }

            return Double.compare(d1.price, d2.price);
        });

        // 4. Selection (Multi-person vs Single)
        List<Dish> chosen = new ArrayList<>();

        if (query.people != null && query.people >= 2) {
            Set<String> usedCategories = new HashSet<>();
            double maxBudget = query.maxPrice != null ? query.maxPrice * 1.0 : Double.MAX_VALUE;
            double currentTotal = 0;

            for (Dish d : currentCandidates) {
                String cat = d.category != null ? d.category.toLowerCase() : "";
                if (query.budgetIsTotal) {
                    if (!usedCategories.contains(cat) && (currentTotal + d.price <= maxBudget)) {
                        chosen.add(d);
                        usedCategories.add(cat);
                        currentTotal += d.price;
                        if (chosen.size() >= 3) break;
                    }
                } else {
                    if (!usedCategories.contains(cat) && (query.maxPrice == null || d.price <= query.maxPrice)) {
                        chosen.add(d);
                        usedCategories.add(cat);
                        if (chosen.size() >= 3) break;
                    }
                }
            }

            if (chosen.isEmpty()) {
                for (Dish d : currentCandidates) {
                    if (query.budgetIsTotal) {
                        if (currentTotal + d.price <= maxBudget || chosen.isEmpty()) {
                            chosen.add(d);
                            currentTotal += d.price;
                            if (chosen.size() >= 3) break;
                        }
                    } else {
                        if (query.maxPrice == null || d.price <= query.maxPrice) {
                            chosen.add(d);
                            if (chosen.size() >= 3) break;
                        }
                    }
                }
            }
        } else {
            double maxBudget = query.maxPrice != null ? query.maxPrice * 1.0 : Double.MAX_VALUE;
            double currentTotal = 0;
            for (Dish d : currentCandidates) {
                if (query.budgetIsTotal) {
                    if (currentTotal + d.price <= maxBudget || chosen.isEmpty()) {
                        chosen.add(d);
                        currentTotal += d.price;
                        if (chosen.size() >= 3) break;
                    }
                } else {
                    if (query.maxPrice == null || d.price <= query.maxPrice) {
                        chosen.add(d);
                        if (chosen.size() >= 3) break;
                    }
                }
            }
        }

        // Enforce budgetIsTotal total sum check
        if (query.budgetIsTotal && query.maxPrice != null) {
            while (calculateSum(chosen) > query.maxPrice && chosen.size() > 1) {
                chosen.remove(chosen.size() - 1);
            }
        }

        // 5. Final Validation Inside Engine (guarantee invariant)
        List<Dish> validated = new ArrayList<>();
        for (Dish d : chosen) {
            if (d == null || !d.available) continue;
            if (!availableDishes.contains(d)) continue;
            if (!query.budgetIsTotal && query.maxPrice != null && d.price > query.maxPrice) continue;
            if (query.minPrice != null && d.price < query.minPrice) continue;
            if (query.vegOnly && !d.isVeg) continue;
            if (query.exclude != null && matchesAnyKeyword(d, query.exclude)) continue;
            if ("HOT".equalsIgnoreCase(query.spice) && d.spiceLevel < 2) continue;
            if ("MILD".equalsIgnoreCase(query.spice) && d.spiceLevel > 1) continue;

            validated.add(d);
        }

        if (validated.isEmpty()) {
            return new Result(Collections.emptyList(), "NO_MATCH");
        }

        return new Result(validated, "OK");
    }

    private static double calculateSum(List<Dish> list) {
        double sum = 0;
        for (Dish d : list) sum += d.price;
        return sum;
    }

    private static boolean matchesAnyKeyword(Dish dish, List<String> keywords) {
        return countMatches(dish, keywords) > 0;
    }

    private static int countMatches(Dish dish, List<String> keywords) {
        if (dish == null || keywords == null || keywords.isEmpty()) return 0;
        int count = 0;

        String name = dish.name != null ? dish.name.toLowerCase() : "";
        String desc = dish.description != null ? dish.description.toLowerCase() : "";
        String cat = dish.category != null ? dish.category.toLowerCase() : "";

        for (String kw : keywords) {
            if (kw == null || kw.trim().isEmpty()) continue;
            String k = kw.trim().toLowerCase();

            boolean match = name.contains(k) || desc.contains(k) || cat.contains(k);
            if (!match && dish.tags != null) {
                for (String t : dish.tags) {
                    if (t != null && t.toLowerCase().contains(k)) {
                        match = true;
                        break;
                    }
                }
            }
            if (match) count++;
        }
        return count;
    }
}
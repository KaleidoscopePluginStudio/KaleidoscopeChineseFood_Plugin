package ict.minesunshineone.chinesefood.recipe;

import java.util.*;
import java.util.function.Function;

/** Ordered original recipe groups; only individual alternatives are unordered. */
record PickleJarSelectors(String id, List<Set<String>> groups, String result, int count, int ticks) {
    PickleJarSelectors {
        PickleJarRecipe.validateDefinition(id, result, count, ticks, groups.size());
        groups = groups.stream().map(Set::copyOf).toList();
        for (var group : groups) {
            if (group.isEmpty()) throw new IllegalArgumentException("Empty pickle-jar ingredient group");
            for (String selector : group)
                PickleJarRecipe.validateId(selector.startsWith("#") ? selector.substring(1) : selector);
        }
    }

    static Set<String> parseGroup(String text) {
        return new LinkedHashSet<>(Arrays.asList(text.split("\\|", -1)));
    }

    static List<PickleJarRecipe> resolve(List<PickleJarSelectors> source, Function<String,Set<String>> tags) {
        Map<String,Set<String>> cached = new HashMap<>();
        var recipes = new ArrayList<PickleJarRecipe>();
        for (var entry : source) {
            List<Set<String>> resolved = new ArrayList<>();
            for (var group : entry.groups) {
                Set<String> items = new LinkedHashSet<>();
                for (String selector : group) {
                    if (selector.startsWith("#")) items.addAll(cached.computeIfAbsent(selector.substring(1), key -> Set.copyOf(tags.apply(key))));
                    else items.add(selector);
                }
                if (items.isEmpty()) break; // A well-formed but currently unprovided tag makes only this recipe unavailable.
                resolved.add(items);
            }
            if (resolved.size() == entry.groups.size()) recipes.add(new PickleJarRecipe(entry.id, resolved, entry.result, entry.count, entry.ticks));
        }
        return List.copyOf(recipes);
    }
}

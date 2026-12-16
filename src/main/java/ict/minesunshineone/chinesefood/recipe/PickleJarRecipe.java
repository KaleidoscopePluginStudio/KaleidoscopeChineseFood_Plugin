package ict.minesunshineone.chinesefood.recipe;

import java.util.*;
import net.kaleidoscope.lib.recipe.CraftingPolicy;

public record PickleJarRecipe(String id, List<Set<String>> ingredients, String result, int count, int ticks) {
    public record Stack(String id, int count) { }
    public PickleJarRecipe {
        validateDefinition(id, result, count, ticks, ingredients.size());
        if (ingredients.stream().anyMatch(Set::isEmpty)) throw new IllegalArgumentException("Empty pickle-jar ingredient group");
        ingredients.forEach(group -> group.forEach(PickleJarRecipe::validateId));
        ingredients = ingredients.stream().map(Set::copyOf).toList();
    }
    static void validateDefinition(String id, String result, int count, int ticks, int groups) {
        if (groups < 1 || groups > 4 || count < 1 || count > 64 || ticks < 1 || ticks > 53_568_000)
            throw new IllegalArgumentException("Invalid pickle-jar recipe");
        validateId(id);
        validateId(result);
    }
    static void validateId(String value) {
        if (value == null || !value.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
            throw new IllegalArgumentException("Invalid pickle-jar item or tag identifier: " + value);
    }
    /** Upstream walks ingredient order and consumes the first matching occupied slot; each must contain four. */
    public boolean matches(List<Stack> slots) {
        return fullSlots(slots) == ingredients.size() && matchesFull(slots);
    }

    static int fullSlots(List<Stack> slots) {
        int occupied = 0;
        for (int i = 0; i < slots.size(); i++) {
            int count = slots.get(i).count();
            if (count <= 0) continue;
            if (count != 4) return -1;
            occupied++;
        }
        return occupied;
    }

    // Greedy, not bipartite: each group consumes the first remaining occupied slot.
    boolean matchesFull(List<Stack> slots) {
        int used = 0;
        for (int group = 0; group < ingredients.size(); group++) {
            Set<String> choices = ingredients.get(group);
            int occupied = 0;
            boolean found = false;
            for (int i = 0; i < slots.size(); i++) {
                Stack stack = slots.get(i);
                if (stack.count() <= 0) continue;
                int bit = 1 << occupied++;
                if ((used & bit) == 0 && choices.contains(stack.id())) {
                    used |= bit;
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    public boolean allowed() { return CraftingPolicy.allowed(id, result); }

    public int totalOutput() { return Math.min(count * 4, 16); }
}

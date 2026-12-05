package ict.minesunshineone.chinesefood.recipe;

import java.util.*;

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
        List<Stack> remaining = new ArrayList<>(slots.stream().filter(stack -> stack.count > 0).toList());
        if (remaining.size() != ingredients.size() || remaining.stream().anyMatch(stack -> stack.count != 4)) return false;
        for (Set<String> group : ingredients) {
            int index = -1;
            for (int slot = 0; slot < remaining.size(); slot++) if (group.contains(remaining.get(slot).id)) { index = slot; break; }
            if (index == -1) return false;
            remaining.remove(index);
        }
        return true;
    }
    public int totalOutput() { return Math.min(count * 4, 16); }
}

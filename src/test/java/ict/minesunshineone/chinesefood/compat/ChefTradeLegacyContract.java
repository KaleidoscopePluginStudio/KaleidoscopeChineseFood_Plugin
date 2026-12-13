package ict.minesunshineone.chinesefood.compat;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

/** Pure-JVM contract test for ChefTradeLegacy.DelegatingLevelMap atomic swap & baseline restoration. */
public final class ChefTradeLegacyContract {
    private ChefTradeLegacyContract() { }

    public static void verify() {
        Int2ObjectOpenHashMap<Object> vanilla = new Int2ObjectOpenHashMap<>();
        Object vanillaLevel1 = new Object();
        vanilla.put(1, vanillaLevel1);

        ChefTradeLegacy.DelegatingLevelMap map = new ChefTradeLegacy.DelegatingLevelMap(vanilla);
        if (map.size() != 1 || map.get(1) != vanillaLevel1) {
            throw new AssertionError("Baseline must match initial vanilla trades");
        }

        // Mutating the source map after construction must not affect the immutable baseline snapshot
        vanilla.put(2, new Object());
        if (map.size() != 1 || map.containsKey(2)) {
            throw new AssertionError("Baseline snapshot must be isolated from caller mutation");
        }

        // Atomic swap to merged map
        Int2ObjectOpenHashMap<Object> merged = new Int2ObjectOpenHashMap<>();
        Object mergedLevel1 = new Object();
        Object mergedLevel2 = new Object();
        merged.put(1, mergedLevel1);
        merged.put(2, mergedLevel2);
        map.swap(merged);
        if (map.size() != 2 || map.get(1) != mergedLevel1 || map.get(2) != mergedLevel2) {
            throw new AssertionError("Swap must expose merged trades");
        }

        // Restore baseline (on disable / reload removal) without mutating outer TRADES map
        map.restoreBaseline();
        if (map.size() != 1 || map.get(1) != vanillaLevel1 || map.containsKey(2)) {
            throw new AssertionError("restoreBaseline must atomically restore original vanilla trades");
        }

        // Empty baseline (for custom chef profession)
        ChefTradeLegacy.DelegatingLevelMap chefMap = new ChefTradeLegacy.DelegatingLevelMap(null);
        if (!chefMap.isEmpty() || chefMap.get(1) != null) {
            throw new AssertionError("Null baseline must produce empty map");
        }
        chefMap.swap(merged);
        if (chefMap.size() != 2) {
            throw new AssertionError("Chef map swap must expose trades");
        }
        chefMap.restoreBaseline();
        if (!chefMap.isEmpty()) {
            throw new AssertionError("Chef map restoreBaseline must return to empty");
        }
    }
}

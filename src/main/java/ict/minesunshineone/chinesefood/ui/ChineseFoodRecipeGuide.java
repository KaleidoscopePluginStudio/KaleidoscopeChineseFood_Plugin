package ict.minesunshineone.chinesefood.ui;

import ict.minesunshineone.chinesefood.item.MooncakeMold;
import ict.minesunshineone.chinesefood.plugin.ChineseFoodIds;
import ict.minesunshineone.chinesefood.recipe.ChefTrades;
import ict.minesunshineone.chinesefood.recipe.ConditionalCraftingRecipes;
import ict.minesunshineone.chinesefood.recipe.FreezerRecipes;
import ict.minesunshineone.chinesefood.recipe.NewYearStar;
import ict.minesunshineone.chinesefood.recipe.PickleJarRecipe;
import ict.minesunshineone.chinesefood.recipe.PickleJarRecipes;
import ict.minesunshineone.cookery.ricebowl.RiceBowlRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kaleidoscope.cookery.recipe.ApplianceType;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.recipe.RecipeEntry;
import net.kaleidoscope.lib.recipe.RecipeGuide;
import net.kaleidoscope.lib.recipe.CraftingPolicy;
import net.kaleidoscope.lib.recipe.RecipeHub;
import net.kaleidoscope.lib.ui.GuiIcons;
import net.momirealms.craftengine.core.item.recipe.AbstractFixedResultRecipe;
import net.momirealms.craftengine.core.item.recipe.Ingredient;
import net.momirealms.craftengine.core.item.recipe.Recipe;
import net.momirealms.craftengine.core.item.recipe.RecipeManager;
import net.momirealms.craftengine.core.item.recipe.RecipeType;
import net.momirealms.craftengine.core.plugin.CraftEngine;
import net.momirealms.craftengine.core.util.Key;
import net.momirealms.craftengine.core.util.UniqueKey;

/**
 * Live read-only recipe hub provider for Kaleidoscope ChineseFood.
 * Reads directly from CraftEngine and addon parsers so /ce reload refreshes every station automatically.
 */
public final class ChineseFoodRecipeGuide {
    public static final String NAMESPACE = ChineseFoodIds.NAMESPACE;
    public static final String STATION_PICKLE_JAR = "pickle_jar";
    public static final String STATION_FREEZER = "freezer";
    public static final String STATION_MOONCAKE_MOLD = "mooncake_mold";
    public static final String STATION_SUGAR_SYRUP = "sugar_syrup";
    public static final String STATION_CHEF_TRADES = "chef_trades";
    public static final String STATION_SPECIAL_CRAFTING = "special_crafting";

    private ChineseFoodRecipeGuide() { }

    public static List<RecipeHub.Station> stations(
            PickleJarRecipes pickles,
            FreezerRecipes freezers,
            ChefTrades chefTrades,
            ConditionalCraftingRecipes conditionalCrafting) {
        return List.of(
                RecipeHub.Station.of(
                        STATION_PICKLE_JAR,
                        "腌菜缸",
                        ChineseFoodIds.PICKLE_JAR,
                        List.of("四槽泡菜发酵工艺", "每槽固定放入 4 件原料，潜行合盖开始发酵"),
                        RecipeHub.indexed(() -> pickles == null ? null : pickles.version(),
                                () -> pickleEntries(pickles))),
                RecipeHub.Station.of(
                        STATION_FREEZER,
                        "冰箱冷藏 / 冷冻",
                        ChineseFoodIds.FREEZER,
                        List.of("上层冷藏室与下层冷冻室", "整组转换，耗时随堆叠数每多 1 件增加 0.5 秒"),
                        RecipeHub.indexed(() -> freezers == null ? null : freezers.revision(),
                                () -> freezerEntries(freezers))),
                RecipeHub.Station.of(
                        STATION_MOONCAKE_MOLD,
                        "月饼模具",
                        MooncakeMold.MOLD,
                        List.of("主副手双手交互成型", "不消耗月饼模具，消耗带馅面团产出生月饼"),
                        RecipeHub.indexed(MooncakeMold::allowed, ChineseFoodRecipeGuide::mooncakeMoldEntries)),
                RecipeHub.Station.of(
                        STATION_SUGAR_SYRUP,
                        "糖浆汤锅蘸取",
                        ChineseFoodIds.CANDIED_GOLDEN_APPLE_SKEWER,
                        List.of("汤锅加水熬煮 1–9 份糖制成热糖浆", "手持金苹果串右键蘸取，1 份糖可蘸取 1 串"),
                        RecipeHub.indexed(ChineseFoodRecipeGuide::sugarSyrupAllowed, ChineseFoodRecipeGuide::sugarSyrupEntries)),
                RecipeHub.Station.of(
                        STATION_CHEF_TRADES,
                        "厨师村民交易",
                        "minecraft:emerald",
                        List.of("厨师职业 Lv.1 – Lv.5 全部交易清单", "含农作物收购、菜谱书与随机附魔厨具"),
                        RecipeHub.indexed(() -> chefTrades == null ? null : chefTrades.snapshot(),
                                () -> chefTradeEntries(chefTrades))),
                RecipeHub.Station.of(
                        STATION_SPECIAL_CRAFTING,
                        "盖饭与条件合成",
                        ChineseFoodIds.TWICE_COOKED_PORK_RICE,
                        List.of("盖饭合成（继承菜品最高品质）", "以及随外部玉米标签动态激活的玉米串合成与拆解"),
                        RecipeHub.indexed(() -> conditionalCrafting == null ? null : conditionalCrafting.activeIds(),
                                () -> specialCraftingEntries(conditionalCrafting)))
        );
    }

    public static List<RecipeGuide.Entry> entries(PickleJarRecipes pickles, FreezerRecipes freezers) {
        List<RecipeGuide.Entry> views = new ArrayList<>();
        if (pickles != null) {
            for (PickleJarRecipe recipe : pickles.recipes()) {
                views.add(new RecipeGuide.Entry(
                        recipe.id(),
                        "腌菜缸",
                        recipe.ingredients().stream().map(choices -> new RecipeGuide.Ingredient(choices, 4)).toList(),
                        recipe.result(),
                        recipe.totalOutput(),
                        List.of(
                                "每个原料槽需要4份，合上缸盖后发酵",
                                "发酵时间：" + formatSeconds(recipe.ticks()),
                                "成品数量：" + recipe.totalOutput())));
            }
        }
        if (freezers != null) {
            freezers.recipes().forEach((id, recipe) -> views.add(new RecipeGuide.Entry(
                    id.asString(),
                    recipe.top() ? "冰箱 · 冷藏室" : "冰箱 · 冷冻室",
                    List.of(new RecipeGuide.Ingredient(recipe.inputs(), 1)),
                    recipe.result(),
                    1,
                    List.of(
                            recipe.quality() == null ? "整组转换，产物数量与投入一致" : "整组转换，数量不变并保留原料品质",
                            "基础耗时：" + formatSeconds(recipe.baseTime()),
                            "每多1件原料增加0.5秒"))));
        }
        return List.copyOf(views);
    }

    public static List<String> textDescriptions(
            String station,
            PickleJarRecipes pickles,
            FreezerRecipes freezers,
            ChefTrades chefTrades,
            ConditionalCraftingRecipes conditionalCrafting) {
        List<RecipeHub.Station> all = stations(pickles, freezers, chefTrades, conditionalCrafting);
        List<String> lines = new ArrayList<>();
        for (RecipeHub.Station entry : all) {
            if (!"all".equalsIgnoreCase(station) && !entry.id().equalsIgnoreCase(station)) {
                continue;
            }
            for (RecipeEntry recipe : entry.snapshot()) {
                String inputs = String.join(" + ", recipe.inputs().stream()
                        .map(slot -> slot.choices().getFirst()
                                + (slot.notConsumed() ? "(不消耗)" : "×" + slot.count()))
                        .toList());
                lines.add(entry.title() + ": " + inputs + " → " + recipe.result().itemId() + " ×" + recipe.result().count());
            }
        }
        return lines;
    }

    private static List<RecipeEntry> pickleEntries(PickleJarRecipes pickles) {
        if (pickles == null) {
            return List.of();
        }
        List<PickleJarRecipe> sorted = new ArrayList<>(pickles.recipes());
        sorted.sort(Comparator.comparing(PickleJarRecipe::id));
        List<RecipeEntry> list = new ArrayList<>(sorted.size());
        for (PickleJarRecipe recipe : sorted) {
            RecipeEntry.Builder builder = RecipeEntry.builder(recipe.id(), recipe.result(), recipe.totalOutput())
                    .note("投入规则：共 " + recipe.ingredients().size() + " 组原料，每槽固定放入 4 件")
                    .note("操作方式：潜行右键开合缸盖，材料齐全合盖后自动发酵")
                    .note("发酵时长：" + formatSeconds(recipe.ticks()) + "（" + recipe.ticks() + " ticks）")
                    .note("成品数量：" + recipe.totalOutput() + " 件（按 count × 4 计算，单次上限 16）")
                    .searchTerm("腌菜缸")
                    .searchTerm("发酵");
            for (Set<String> choices : recipe.ingredients()) {
                builder.input(choices, 4);
            }
            list.add(builder.build());
        }
        return list;
    }

    private static List<RecipeEntry> freezerEntries(FreezerRecipes freezers) {
        if (freezers == null) {
            return List.of();
        }
        List<Map.Entry<Key, FreezerRecipes.Recipe>> sorted = new ArrayList<>(freezers.recipes().entrySet());
        sorted.sort(Comparator
                .comparing((Map.Entry<Key, FreezerRecipes.Recipe> e) -> !e.getValue().top())
                .thenComparing(e -> e.getKey().asString()));
        List<RecipeEntry> list = new ArrayList<>(sorted.size());
        for (Map.Entry<Key, FreezerRecipes.Recipe> entry : sorted) {
            FreezerRecipes.Recipe recipe = entry.getValue();
            String zone = recipe.top() ? "上层 · 冷藏室" : "下层 · 冷冻室";
            RecipeEntry.Builder builder = RecipeEntry.builder(entry.getKey().asString(), recipe.result(), 1)
                    .input(recipe.inputs(), 1)
                    .note("分区：" + zone)
                    .note("整组转换：产出堆叠数量与投入数量一致")
                    .note("耗时公式：基础 " + formatSeconds(recipe.baseTime()) + " + (数量 - 1) × 0.5 秒")
                    .searchTerm("冰箱")
                    .searchTerm(recipe.top() ? "冷藏室" : "冷冻室");
            if (recipe.quality() != null) builder.note("保留原料品质").searchTerm("品质");
            list.add(builder.build());
        }
        return list;
    }

    private static List<RecipeEntry> mooncakeMoldEntries() {
        if (!MooncakeMold.allowed() || Items.create(MooncakeMold.OUTPUT, 1) == null) {
            return List.of();
        }
        return List.of(RecipeEntry.builder(MooncakeMold.RECIPE, MooncakeMold.OUTPUT, 1)
                .tool(MooncakeMold.MOLD)
                .input(MooncakeMold.DOUGH, 1)
                .note("操作方式：一手持月饼模具、另一手持带馅面团，长按右键成型")
                .note("工具消耗：月饼模具不消耗，每次仅消耗 1 个带馅面团")
                .note("后续烘烤：生月饼可放入熔炉、烟熏炉或营火烤制为月饼")
                .searchTerm("月饼模具")
                .searchTerm("双手交互")
                .searchTerm("生月饼")
                .build());
    }

    private static boolean sugarSyrupAllowed() {
        // The guide combines the nine stockpot variants into one display entry.
        if (!CraftingPolicy.restricted()) return true;
        for (int sugar = 1; sugar <= 9; sugar++) {
            if (CraftingPolicy.allowed("kaleidoscope_chinesefood:imported/kaleidoscope_chinesefood/stockpot/sugar_syrup_golden_apple_" + sugar,
                    ChineseFoodIds.CANDIED_GOLDEN_APPLE_SKEWER)) return true;
        }
        return false;
    }

    private static List<RecipeEntry> sugarSyrupEntries() {
        if (!sugarSyrupAllowed() || Items.create(ChineseFoodIds.CANDIED_GOLDEN_APPLE_SKEWER, 1) == null
                || Items.create(ChineseFoodIds.GOLDEN_APPLE_SKEWER, 1) == null) {
            return List.of();
        }
        return List.of(RecipeEntry.builder(
                        "kaleidoscope_chinesefood:sugar_syrup_golden_apple",
                        ChineseFoodIds.CANDIED_GOLDEN_APPLE_SKEWER,
                        1)
                .input("minecraft:water_bucket", 1)
                .input("minecraft:sugar", 1)
                .input(ChineseFoodIds.GOLDEN_APPLE_SKEWER, 1)
                .note("熬制方式：在汤锅中倒入清水并放入 1–9 份糖，加热 15 秒（300 ticks）熬成糖浆")
                .note("蘸取方式：熬好后手持金苹果串右键汤锅蘸取裹糖金苹果串")
                .note("使用次数：锅中每投入 1 份糖可蘸取 1 串（最多 9 次）")
                .note("特殊效果：手持裹糖金苹果串可吸引周围友好生物，潜行右键可放置")
                .searchTerm("糖浆")
                .searchTerm("汤锅")
                .searchTerm("金苹果串")
                .searchTerm("裹糖金苹果串")
                .searchTerm("冰糖葫芦")
                .searchTerm("candied golden apple skewer")
                .searchTerm("golden apple skewer")
                .build());
    }

    private static List<RecipeEntry> chefTradeEntries(ChefTrades chefTrades) {
        if (chefTrades == null) {
            return List.of();
        }
        List<ChefTrades.TradeView> sorted = new ArrayList<>(chefTrades.snapshot());
        sorted.sort(Comparator.comparingInt(ChefTrades.TradeView::level)
                .thenComparing(view -> view.id().asString()));
        List<RecipeEntry> list = new ArrayList<>(sorted.size());
        for (ChefTrades.TradeView trade : sorted) {
            String tier = villagerTierName(trade.level());
            List<String> resultLore = new ArrayList<>();
            String customResultName = null;
            List<String> extraSearch = new ArrayList<>();
            List<String> notes = new ArrayList<>();
            notes.add("职业等级：Lv." + trade.level() + " " + tier + "（厨师村民）");
            notes.add("交易兑换：" + trade.inputCount() + " 份投入 → " + trade.resultCount() + " 份产出");
            notes.add("最大交易次数：" + trade.maxUses() + " 次 | 村民经验：+" + trade.xp());

            ChefTrades.SourceRecipeInfo recipeInfo = trade.sourceRecipe();
            if (recipeInfo != null) {
                String dishRef = GuiIcons.itemReference(recipeInfo.dish().asString());
                String applianceName = applianceName(recipeInfo.appliance());
                customResultName = "菜谱：" + dishRef;
                resultLore.add("厨具：" + applianceName + " | 菜品：" + dishRef);
                resultLore.add("原料：" + summarizeIngredients(recipeInfo.ingredients()));
                notes.add("菜谱书内容：" + applianceName + " · " + dishRef);
                extraSearch.add("菜谱");
                extraSearch.add(recipeInfo.dish().asString());
                String plainDishName = resolveSearchName(recipeInfo.dish());
                if (!plainDishName.isEmpty() && !plainDishName.equals(recipeInfo.dish().asString())) {
                    extraSearch.add(plainDishName);
                }
                extraSearch.add(applianceName);
            }
            if (trade.enchanted()) {
                resultLore.add("★ 随机附魔装备（同原版铁匠/武器匠附魔规则）");
                notes.add("附魔标记：交易生成时自动附加随机附魔（等级 5–19）");
                extraSearch.add("随机附魔");
                extraSearch.add("附魔");
            }

            RecipeEntry.ResultSlot resultSlot = new RecipeEntry.ResultSlot(
                    trade.result().asString(),
                    trade.resultCount(),
                    customResultName,
                    resultLore);

            RecipeEntry.Builder builder = RecipeEntry.builder(trade.id().asString(), resultSlot)
                    .input(trade.input().asString(), trade.inputCount())
                    .notes(notes)
                    .searchTerm("厨师")
                    .searchTerm("交易")
                    .searchTerm("Lv" + trade.level())
                    .searchTerm("Lv." + trade.level())
                    .searchTerm(tier)
                    .searchTerms(extraSearch);
            list.add(builder.build());
        }
        return list;
    }

    private static List<RecipeEntry> specialCraftingEntries(ConditionalCraftingRecipes conditionalCrafting) {
        RecipeManager manager = CraftEngine.instance().recipeManager();
        if (manager == null) {
            return List.of();
        }
        Set<Key> conditionalIds = conditionalCrafting == null ? Set.of() : conditionalCrafting.activeIds();
        List<Recipe> matches = new ArrayList<>();
        for (Recipe recipe : manager.recipesByType(RecipeType.CRAFTING)) {
            if (!NAMESPACE.equals(recipe.id().namespace())) {
                continue;
            }
            if (recipe instanceof RiceBowlRecipe || recipe instanceof NewYearStar || conditionalIds.contains(recipe.id())) {
                matches.add(recipe);
            }
        }
        matches.sort(Comparator
                .comparing((Recipe r) -> r instanceof RiceBowlRecipe ? 0 : (r instanceof NewYearStar ? 1 : 2))
                .thenComparing(r -> r.id().asString()));

        List<RecipeEntry> entries = new ArrayList<>(matches.size());
        for (Recipe recipe : matches) {
            if (!(recipe instanceof AbstractFixedResultRecipe fixed)) {
                continue;
            }
            RecipeEntry.Builder builder = startFixedRecipe(fixed);
            if (builder == null) {
                continue;
            }
            if (recipe instanceof RiceBowlRecipe) {
                builder.note("配方类型：盖饭无序合成")
                        .note("品质继承：自动继承投入菜品的最高品质星级")
                        .note("米饭兼容：支持熟米饭及 #c:foods/cooked_rice 标签物品")
                        .searchTerm("盖饭");
            } else if (recipe instanceof NewYearStar) {
                builder.note("配方类型：新年烟火之星特殊无序合成")
                        .note("原料组合：1 个福字 + 1 个火药 + 任意染料（可额外加钻石拖尾或荧石粉闪烁）")
                        .note("烟花合成：再与纸、火药合成烟花火箭，燃放后显示「新年快乐」字样")
                        .searchTerm("新年烟火之星")
                        .searchTerm("新年快乐")
                        .searchTerm("烟花")
                        .searchTerm("福字");
            } else if (recipe.id().value().startsWith("corn_ristra_to_")) {
                builder.note("配方类型：玉米串动态拆解（无序合成）")
                        .note("激活条件：检测到外部 #c:crops/corn 玉米作物时自动启用")
                        .searchTerm("玉米串")
                        .searchTerm("拆解");
            } else {
                builder.note("配方类型：条件合成（需对应外部标签或物品加载）")
                        .searchTerm("条件合成")
                        .searchTerm("玉米串");
            }
            entries.add(builder.build());
        }
        return entries;
    }

    private static RecipeEntry.Builder startFixedRecipe(AbstractFixedResultRecipe recipe) {
        if (recipe.result() == null || recipe.result().item() == null) {
            return null;
        }
        String resultId = recipe.result().item().id().asString();
        int resultCount = Math.max(1, Math.min(64, recipe.result().count()));
        RecipeEntry.Builder builder = RecipeEntry.builder(recipe.id().asString(), resultId, resultCount);

        // Merge identical ingredient choice sets into stacked slots so recipes fit cleanly within 9 slots.
        Map<List<String>, Integer> merged = new LinkedHashMap<>();
        for (Ingredient ingredient : recipe.ingredientsInUse()) {
            List<String> choices = extractChoices(ingredient);
            if (choices.isEmpty()) {
                continue;
            }
            int amount = Math.max(1, ingredient.count());
            merged.merge(choices, amount, Integer::sum);
        }
        int added = 0;
        for (Map.Entry<List<String>, Integer> slot : merged.entrySet()) {
            if (added >= RecipeEntry.MAX_INPUTS) {
                break;
            }
            builder.input(slot.getKey(), Math.min(64, slot.getValue()));
            added++;
        }
        return builder;
    }

    private static List<String> extractChoices(Ingredient ingredient) {
        if (ingredient == null || ingredient.items() == null || ingredient.items().isEmpty()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (UniqueKey item : ingredient.items()) {
            if (item != null && item.key() != null) {
                unique.add(item.key().asString());
            }
        }
        return List.copyOf(unique);
    }

    private static String resolveSearchName(Key key) {
        if (key == null) {
            return "";
        }
        try {
            return GuiIcons.plainDisplayName(key);
        } catch (RuntimeException | LinkageError offline) {
            return key.value();
        }
    }

    private static String summarizeIngredients(List<Key> ingredients) {
        Map<Key, Integer> counts = new LinkedHashMap<>();
        for (Key key : ingredients) {
            counts.merge(key, 1, Integer::sum);
        }
        List<String> parts = new ArrayList<>(counts.size());
        for (Map.Entry<Key, Integer> entry : counts.entrySet()) {
            String name = GuiIcons.itemReference(entry.getKey().asString());
            parts.add(entry.getValue() > 1 ? name + "×" + entry.getValue() : name);
        }
        return String.join(" + ", parts);
    }

    private static String applianceName(ApplianceType type) {
        if (type == null) {
            return "厨具";
        }
        return switch (type.name()) {
            case "POT" -> "炒锅";
            case "STOCKPOT" -> "汤锅";
            case "CHOPPING_BOARD" -> "砧板";
            case "STEAMER" -> "蒸笼";
            case "MILLSTONE" -> "石磨";
            case "TEAPOT" -> "茶具";
            default -> type.name();
        };
    }

    private static String villagerTierName(int level) {
        return switch (level) {
            case 1 -> "新手";
            case 2 -> "学徒";
            case 3 -> "老手";
            case 4 -> "专家";
            case 5 -> "大师";
            default -> "等级 " + level;
        };
    }

    private static String formatSeconds(int ticks) {
        double seconds = ticks / 20.0;
        if (Math.abs(seconds - Math.rint(seconds)) < 1e-6) {
            return ((long) Math.rint(seconds)) + " 秒";
        }
        return String.format(java.util.Locale.ROOT, "%.1f 秒", seconds);
    }
}

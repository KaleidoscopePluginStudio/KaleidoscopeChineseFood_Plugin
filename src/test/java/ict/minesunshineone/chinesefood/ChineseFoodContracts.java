package ict.minesunshineone.chinesefood;

import ict.minesunshineone.chinesefood.recipe.PickleJarRecipe;
import ict.minesunshineone.chinesefood.block.BambooBenchRules;
import ict.minesunshineone.chinesefood.block.BambooEggRules;
import ict.minesunshineone.chinesefood.block.BambooTableRules;
import ict.minesunshineone.chinesefood.block.FreezerStructure;
import ict.minesunshineone.chinesefood.block.FuRules;
import ict.minesunshineone.chinesefood.block.SaltRules;
import ict.minesunshineone.chinesefood.block.entity.BowlPullClock;
import ict.minesunshineone.chinesefood.block.entity.BowlStackContract;
import ict.minesunshineone.chinesefood.block.entity.PickleContents;
import ict.minesunshineone.chinesefood.block.entity.WallText;
import ict.minesunshineone.chinesefood.compat.ChefTradeLegacyContract;
import ict.minesunshineone.chinesefood.recipe.FreezerProgress;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Pure-JVM unit and pack-contract verification suite for KaleidoscopeChineseFood. */
public final class ChineseFoodContracts {
    private ChineseFoodContracts() { }

    public static void main(String[] args) throws Exception {
        Path projectDir = Path.of(System.getProperty("chinesefood.projectDir", ".")).toAbsolutePath().normalize();
        testWallText();
        testFreezerProgress();
        testPickleContents();
        testPickleMatching();
        testBowlPullClock();
        BowlStackContract.verify(projectDir.resolve("pack"));
        testGeometryRules();
        ChefTradeLegacyContract.verify();
        ict.minesunshineone.chinesefood.block.StructureStateContracts.main(args);
        testPackContracts(projectDir);
        System.out.println("ChineseFoodContracts passed.");
    }

    private static void testWallText() {
        for (int slots : new int[] {4, 7, 8, 12, 13}) {
            String full = "𠮷".repeat(slots);
            check(WallText.limit(full + "春", slots).equals(full), "supplementary glyphs fill every slot");
            String mixed = "春".repeat(slots - 1) + "🌸";
            check(WallText.limit(mixed + "福", slots).equals(mixed), "surrogate pair at boundary");
        }
        check(java.util.Arrays.equals(WallText.verticalSlots("𠮷 春🌸福", 4),
                new int[]{0x20BB7, ' ', '春', 0x1F338}), "one label per code point; spaces retain their slot");
        check(WallText.limit("\uD800春\r\n\uDC00福\uD800", 2).equals("春福"), "discard broken pairs and line breaks");
        check(WallText.limit("", 7).isEmpty(), "clear text");
    }

    private static void testFreezerProgress() {
        check(FreezerProgress.required(100, 1) == 100, "1 item takes base time");
        check(FreezerProgress.required(100, 5) == 140, "5 items add 40 ticks");
        checkThrows(() -> FreezerProgress.required(0, 1), "zero base time rejected");
        checkThrows(() -> FreezerProgress.required(100, 0), "zero count rejected");
        checkThrows(() -> FreezerProgress.required(100, 100), "count > 99 rejected");

        FreezerProgress top = new FreezerProgress(true);
        FreezerProgress bottom = new FreezerProgress(false);
        check(top.size() == 36, "top freezer has 36 slots");
        check(bottom.size() == 54, "bottom freezer has 54 slots");

        check(!top.advance(0, 2, 1), "tick 1 should not finish");
        check(top.progress(0) == 1 && top.total(0) == 2, "progress 1/2");
        check(!top.advance(0, 2, 1), "tick 2 reaches target before finishing next tick");
        check(top.advance(0, 2, 1), "tick 3 completes");
        top.clear(0);
        check(top.progress(0) == 0 && top.total(0) == 0, "clear resets progress and total");

        top.restore(5, 10, 20);
        check(top.progress(5) == 10 && top.total(5) == 20, "restore sets values");
        checkThrows(() -> top.restore(5, -1, 10), "negative restore rejected");

        // Door state folding invariants (6 reachable values)
        check(FreezerStructure.doorState(false, false, false).equals(FreezerStructure.DOWN), "bottom closed");
        check(FreezerStructure.doorState(false, true, false).equals(FreezerStructure.DOWN), "bottom ignores upper_open");
        check(FreezerStructure.doorState(false, false, true).equals(FreezerStructure.DOWN_OPEN), "bottom open");
        check(FreezerStructure.doorState(false, true, true).equals(FreezerStructure.DOWN_OPEN), "bottom open ignores upper_open");
        for (boolean upper : new boolean[] {false, true}) {
            for (boolean lower : new boolean[] {false, true}) {
                String ds = FreezerStructure.doorState(true, upper, lower);
                check(FreezerStructure.isTop(ds), "top state isTop: " + ds);
                check(FreezerStructure.isUpperOpen(ds) == upper, "top upperOpen round-trip: " + ds);
                check(FreezerStructure.isLowerOpen(ds) == lower, "top lowerOpen round-trip: " + ds);
            }
        }
        check(!FreezerStructure.isTop(FreezerStructure.DOWN) && !FreezerStructure.isLowerOpen(FreezerStructure.DOWN), "down flags");
        check(!FreezerStructure.isTop(FreezerStructure.DOWN_OPEN) && FreezerStructure.isLowerOpen(FreezerStructure.DOWN_OPEN), "down_open flags");
    }

    private static void testPickleMatching() {
        var a = new PickleJarRecipe.Stack("test:a", 4);
        var b = new PickleJarRecipe.Stack("test:b", 4);
        var empty = new PickleJarRecipe.Stack("minecraft:air", 0);
        var recipe = new PickleJarRecipe("test:jar", List.of(java.util.Set.of("test:a", "test:b"),
                java.util.Set.of("test:a")), "test:output", 1, 10);
        check(!recipe.matches(List.of(a, b)), "greedy matching must not backtrack");
        check(recipe.matches(List.of(empty, b, empty, a)), "slot order and holes");
        check(recipe.matches(List.of(a, a)), "duplicates occupy distinct slots");
        check(!recipe.matches(List.of(b, new PickleJarRecipe.Stack("test:a", 3))), "incomplete stack");
        check(!recipe.matches(List.of(a, empty)), "cannot reuse a slot");
    }

    private static void testPickleContents() {
        check(PickleContents.MAX_PIECES <= 16, "pickle jar max pieces must be <= 16");
        check(PickleContents.piecesForCount(0) == 0, "empty slot draws 0 pieces");
        check(PickleContents.piecesForCount(1) == 2, "count 1 draws 2 pieces");
        check(PickleContents.piecesForCount(2) == 3, "count 2 draws 3 pieces");
        check(PickleContents.piecesForCount(3) == 4, "count 3 draws 4 pieces");
        check(PickleContents.piecesForCount(4) == 4, "count 4 draws 4 pieces");

        List<PickleContents.Piece> empty = PickleContents.layout(10, 64, -5, new int[] {0, 0, 0, 0});
        check(empty.isEmpty(), "empty jar has 0 display pieces");

        List<PickleContents.Piece> full = PickleContents.layout(10, 64, -5, new int[] {4, 4, 4, 4});
        check(full.size() == 16, "full jar has exactly 16 display pieces");
        List<PickleContents.Piece> fullAgain = PickleContents.layout(10, 64, -5, new int[] {4, 4, 4, 4});
        check(full.equals(fullAgain), "pickle layout must be deterministic");

        List<PickleContents.Piece> single = PickleContents.layout(10, 64, -5, new int[] {1, 0, 0, 0});
        check(single.size() == 2 && single.stream().allMatch(p -> p.slot() == 0), "single item draws 2 pieces in slot 0");
        checkThrows(() -> PickleContents.layout(0, 0, 0, new int[] {1, 2, 3}), "non-4 slot array rejected");
    }

    private static void testBowlPullClock() {
        BowlPullClock clock = new BowlPullClock();
        check(clock.due(), "initial pull is due immediately");
        check(clock.remaining() == 10, "cooldown resets to 10");
        for (int i = 0; i < 10; i++) {
            check(!clock.due(), "cooldown tick " + i + " not due");
        }
        check(clock.due(), "11th tick is due");
        clock.noContainer();
        for (int i = 0; i < 25; i++) {
            check(!clock.due(), "noContainer halts polling");
        }
        clock.belowChanged();
        check(clock.due(), "belowChanged resumes immediate poll");
        clock.restore(5);
        check(clock.remaining() == 5, "restore preserves remaining cooldown");
        checkThrows(() -> clock.restore(-1), "negative cooldown rejected");
        checkThrows(() -> clock.restore(11), "cooldown > 10 rejected");
    }

    private static void testGeometryRules() {
        for (String facing : List.of("north", "south", "east", "west")) {
            Set<String> seen = new HashSet<>();
            for (String part : BambooTableRules.PARTS) {
                int[] off = BambooTableRules.offset(facing, part);
                check(seen.add(off[0] + "," + off[1]), "unique 2x2 offset for " + facing + "/" + part);
            }
            check(seen.size() == 4, "4 distinct parts for " + facing);
            int[] anchor = BambooTableRules.offset(facing, "right_bottom");
            check(anchor[0] == 0 && anchor[1] == 0, "right_bottom is anchor (0,0)");
            for (int pos = 0; pos < 4; pos++) {
                check(BambooBenchRules.boxes(facing, pos).length == 2, "bench has 2 boxes");
            }
            for (int count = 0; count <= 3; count++) {
                check(SaltRules.boxes(count, facing).length >= 1, "salt boxes non-empty");
            }
        }
        checkThrows(() -> SaltRules.boxes(4, "north"), "salt count 4 rejected");
        check(BambooEggRules.boxes(1, net.momirealms.craftengine.core.util.Direction.NORTH).length >= 1, "egg boxes");
        check(FuRules.boxes("normal", net.momirealms.craftengine.core.util.Direction.NORTH).length >= 1, "fu boxes");
    }

    private static void testPackContracts(Path projectDir) throws IOException {
        Path packDir = projectDir.resolve("pack");
        // BS-P0-1: Dish blocks must not declare quality property or quality= variants
        for (String rel : List.of("compat/dish-blocks.yml", "configuration/block/dish_blocks.yml")) {
            String yml = Files.readString(packDir.resolve(rel), StandardCharsets.UTF_8);
            check(!yml.contains("quality:"), rel + " must not have quality property");
            check(!yml.contains("quality="), rel + " must not have quality= variants");
        }
        // BS-P0-1: Tea blocks must collapse cup_count/tea_count into cups with only 10 valid states
        for (String rel : List.of("compat/tea-blocks.yml", "configuration/block/tea_blocks.yml")) {
            String yml = Files.readString(packDir.resolve(rel), StandardCharsets.UTF_8);
            check(!yml.contains("cup_count"), rel + " must not contain cup_count");
            check(!yml.contains("tea_count"), rel + " must not contain tea_count");
            check(yml.contains("cups:") && yml.contains("facing=north,cups=4_4:"), rel + " must define collapsed cups");
            check(!yml.contains("1_2_north") && !yml.contains("cups=1_2"), rel + " must not contain impossible tea>cup states");
        }
        // BS-P1-3: All 6 dolls have waterlogged barrier appearances '0w'..'3w'
        String dolls = Files.readString(packDir.resolve("configuration/decoration/dolls.yml"), StandardCharsets.UTF_8);
        check(countOccurrences(dolls, "state: minecraft:barrier[waterlogged=true]") == 24,
                "dolls.yml must define 24 waterlogged barrier appearances (6 dolls x 4 facings)");
        check(countOccurrences(dolls, "appearance: '0w'") == 6
                && countOccurrences(dolls, "appearance: '3w'") == 6,
                "dolls.yml waterlogged variants must reference 0w..3w");
        // BS-P1-5: Shared transparent AutoStateGroup IDs
        for (String rel : List.of(
                "configuration/decoration/horizontal_banner.yml",
                "configuration/decoration/couplet.yml",
                "configuration/decoration/fu_character.yml")) {
            String yml = Files.readString(packDir.resolve(rel), StandardCharsets.UTF_8);
            check(!yml.contains("id: kaleidoscope/hidden_sapling_dry") && !yml.contains("type: sapling"),
                    rel + " must not consume sapling pool via hidden_sapling_dry");
            check(yml.contains("id: kaleidoscope/hidden_plant_dry"), rel + " must use shared plant dry ID");
            check(yml.contains("id: kaleidoscope/hidden_kelp_wet"), rel + " must use shared kelp wet ID");
        }
        String eggplant = Files.readString(packDir.resolve("configuration/crop/eggplant.yml"), StandardCharsets.UTF_8);
        check(eggplant.contains("id: kaleidoscope/hidden_plant_dry"), "eggplant.yml must use shared plant dry ID");
        // Option 1 state & visual pool slimming contracts
        for (String rel : List.of("compat/kitchen-blocks.yml", "configuration/block/kitchen_blocks.yml")) {
            String yml = Files.readString(packDir.resolve(rel), StandardCharsets.UTF_8);
            check(!yml.contains("kaleidoscope_chinesefood/candied_skewer"), rel + " must share kaleidoscope/hidden_plant_dry");
            check(!yml.contains("id: kaleidoscope/hidden_sapling_dry") && !yml.contains("type: sapling"),
                    rel + " must not consume sapling pool via hidden_sapling_dry");
            check(!yml.contains("minecraft:tripwire["), rel + " must not use fixed higher_tripwire override");
            check(yml.contains("id: kaleidoscope/hidden_plant_dry"), rel + " candied skewers and corn_ristra must share kaleidoscope/hidden_plant_dry");
        }
        String freezerYml = Files.readString(packDir.resolve("configuration/appliance/freezer.yml"), StandardCharsets.UTF_8);
        check(freezerYml.contains("door_state:") && !freezerYml.contains("upper_open") && !freezerYml.contains("lower_open"),
                "freezer.yml must fold door properties into door_state(6)");
        String benchYml = Files.readString(packDir.resolve("configuration/furniture/bamboo_bench.yml"), StandardCharsets.UTF_8);
        check(!benchYml.contains("locked"), "bamboo_bench.yml must keep locked in BE");
        String pickleYml = Files.readString(packDir.resolve("configuration/appliance/pickle_jar.yml"), StandardCharsets.UTF_8);
        check(!pickleYml.contains("fermenting") && !pickleYml.contains("done:"), "pickle_jar.yml must keep fermenting/done in BE");
        String strawBedYml = Files.readString(packDir.resolve("configuration/furniture/straw_bed.yml"), StandardCharsets.UTF_8);
        int strawVariants = strawBedYml.indexOf("      variants:");
        check(strawVariants >= 0 && !strawBedYml.contains("        occupied:")
                && !strawBedYml.substring(strawVariants).contains("occupied="),
                "straw_bed.yml must not declare occupied property or variants");
        // BS-P1-6: No kaleidoscope_twilight/lang JSON collision + YAML lang + retired list + optimized font.ttf
        check(!Files.exists(packDir.resolve("resourcepack/assets/kaleidoscope_twilight/lang")),
                "kaleidoscope_twilight/lang JSON dir must be removed");
        String twilightLang = Files.readString(packDir.resolve("configuration/lang/twilight.yml"), StandardCharsets.UTF_8);
        check(twilightLang.contains("item.kaleidoscope_twilight.frozen_bun")
                && twilightLang.contains("en_us:") && twilightLang.contains("zh_cn:"),
                "twilight.yml must provide en_us and zh_cn translations");
        String retired = Files.readString(projectDir.resolve("src/main/resources/retired-assets.list"), StandardCharsets.UTF_8);
        check(retired.contains("resourcepack/assets/kaleidoscope_twilight/lang/en_us.json")
                && retired.contains("resourcepack/assets/kaleidoscope_twilight/lang/zh_cn.json"),
                "retired-assets.list must retire old twilight lang files");
        long fontSize = Files.size(packDir.resolve("resourcepack/assets/kaleidoscope_chinesefood/font/font.ttf"));
        check(fontSize > 100_000 && fontSize < 4_000_000,
                "font.ttf must be optimized below 4 MB (actual: " + fontSize + ")");
        // CP-P2-1: source-data.zip acquirable_job_site.json marks stove optional
        try (ZipFile zip = new ZipFile(projectDir.resolve("src/main/resources/source-data.zip").toFile())) {
            ZipEntry entry = zip.getEntry("data/minecraft/tags/point_of_interest_type/acquirable_job_site.json");
            check(entry != null, "source-data.zip must contain acquirable_job_site.json");
            String json = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
            check(json.contains("\"required\": false") && json.contains("kaleidoscope_cookery:stove"),
                    "acquirable_job_site.json must mark stove required=false");
        }
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(needle, idx)) >= 0) {
            count++;
            idx += needle.length();
        }
        return count;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Contract failed: " + message);
        }
    }

    private static void checkThrows(Runnable action, String message) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException: " + message);
    }
}

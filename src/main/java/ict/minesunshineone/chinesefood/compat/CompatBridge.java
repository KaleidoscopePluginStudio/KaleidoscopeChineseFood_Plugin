package ict.minesunshineone.chinesefood.compat;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.item.Item;
import net.momirealms.craftengine.core.util.Direction;
import net.momirealms.craftengine.core.util.Key;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Typed bridge between main (Paper 1.21.1 API) and compat (MC 1.21.1-26.3 NMS + ByteBuddy).
 * Resolved once at initialization; zero runtime reflection on hot paths.
 */
public interface CompatBridge {
    final class Holder {
        private static volatile CompatBridge instance;

        private Holder() { }

        public static CompatBridge get() {
            CompatBridge current = instance;
            if (current != null) {
                return current;
            }
            synchronized (Holder.class) {
                if (instance == null) {
                    try {
                        Class<?> impl = Class.forName("ict.minesunshineone.chinesefood.compat.CompatServices");
                        instance = (CompatBridge) impl.getMethod("instance").invoke(null);
                    } catch (ReflectiveOperationException error) {
                        throw new IllegalStateException("Cannot initialize chinesefood compat bridge", error);
                    }
                }
                return instance;
            }
        }
    }

    static CompatBridge get() {
        return Holder.get();
    }

    void bootstrapChef(BootstrapContext context);

    boolean ownsChef();

    AutoCloseable createChefMetadata();

    AutoCloseable createChefWorkplaces(JavaPlugin plugin);

    AutoCloseable createChefAppearance();

    AutoCloseable createCroakerSpawns(JavaPlugin plugin);

    AutoCloseable createCroakerGameplay(JavaPlugin plugin);

    ChefTradeService chefTrades();

    StrawBedService strawBed();

    LavaSwimService lavaSwim();

    LanternService lanterns();

    FirecrackerService firecrackers();

    CroakerNativeService croakers();

    FuDoorService fuDoor();

    BowlContainerService bowlContainers();

    BlockUtilService blocks();

    record BuiltTrade(Object trade, Object holder, Object costStack, Object resultStack) { }

    record ChefTradeSpec(
            Key id,
            String profession,
            int level,
            Key input,
            int inputCount,
            Key result,
            int resultCount,
            int maxUses,
            int xp,
            float multiplier,
            Object trade,
            Object holder,
            Object costStack,
            Object resultStack,
            boolean enchanted) { }

    @FunctionalInterface
    interface ChefOfferCallback {
        Object apply(Object trade, Object offer, Object context);
    }

    @FunctionalInterface
    interface ChefCostCallback {
        Boolean test(Object offer, Object first, Object second);
    }

    @FunctionalInterface
    interface ChefPreviewCallback {
        Object project(Object player, int menuId, Object offers);
    }

    interface ChefTradeService {
        BuiltTrade buildTrade(Item input, Item output, int maxUses, int xp, float multiplier);

        List<Object> holders(Object set);

        Object holderSet(List<Object> holders);

        int costCount(Object offer);

        boolean profile(Object offer, Object expectedCost, Object expectedResult, int maxUses, int xp, float multiplier);

        Object createEnchantedEquipmentOffer(Object rawContext, Object rawResult, int basePrice, int uses, int xp, float multiplier);

        Object projectOffers(Object rawPlayer, int containerId, Object authoritative, BiFunction<Villager, Object, Item> ingredient);

        void syncLegacyTrades(List<ChefTradeSpec> entries, Consumer<Object> onOfferCreated);

        void clearLegacyTrades();

        AutoCloseable installHooks(
                BooleanSupplier active,
                BooleanSupplier hasCosts,
                BiFunction<Object, Object, Object> poolCallback,
                ChefOfferCallback offerCallback,
                ChefCostCallback costCallback,
                ChefPreviewCallback previewCallback);
    }

    interface StrawBedService {
        Object rule(Object level, Object pos);

        boolean destroyOnUse(Object rule);

        boolean canSleep(Object rule, Object level);

        Object sleep(Object rawPlayer, Direction facing, Object level, Object pos, Object rule);

        boolean succeeded(Object result);

        Component message(Object result);

        void begin(Object raw, Object pos);

        void position(Object raw, Object pos);

        void wake(Object raw);

        void incrementSleepStat(Player player);

        AutoCloseable installHooks(
                BooleanSupplier enabled,
                BooleanSupplier hasOrientation,
                BooleanSupplier hasSleepers,
                BiFunction<Object, Object, Boolean> start,
                BiFunction<Object, Object, Boolean> position,
                Function<Object, Boolean> valid,
                Function<Object, Object> facing,
                Consumer<Object> tick);
    }

    interface LavaSwimService {
        Object nativeOverride(Set<UUID> users, Object rawActor, String method);

        void syncActive();

        AutoCloseable installHooks(BooleanSupplier active, BiFunction<Object, String, Object> callback);
    }

    interface LanternService {
        void geometry(Object raw);

        void velocity(Object raw, double x, double y, double z);

        void move(Object raw, double riseSpeed);

        boolean canClearBlock(Location at);

        boolean clearBlock(Location at);

        boolean removeLanternBlock(Location at);

        void launchSound(Location at);

        Location source(Object rawSource);

        Object blockEntity(Location at);

        Object sourceItem(Object rawSource, int slot);

        boolean sourceOwns(Object rawSource, Object stack, int slot);

        int sourceSlot(Object source, Object stack);

        void consume(Object raw);

        AutoCloseable installDispenserHooks(BooleanSupplier enabled, BiFunction<Object, Object, Object> dispense);
    }

    interface FirecrackerService {
        void shootFromRotation(Snowball ball, Object nativeActor, float pitch, float yaw);

        boolean dispatchSuperHit(Object raw, Object result);

        AutoCloseable installHooks(BooleanSupplier enabled, BiPredicate<Object, Object> hit, Predicate<Object> skipEntityHit);
    }

    interface CroakerNativeService {
        byte flags(Object raw);

        float yaw(Object raw);

        int death(Object raw);

        boolean removed(Object raw);

        Object flagsPacket(int id, byte flags);

        int packetId(Object packet);

        List<Object> values(Object packet);

        void write(Object buffer, int id, List<Object> values);

        List<Object> hidden(List<Object> original, byte fallback);

        void setProjectionActive(boolean active);

        AutoCloseable installHooks(
                BooleanSupplier available,
                BooleanSupplier hasStates,
                Consumer<Object> tick,
                BiPredicate<Object, Object> metadata);
    }

    interface FuDoorService {
        int nativeKind(Object block);

        boolean nativeHandOpenable(Object block);

        void toggleNative(Object block, Object state, Object level, Object pos, Object player, boolean open);
    }

    interface BowlContainerService {
        Object blockContainer(Object level, Object pos, Object state);

        Inventory inventory(Object container);

        boolean canTake(Object destination, Object source, Object item, int slot);
    }

    interface BlockUtilService {
        void popResourceFromFaceUp(Object level, Object pos, Object itemStack);

        boolean mayUseItemAtUp(Object nativePlayer, Object blockPos, Object nativeItem);

        void commitWallBucket(
                Player player,
                EquipmentSlot hand,
                ItemStack input,
                Block target,
                BlockFace face,
                Location before,
                ImmutableBlockState ce);

        void openBannerEditor(
                JavaPlugin plugin,
                Player actor,
                Location target,
                String title,
                String currentText,
                int limit,
                Supplier<Boolean> stillValid,
                Consumer<String> onSubmit);

        void close(JavaPlugin plugin);
    }
}

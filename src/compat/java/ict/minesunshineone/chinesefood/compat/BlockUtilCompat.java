package ict.minesunshineone.chinesefood.compat;

import ict.minesunshineone.chinesefood.block.entity.WallText;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kaleidoscope.lib.compat.EntityClassResolver;
import net.kaleidoscope.lib.compat.EnvironmentCompat;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.plugin.user.BukkitServerPlayer;
import net.momirealms.craftengine.bukkit.util.DirectionUtils;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.bukkit.util.LocationUtils;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.util.VersionHelper;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.GameEvent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Statistic;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Block/bucket/dialog compat helpers across MC 1.21.1-26.3:
 * - LiquidBlockContainer.canPlaceLiquid (Player on 1.21.1 vs LivingEntity on 1.21.2+)
 * - EnvironmentAttributes.WATER_EVAPORATES (1.21.11+) vs EnvironmentCompat.waterEvaporates (<1.21.11)
 * - CriteriaTriggers.PLACED_BLOCK via EntityClassResolver
 * - Paper Dialog API (1.21.6+) vs chat-input fallback (1.21.1-1.21.5)
 */
final class BlockUtilCompat implements CompatBridge.BlockUtilService {
    private static final FluidState WATER_STATE = Fluids.WATER.defaultFluidState();
    private static final MethodHandle CAN_PLACE_LIQUID;
    private static final MethodHandle MAY_INTERACT;
    private static final Object PLACED_BLOCK_TRIGGER;
    private static final MethodHandle TRIGGER_PLACED_BLOCK;
    private static final boolean HAS_PAPER_DIALOG;

    static {
        try {
            Method canPlace = null;
            for (Method method : LiquidBlockContainer.class.getMethods()) {
                if ("canPlaceLiquid".equals(method.getName()) && method.getParameterCount() == 5) {
                    canPlace = method;
                    break;
                }
            }
            if (canPlace == null) {
                throw new NoSuchMethodException("LiquidBlockContainer.canPlaceLiquid");
            }
            CAN_PLACE_LIQUID = MethodHandles.publicLookup().unreflect(canPlace)
                    .asType(MethodType.methodType(boolean.class, Object.class, Object.class, Object.class, Object.class, Object.class, Object.class));

            Method mayInteract = null;
            for (Class<?> actorType : new Class<?>[] {
                    net.minecraft.world.entity.Entity.class,
                    net.minecraft.world.entity.player.Player.class}) {
                try {
                    mayInteract = Level.class.getMethod("mayInteract", actorType, BlockPos.class);
                    break;
                } catch (NoSuchMethodException ignored) {
                    // try next MC version signature
                }
            }
            if (mayInteract == null) {
                throw new NoSuchMethodException("Level.mayInteract");
            }
            MAY_INTERACT = MethodHandles.publicLookup().unreflect(mayInteract)
                    .asType(MethodType.methodType(boolean.class, Object.class, Object.class, Object.class));

            Class<?> criteriaClass = EntityClassResolver.criteriaTriggers();
            PLACED_BLOCK_TRIGGER = criteriaClass.getField("PLACED_BLOCK").get(null);
            Method trigger = null;
            for (Class<?> itemType : new Class<?>[] {
                    EntityClassResolver.itemInstanceOrStack(),
                    ItemStack.class}) {
                try {
                    trigger = PLACED_BLOCK_TRIGGER.getClass().getMethod("trigger",
                            ServerPlayer.class, BlockPos.class, itemType);
                    break;
                } catch (NoSuchMethodException ignored) {
                    // try next MC version signature
                }
            }
            if (trigger == null) {
                throw new NoSuchMethodException("CriteriaTriggers.PLACED_BLOCK.trigger");
            }
            TRIGGER_PLACED_BLOCK = MethodHandles.publicLookup().unreflect(trigger)
                    .asType(MethodType.methodType(void.class, Object.class, Object.class, Object.class, Object.class));
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
        boolean hasDialog;
        try {
            Class.forName("io.papermc.paper.dialog.Dialog");
            hasDialog = true;
        } catch (ClassNotFoundException missing) {
            hasDialog = false;
        }
        HAS_PAPER_DIALOG = hasDialog;
    }

    private static volatile JavaPlugin chatFallbackOwner;
    private static volatile ChatFallback chatFallback;

    @Override
    public void popResourceFromFaceUp(Object level, Object pos, Object itemStack) {
        Block.popResourceFromFace((Level) level, (BlockPos) pos, Direction.UP, (ItemStack) itemStack);
    }

    @Override
    public boolean mayUseItemAtUp(Object nativePlayer, Object blockPos, Object nativeItem) {
        return ((net.minecraft.world.entity.player.Player) nativePlayer)
                .mayUseItemAt((BlockPos) blockPos, Direction.UP, (ItemStack) nativeItem);
    }

    @Override
    public void commitWallBucket(
            Player player,
            EquipmentSlot hand,
            org.bukkit.inventory.ItemStack input,
            org.bukkit.block.Block target,
            BlockFace face,
            Location before,
            ImmutableBlockState ce) {
        Location location = target.getLocation();
        org.bukkit.inventory.ItemStack inHand = player.getInventory().getItem(hand);
        BukkitServerPlayer wrappedPlayer = BukkitAdaptor.adapt(player);
        if (wrappedPlayer == null || wrappedPlayer.isSimulatingInteraction()
                || player.hasCooldown(Material.WATER_BUCKET)) {
            return;
        }
        ServerPlayer actor = (ServerPlayer) wrappedPlayer.minecraftEntity();
        Level level = (Level) BukkitAdaptor.adapt(target.getWorld()).minecraftWorld();
        BlockPos pos = (BlockPos) LocationUtils.toBlockPos(target.getX(), target.getY(), target.getZ());
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LiquidBlockContainer container)) {
            return;
        }
        BlockPos adjacent = new BlockPos(
                target.getX() + face.getModX(),
                target.getY() + face.getModY(),
                target.getZ() + face.getModZ());
        Direction direction = (Direction) DirectionUtils.toNMSDirection(DirectionUtils.toDirection(face));
        ItemStack nativeHeld = (ItemStack) ItemStackUtils.wrap(inHand).minecraftItem();
        if (!canPlaceLiquid(container, actor, level, pos, state)
                || !target.getWorld().getWorldBorder().isInside(location)
                || !mayInteract(level, actor, pos)
                || !actor.mayUseItemAt(adjacent, direction, nativeHeld)
                || !BukkitCraftEngine.instance().antiGriefProvider().test(player, Flag.PLACE, location)
                || !unchanged(player, hand, input, target, before, ce, level, pos, state)) {
            return;
        }
        PlayerBucketEmptyEvent bucket = new PlayerBucketEmptyEvent(
                player, target, target, face, Material.WATER_BUCKET,
                new org.bukkit.inventory.ItemStack(Material.BUCKET), hand);
        if (!bucket.callEvent()
                || !unchanged(player, hand, input, target, before, ce, level, pos, state)
                || !canPlaceLiquid(container, actor, level, pos, state)) {
            return;
        }
        org.bukkit.inventory.ItemStack returned = bucket.getItemStack() == null
                ? org.bukkit.inventory.ItemStack.empty()
                : bucket.getItemStack().clone();
        boolean evaporates = VersionHelper.isOrAbove1_21_11
                ? Env26.waterEvaporates(level, pos)
                : EnvironmentCompat.waterEvaporates(target.getWorld(), location);
        if (evaporates) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            org.bukkit.World world = target.getWorld();
            world.playSound(location.clone().add(0.5, 0.5, 0.5), Sound.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS,
                    0.5f, 2.6f + (random.nextFloat() - random.nextFloat()) * 0.8f);
            for (int i = 0; i < 8; i++) {
                world.spawnParticle(Particle.LARGE_SMOKE,
                        location.clone().add(random.nextDouble(), random.nextDouble(), random.nextDouble()),
                        0, 0, 0, 0, 0);
            }
        } else {
            if (!container.placeLiquid(level, pos, state, WATER_STATE)) {
                return;
            }
            Location center = location.clone().add(0.5, 0.5, 0.5);
            target.getWorld().playSound(center, Sound.ITEM_BUCKET_EMPTY, SoundCategory.BLOCKS, 1.0f, 1.0f);
            target.getWorld().sendGameEvent(player, GameEvent.FLUID_PLACE, center.toVector());
        }
        try {
            TRIGGER_PLACED_BLOCK.invokeExact(PLACED_BLOCK_TRIGGER, (Object) actor, (Object) pos, (Object) nativeHeld);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot trigger PLACED_BLOCK criterion", error);
        }
        player.incrementStatistic(Statistic.USE_ITEM, Material.WATER_BUCKET);
        if (player.getGameMode() != GameMode.CREATIVE
                || !returned.equals(new org.bukkit.inventory.ItemStack(Material.BUCKET))) {
            ItemStack out = ItemUtils.createFilledResult(
                    nativeHeld, actor, (ItemStack) ItemStackUtils.wrap(returned).minecraftItem());
            player.getInventory().setItem(hand, ItemStackUtils.asCraftMirror(out));
        }
    }

    private static boolean mayInteract(Level level, ServerPlayer actor, BlockPos pos) {
        try {
            return (boolean) MAY_INTERACT.invokeExact((Object) level, (Object) actor, (Object) pos);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot test Level.mayInteract", error);
        }
    }

    private static boolean canPlaceLiquid(LiquidBlockContainer container, ServerPlayer actor,
                                          Level level, BlockPos pos, BlockState state) {
        try {
            return (boolean) CAN_PLACE_LIQUID.invokeExact(
                    (Object) container, (Object) actor, (Object) level, (Object) pos, (Object) state, (Object) Fluids.WATER);
        } catch (Throwable error) {
            throw new IllegalStateException("Cannot test LiquidBlockContainer.canPlaceLiquid", error);
        }
    }

    private static boolean unchanged(Player player, EquipmentSlot hand, org.bukkit.inventory.ItemStack input,
                                     org.bukkit.block.Block target, Location before, ImmutableBlockState ce,
                                     Level level, BlockPos pos, BlockState state) {
        return Bukkit.isOwnedByCurrentRegion(player)
                && Bukkit.isOwnedByCurrentRegion(target)
                && player.isValid()
                && !player.isDead()
                && player.getGameMode() != GameMode.SPECTATOR
                && player.getWorld() == target.getWorld()
                && player.getLocation().equals(before)
                && input.equals(player.getInventory().getItem(hand))
                && CraftEngineBlocks.getCustomBlockState(target) == ce
                && level.getBlockState(pos) == state;
    }

    @Override
    public void openBannerEditor(
            JavaPlugin plugin,
            Player actor,
            Location target,
            String title,
            String currentText,
            int limit,
            Supplier<Boolean> stillValid,
            Consumer<String> onSubmit) {
        Location blockLocation = target.clone();
        if (HAS_PAPER_DIALOG) {
            Dialog21_6.open(plugin, actor, blockLocation, title, currentText, limit, stillValid, onSubmit);
        } else {
            ensureChatFallback(plugin).begin(plugin, actor, blockLocation, title, limit, stillValid, onSubmit);
        }
    }

    @Override
    public void close(JavaPlugin plugin) {
        ChatFallback toClose = null;
        synchronized (BlockUtilCompat.class) {
            if (chatFallbackOwner == plugin) {
                toClose = chatFallback;
                chatFallback = null;
                chatFallbackOwner = null;
            }
        }
        if (toClose != null) {
            toClose.close();
        }
    }

    private static ChatFallback ensureChatFallback(JavaPlugin plugin) {
        ChatFallback current = chatFallback;
        if (current != null && chatFallbackOwner == plugin) {
            return current;
        }
        synchronized (BlockUtilCompat.class) {
            if (chatFallback == null || chatFallbackOwner != plugin) {
                ChatFallback created = new ChatFallback();
                plugin.getServer().getPluginManager().registerEvents(created, plugin);
                chatFallback = created;
                chatFallbackOwner = plugin;
            }
            return chatFallback;
        }
    }

    /** Isolated MC 1.21.11+ EnvironmentAttributes helper. */
    private static final class Env26 {
        static boolean waterEvaporates(Level level, BlockPos pos) {
            return level.environmentAttributes().getValue(
                    net.minecraft.world.attribute.EnvironmentAttributes.WATER_EVAPORATES, pos);
        }
    }

    /** Isolated Paper 1.21.6+ Dialog API helper. Never loaded on Paper 1.21.1-1.21.5. */
    private static final class Dialog21_6 {
        static void open(JavaPlugin plugin, Player actor, Location target, String title, String text, int limit,
                         Supplier<Boolean> stillValid, Consumer<String> onSubmit) {
            ClickCallback.Options options = ClickCallback.Options.builder()
                    .uses(1)
                    .lifetime(Duration.ofMinutes(2))
                    .build();
            DialogAction confirm = DialogAction.customClick((response, audience) -> {
                if (audience != actor) {
                    return;
                }
                String value = response.getText("value");
                if (value == null) {
                    return;
                }
                SafeScheduler.runRegion(plugin, target, () -> {
                    if (stillValid.get()) {
                        onSubmit.accept(value);
                    }
                });
            }, options);
            actor.showDialog(Dialog.create(builder -> builder.empty()
                    .base(DialogBase.builder(Component.text(title))
                            .canCloseWithEscape(true)
                            .inputs(List.of(DialogInput.text("value", Component.text("最多 " + limit + " 个字符"))
                                    .initial(WallText.limit(text, limit))
                                    // Leave room for a surrogate pair in every slot; submit enforces the slot count.
                                    .maxLength(limit * 2)
                                    .build()))
                            .build())
                    .type(DialogType.confirmation(
                            ActionButton.create(Component.text("确认"), null, 100, confirm),
                            ActionButton.create(Component.text("取消"), null, 100, null)))));
        }
    }

    /** Lightweight chat-input fallback on Paper 1.21.1-1.21.5 where Dialog API does not exist. */
    private static final class ChatFallback implements Listener {
        private record Pending(JavaPlugin plugin, Location target, long expiresAt, Supplier<Boolean> stillValid, Consumer<String> onSubmit) { }

        private final Map<UUID, Pending> sessions = new ConcurrentHashMap<>();

        void begin(JavaPlugin plugin, Player actor, Location target, String title, int limit,
                   Supplier<Boolean> stillValid, Consumer<String> onSubmit) {
            this.sessions.put(actor.getUniqueId(),
                    new Pending(plugin, target, System.currentTimeMillis() + 120_000L, stillValid, onSubmit));
            actor.sendMessage(Component.text(
                    "[" + title + "] 请在聊天栏输入内容（最多 " + limit + " 个字符），输入 cancel 取消：",
                    NamedTextColor.GOLD));
        }

        void close() {
            this.sessions.clear();
            HandlerList.unregisterAll(this);
        }

        @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
        public void onChat(AsyncChatEvent event) {
            Player actor = event.getPlayer();
            Pending pending = this.sessions.remove(actor.getUniqueId());
            if (pending == null || !pending.plugin().isEnabled()) {
                return;
            }
            if (System.currentTimeMillis() > pending.expiresAt()) {
                return;
            }
            event.setCancelled(true);
            String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
            if ("cancel".equalsIgnoreCase(plain.trim())) {
                actor.sendMessage(Component.text("已取消编辑。", NamedTextColor.GRAY));
                return;
            }
            SafeScheduler.runRegion(pending.plugin(), pending.target(), () -> {
                if (pending.stillValid().get()) {
                    pending.onSubmit().accept(plain);
                }
            });
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent event) {
            this.sessions.remove(event.getPlayer().getUniqueId());
        }
    }
}

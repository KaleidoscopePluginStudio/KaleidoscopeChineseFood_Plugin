package ict.minesunshineone.chinesefood.entity;

import net.kaleidoscope.lib.recipe.ItemPolicy;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import net.kaleidoscope.lib.item.Items;
import net.kaleidoscope.lib.plugin.AddonPlugin;
import net.kaleidoscope.lib.scheduler.SafeScheduler;
import net.kaleidoscope.lib.util.OwnedEntityCleanup;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.bukkit.util.ItemStackUtils;
import net.momirealms.craftengine.libraries.antigrieflib.Flag;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class KongmingLanterns implements Listener, AutoCloseable {
    public static final String ID = "kaleidoscope_chinesefood:kongming_lantern";
    public static final String MODEL = "show:kaleidoscope_chinesefood/kongming_lantern";
    public static final NamespacedKey MARK = new NamespacedKey("kaleidoscope_chinesefood", "flying_lantern");
    public static final NamespacedKey CLOCK = new NamespacedKey("kaleidoscope_chinesefood", "lantern_clock");
    public static final NamespacedKey OWNER = new NamespacedKey("kaleidoscope_chinesefood", "lantern_owner");
    private static final Display.Brightness BRIGHT = new Display.Brightness(15, 15);
    private static final int CLOCK_PERSIST_INTERVAL = 20;
    private static final float LANTERN_VIEW_RANGE = 1.5f;

    private final AddonPlugin plugin;
    private final CompatBridge.LanternService nativeLantern;
    private final LanternFlights<Flight> flights = new LanternFlights<>();
    private final Set<UUID> igniting = ConcurrentHashMap.newKeySet();
    private final Set<String> dispensing = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;

    private static final class Flight {
        final ItemDisplay display;
        final Object raw;
        final LanternMotion motion;
        final UUID owner;
        int life;
        int age;
        int lastBlockX = Integer.MIN_VALUE;
        int lastBlockY = Integer.MIN_VALUE;
        int lastBlockZ = Integer.MIN_VALUE;
        volatile ScheduledTask task;

        Flight(ItemDisplay display, int life, int age, UUID owner) {
            this.display = display;
            this.raw = BukkitAdaptor.adapt(display).minecraftEntity();
            this.motion = new LanternMotion(display.getUniqueId());
            this.life = life;
            this.age = age;
            this.owner = owner;
        }
    }

    public KongmingLanterns(AddonPlugin plugin) {
        this.plugin = plugin;
        this.nativeLantern = CompatBridge.get().lanterns();
    }

    public static long clock(int life, int age) {
        return ((long) age << 32) | (life & 0xffffffffL);
    }

    public static boolean known(Location at) {
        return at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4) && Bukkit.isOwnedByCurrentRegion(at);
    }

    public boolean marked(Entity entity) {
        return entity instanceof ItemDisplay
                && entity.getPersistentDataContainer().has(MARK, PersistentDataType.INTEGER)
                && Integer.valueOf(1).equals(entity.getPersistentDataContainer().get(MARK, PersistentDataType.INTEGER));
    }

    public void reloadLimits() {
        this.flights.reload(this.plugin.getConfig(), this.plugin.getLogger());
    }

    private boolean enabled() {
        return !this.closed && this.plugin.isEnabled() && this.plugin.features().enabled("lantern-launch") && ItemPolicy.special(ID);
    }

    public boolean canLaunch() {
        return enabled() && this.flights.available();
    }

    public boolean launch(Location at, Vector velocity, UUID owner, BooleanSupplier commit) {
        if (owner != null && !this.igniting.add(owner)) return false;
        try {
            return launchDisplay(at, velocity, owner, commit) != null;
        } finally {
            if (owner != null) this.igniting.remove(owner);
        }
    }

    private ItemDisplay launchDisplay(Location at, Vector velocity, UUID owner, BooleanSupplier commit) {
        if (!enabled() || !known(at)) return null;
        try (var reservation = this.flights.reserve()) {
            if (reservation == null) return null;
            ItemStack model = Items.create(MODEL, 1);
            if (model == null || model.isEmpty()) return null;
            // EntityAddToWorld fires inside spawn. Publish MARK only after the source has
            // committed, so a provisional display cannot be adopted or saved as a free flight.
            ItemDisplay display = at.getWorld().spawn(at, ItemDisplay.class, entity -> {
                entity.setPersistent(false);
                entity.setItemStack(model);
                entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                entity.setTransformation(new Transformation(new Vector3f(0, 0.5f, 0), new Quaternionf(), new Vector3f(1), new Quaternionf()));
                entity.setBrightness(BRIGHT);
                entity.setShadowRadius(0.3f);
                entity.setDisplayWidth(1);
                entity.setDisplayHeight(1);
                entity.setTeleportDuration(1);
                entity.setViewRange(LANTERN_VIEW_RANGE);
                entity.setGravity(false);
                entity.setInvulnerable(true);
                Object raw = BukkitAdaptor.adapt(entity).minecraftEntity();
                this.nativeLantern.geometry(raw);
                this.nativeLantern.velocity(raw, velocity.getX(), velocity.getY(), velocity.getZ());
            });
            boolean committed = false;
            Flight flight = null;
            try {
                if (!enabled() || !Bukkit.isOwnedByCurrentRegion(display) || !display.isValid()
                        || display.getWorld() != at.getWorld()) return null;
                flight = new Flight(display, reservation.lifetime(), 0, owner);
                if (!reservation.attach(display.getUniqueId(), flight) || !schedule(flight)) return null;
                persistClock(flight);
                PersistentDataContainer data = display.getPersistentDataContainer();
                if (owner != null) data.set(OWNER, PersistentDataType.STRING, owner.toString());
                if (!enabled() || !reservation.current(display.getUniqueId(), flight) || !display.isValid()
                        || !commit.getAsBoolean()) return null;
                committed = true;
                data.set(MARK, PersistentDataType.INTEGER, 1);
                display.setPersistent(true);
                return display;
            } finally {
                if (!committed) {
                    if (flight != null) detach(flight);
                    if (!Bukkit.isOwnedByCurrentRegion(display) || display.isValid()) {
                        OwnedEntityCleanup.discard(display, this.plugin.getLogger());
                    }
                }
            }
        }
    }

    private void adopt(ItemDisplay display) {
        if (this.closed || !this.plugin.isEnabled() || !Bukkit.isOwnedByCurrentRegion(display)
                || this.flights.get(display.getUniqueId()) != null) return;
        PersistentDataContainer data = display.getPersistentDataContainer();
        if ((data.has(CLOCK) && !data.has(CLOCK, PersistentDataType.LONG))
                || (data.has(OWNER) && !data.has(OWNER, PersistentDataType.STRING))) {
            display.remove();
            return;
        }
        long saved = data.getOrDefault(CLOCK, PersistentDataType.LONG, clock(LanternFlights.Limits.DEFAULT.lifetime(), 0));
        int life = (int) saved;
        int age = (int) (saved >>> 32);
        UUID owner = null;
        String source = data.get(OWNER, PersistentDataType.STRING);
        try {
            if (source != null) {
                owner = UUID.fromString(source);
            }
        } catch (IllegalArgumentException bad) {
            display.remove();
            return;
        }
        if (life <= 0 || age < 0 || (long) life + age > Integer.MAX_VALUE) {
            display.remove();
            return;
        }
        Flight flight = new Flight(display, life, age, owner);
        if (!this.flights.restore(display.getUniqueId(), flight)) return;
        boolean scheduled = false;
        try {
            scheduled = schedule(flight);
        } finally {
            // A retired scheduler normally means unload. Do not strand a live display.
            if (!scheduled && !this.closed && this.plugin.isEnabled()
                    && Bukkit.isOwnedByCurrentRegion(display) && display.isValid()) display.remove();
        }
    }

    private boolean schedule(Flight flight) {
        ItemDisplay display = flight.display;
        UUID id = display.getUniqueId();
        boolean scheduled = false;
        try {
            this.nativeLantern.geometry(flight.raw);
            flight.task = SafeScheduler.runEntityAtFixedRate(this.plugin, display, task -> {
                if (this.closed || !this.plugin.isEnabled() || !display.isValid()) {
                    task.cancel();
                    this.flights.remove(id, flight);
                    return;
                }
                try {
                    tick(flight);
                } catch (RuntimeException | Error error) {
                    detach(flight);
                    if (Bukkit.isOwnedByCurrentRegion(display) && display.isValid()) display.remove();
                    throw error;
                }
            }, () -> this.flights.remove(id, flight), 1, 1);
            scheduled = flight.task != null && this.flights.get(id) == flight;
            return scheduled;
        } finally {
            if (!scheduled) detach(flight);
        }
    }

    private void detach(Flight flight) {
        this.flights.remove(flight.display.getUniqueId(), flight);
        if (flight.task != null) flight.task.cancel();
    }

    private void tick(Flight flight) {
        if (flight.life <= 0) {
            flight.display.remove();
            return;
        }
        flight.age++;
        this.nativeLantern.move(flight.raw, flight.motion.riseSpeed);
        flight.display.setRotation(-flight.motion.spin(), 0);
        flight.life--;
        if (flight.age % CLOCK_PERSIST_INTERVAL == 0) {
            persistClock(flight);
        }
        World world = flight.display.getWorld();
        double y = flight.display.getY();
        if (flight.age > 1) {
            int bx = (int) Math.floor(flight.display.getX());
            int by = (int) Math.floor(y);
            int bz = (int) Math.floor(flight.display.getZ());
            if (bx != flight.lastBlockX || by != flight.lastBlockY || bz != flight.lastBlockZ) {
                flight.lastBlockX = bx;
                flight.lastBlockY = by;
                flight.lastBlockZ = bz;
                int cx = bx >> 4;
                int cz = bz >> 4;
                if (world.isChunkLoaded(cx, cz) && Bukkit.isOwnedByCurrentRegion(world, cx, cz)) {
                    if (!world.getBlockAt(bx, by + 1, bz).getType().isAir()) {
                        clear(flight, new Location(world, bx, by + 1, bz));
                    }
                    if (!flight.display.isValid()) {
                        return;
                    }
                    if (world.getBlockAt(bx, by, bz).getType() == Material.WATER) {
                        flight.display.remove();
                        return;
                    }
                }
            }
        }
        if (flight.life <= 0 || y > world.getMaxHeight() + 20) {
            flight.display.remove();
        }
    }

    private void clear(Flight flight, Location at) {
        // Dispenser-launched or ownerless lanterns must never destroy blocks; extinguish on obstruction.
        if (flight.owner == null) {
            flight.display.remove();
            return;
        }
        if (!this.nativeLantern.canClearBlock(at)) {
            return;
        }
        Player actor = Bukkit.getPlayer(flight.owner);
        if (actor == null || !Bukkit.isOwnedByCurrentRegion(actor) || actor.getWorld() != at.getWorld()
                || !BukkitCraftEngine.instance().antiGriefProvider().test(actor, Flag.BREAK, at)) {
            return;
        }
        BlockData before = at.getBlock().getBlockData();
        Object container = this.nativeLantern.blockEntity(at);
        if (container != null) {
            return;
        }
        EntityChangeBlockEvent event = new EntityChangeBlockEvent(flight.display, at.getBlock(), Material.AIR.createBlockData());
        if (!event.callEvent() || !flight.display.isValid() || !Bukkit.isOwnedByCurrentRegion(flight.display)
                || !known(at) || !at.getBlock().getBlockData().equals(before)
                || this.nativeLantern.blockEntity(at) != null
                || !this.nativeLantern.canClearBlock(at)) {
            return;
        }
        this.nativeLantern.clearBlock(at);
    }

    @EventHandler
    public void added(EntityAddToWorldEvent event) {
        if (!this.closed && event.getEntity() instanceof ItemDisplay display
                && Bukkit.isOwnedByCurrentRegion(display) && marked(display)) {
            adopt(display);
        }
    }

    // Saved displays already contain the model. Recovery does not need a CE reload event.
    public void recoverLoaded() {
        if (this.closed) return;
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                int x = chunk.getX();
                int z = chunk.getZ();
                SafeScheduler.runRegion(this.plugin, world, x, z, () -> {
                    if (this.closed || !world.isChunkLoaded(x, z) || !Bukkit.isOwnedByCurrentRegion(world, x, z)) {
                        return;
                    }
                    if (!chunk.isEntitiesLoaded()) return;
                    for (Entity entity : chunk.getEntities()) {
                        if (Bukkit.isOwnedByCurrentRegion(entity) && marked(entity)) {
                            adopt((ItemDisplay) entity);
                        }
                    }
                });
            }
        }
    }

    private static void persistClock(Flight flight) {
        flight.display.getPersistentDataContainer().set(CLOCK, PersistentDataType.LONG, clock(flight.life, flight.age));
    }

    @EventHandler
    public void chunkUnload(ChunkUnloadEvent event) {
        if (!this.flights.isEmpty() && event.getChunk().isEntitiesLoaded()) {
            for (Entity entity : event.getChunk().getEntities()) saveIfTracked(entity);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void entitiesUnload(EntitiesUnloadEvent event) {
        if (this.flights.isEmpty()) return;
        for (Entity entity : event.getEntities()) {
            Flight flight = saveIfTracked(entity);
            if (flight != null) detach(flight);
        }
    }

    private Flight saveIfTracked(Entity entity) {
        if (entity instanceof ItemDisplay) {
            Flight flight = this.flights.get(entity.getUniqueId());
            if (flight != null && flight.display == entity && Bukkit.isOwnedByCurrentRegion(flight.display)) {
                persistClock(flight);
                return flight;
            }
        }
        return null;
    }

    @EventHandler
    public void removed(EntityRemoveFromWorldEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof ItemDisplay)) return;
        Flight flight = this.flights.get(entity.getUniqueId());
        if (flight != null && flight.display == entity) {
            detach(flight);
            if (Bukkit.isOwnedByCurrentRegion(entity) && !entity.isDead()) persistClock(flight);
        }
    }

    public Object dispense(Object source, Object raw) {
        ItemStack stack = ItemStackUtils.asCraftMirror(raw);
        if (!Items.id(stack).equals(ID)) {
            return null;
        }
        Location at = this.nativeLantern.source(source);
        if (!known(at)) return raw;
        if (at.getBlock().getType() != Material.DISPENSER) {
            return null;
        }
        // A null result delegates to vanilla (and would eject the item).
        if (!canLaunch()) return raw;
        int slot = this.nativeLantern.sourceSlot(source, raw);
        if (slot < 0) {
            return raw;
        }
        String key = at.getWorld().getUID() + ":" + at.getBlockX() + ":" + at.getBlockY() + ":" + at.getBlockZ();
        if (!this.dispensing.add(key)) {
            return raw;
        }
        try {
            ItemStack before = stack.clone();
            BlockData state = at.getBlock().getBlockData();
            BlockFace direction = ((Directional) state).getFacing();
            Location target = at.clone().add(direction.getModX(), direction.getModY(), direction.getModZ());
            if (!known(target) || stack.isEmpty()) {
                return this.nativeLantern.sourceItem(source, slot);
            }
            Vector velocity = new Vector(direction.getModX() * 0.3, 0.1, direction.getModZ() * 0.3);
            ItemStack item = before.clone();
            item.setAmount(1);
            BlockDispenseEvent event = new BlockDispenseEvent(at.getBlock(), item.clone(), velocity);
            if (!event.callEvent() || !event.getItem().isSimilar(item) || event.getItem().getAmount() != 1
                    || !known(at) || !stack.equals(before) || !at.getBlock().getBlockData().equals(state)
                    || !this.nativeLantern.sourceOwns(source, raw, slot)) {
                return this.nativeLantern.sourceItem(source, slot);
            }
            Vector motion = event.getVelocity();
            if (!Double.isFinite(motion.getX()) || !Double.isFinite(motion.getY()) || !Double.isFinite(motion.getZ())) {
                return this.nativeLantern.sourceItem(source, slot);
            }
            if (!launch(target.clone().add(0.5, 0.5, 0.5), motion, null, () -> {
                if (!known(at) || !stack.equals(before) || !at.getBlock().getBlockData().equals(state)
                        || !this.nativeLantern.sourceOwns(source, raw, slot)) return false;
                this.nativeLantern.consume(raw);
                return true;
            })) return this.nativeLantern.sourceItem(source, slot);
            this.nativeLantern.launchSound(target);
            return this.nativeLantern.sourceItem(source, slot);
        } finally {
            this.dispensing.remove(key);
        }
    }

    @Override
    public void close() {
        this.closed = true;
        for (Flight flight : this.flights.close()) {
            if (flight.task != null) flight.task.cancel();
            if (Bukkit.isOwnedByCurrentRegion(flight.display) && flight.display.isValid()) persistClock(flight);
        }
        this.igniting.clear();
        this.dispensing.clear();
    }
}

package ict.minesunshineone.chinesefood.entity;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import ict.minesunshineone.chinesefood.compat.CompatBridge;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.item.Items;
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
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

    private final JavaPlugin plugin;
    private final CompatBridge.LanternService nativeLantern;
    private final Map<UUID, Flight> flights = new ConcurrentHashMap<>();
    private final Set<String> dispensing = ConcurrentHashMap.newKeySet();
    private volatile boolean closed;
    private volatile boolean ready;
    private boolean recovered;

    private static final class Flight {
        final ItemDisplay display;
        final Object raw;
        final LanternMotion motion;
        final UUID owner;
        int life;
        int age;
        ScheduledTask task;

        Flight(ItemDisplay display, int life, int age, UUID owner) {
            this.display = display;
            this.raw = BukkitAdaptor.adapt(display).minecraftEntity();
            this.motion = new LanternMotion(display.getUniqueId());
            this.life = life;
            this.age = age;
            this.owner = owner;
        }
    }

    public KongmingLanterns(JavaPlugin plugin) {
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
                && Integer.valueOf(1).equals(entity.getPersistentDataContainer().get(MARK, PersistentDataType.INTEGER));
    }

    private boolean ensureReady() {
        if (this.ready) {
            return true;
        }
        ItemStack model = Items.create(MODEL, 1);
        if (model != null && !model.isEmpty()) {
            this.ready = true;
            return true;
        }
        return false;
    }

    public ItemDisplay spawn(Location at, Vector velocity, UUID owner) {
        if (this.closed || !this.plugin.isEnabled() || !known(at)) {
            return null;
        }
        ItemStack model = Items.create(MODEL, 1);
        if (model == null || model.isEmpty()) {
            return null;
        }
        this.ready = true;
        ItemDisplay result = at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.getPersistentDataContainer().set(MARK, PersistentDataType.INTEGER, 1);
            display.getPersistentDataContainer().set(CLOCK, PersistentDataType.LONG, clock(400, 0));
            if (owner != null) {
                display.getPersistentDataContainer().set(OWNER, PersistentDataType.STRING, owner.toString());
            }
            display.setItemStack(model);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            display.setTransformation(new Transformation(new Vector3f(0, 0.5f, 0), new Quaternionf(), new Vector3f(1), new Quaternionf()));
            display.setBrightness(BRIGHT);
            display.setShadowRadius(0.3f);
            display.setDisplayWidth(1);
            display.setDisplayHeight(1);
            display.setTeleportDuration(1);
            display.setViewRange(LANTERN_VIEW_RANGE);
            display.setGravity(false);
            display.setInvulnerable(true);
            display.setPersistent(true);
            Object raw = BukkitAdaptor.adapt(display).minecraftEntity();
            this.nativeLantern.geometry(raw);
            this.nativeLantern.velocity(raw, velocity.getX(), velocity.getY(), velocity.getZ());
        });
        if (!result.isValid()) {
            return null;
        }
        adopt(result);
        return result;
    }

    private void adopt(ItemDisplay display) {
        if (this.closed || !ensureReady() || !this.plugin.isEnabled()
                || !Bukkit.isOwnedByCurrentRegion(display) || this.flights.containsKey(display.getUniqueId())) {
            return;
        }
        PersistentDataContainer data = display.getPersistentDataContainer();
        long saved = data.getOrDefault(CLOCK, PersistentDataType.LONG, clock(400, 0));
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
        if (life < 0 || life > 400 || age < 0 || age > 400) {
            display.remove();
            return;
        }
        Flight flight = new Flight(display, life, age, owner);
        if (this.flights.putIfAbsent(display.getUniqueId(), flight) != null) {
            return;
        }
        this.nativeLantern.geometry(flight.raw);
        flight.task = display.getScheduler().runAtFixedRate(this.plugin, task -> {
            if (this.closed || !this.plugin.isEnabled() || !display.isValid()) {
                task.cancel();
                this.flights.remove(display.getUniqueId(), flight);
                return;
            }
            tick(flight);
        }, () -> this.flights.remove(display.getUniqueId(), flight), 1, 1);
        if (flight.task == null) {
            this.flights.remove(display.getUniqueId(), flight);
        }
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
        Location at = flight.display.getLocation();
        if (flight.age > 1) {
            Location above = at.clone().add(0, 1, 0);
            if (known(above) && !above.getBlock().getType().isAir()) {
                clear(flight, above);
            }
            if (!flight.display.isValid()) {
                return;
            }
            if (known(at) && at.getBlock().getType() == Material.WATER) {
                flight.display.remove();
                return;
            }
        }
        if (flight.life <= 0 || at.getY() > at.getWorld().getMaxHeight() + 20) {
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
        if (marked(event.getEntity())) {
            adopt((ItemDisplay) event.getEntity());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void reload(CraftEngineReloadEvent event) {
        if (this.closed) {
            return;
        }
        this.ready = true;
        if (this.recovered) {
            return;
        }
        this.recovered = true;
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                int x = chunk.getX();
                int z = chunk.getZ();
                Bukkit.getRegionScheduler().execute(this.plugin, world, x, z, () -> {
                    if (this.closed || !world.isChunkLoaded(x, z) || !Bukkit.isOwnedByCurrentRegion(world, x, z)) {
                        return;
                    }
                    for (Entity entity : world.getChunkAt(x, z).getEntities()) {
                        if (marked(entity) && Bukkit.isOwnedByCurrentRegion(entity)) {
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
        if (this.flights.isEmpty()) {
            return;
        }
        for (Entity entity : event.getChunk().getEntities()) {
            Flight flight = this.flights.get(entity.getUniqueId());
            if (flight != null && Bukkit.isOwnedByCurrentRegion(flight.display)) {
                persistClock(flight);
            }
        }
    }

    @EventHandler
    public void removed(EntityRemoveFromWorldEvent event) {
        Flight flight = this.flights.remove(event.getEntity().getUniqueId());
        if (flight != null) {
            if (!flight.display.isDead() && Bukkit.isOwnedByCurrentRegion(flight.display)) {
                persistClock(flight);
            }
            if (flight.task != null) {
                flight.task.cancel();
            }
        }
    }

    public Object dispense(Object source, Object raw) {
        if (this.closed || !this.plugin.isEnabled()) {
            return null;
        }
        ItemStack stack = ItemStackUtils.asCraftMirror(raw);
        if (!Items.id(stack).equals(ID)) {
            return null;
        }
        Location at = this.nativeLantern.source(source);
        if (!known(at) || at.getBlock().getType() != Material.DISPENSER) {
            return null;
        }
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
            BlockDispenseEvent event = new BlockDispenseEvent(at.getBlock(), item, velocity);
            if (!event.callEvent() || !event.getItem().isSimilar(item) || event.getItem().getAmount() != 1
                    || !known(at) || !stack.equals(before) || !at.getBlock().getBlockData().equals(state)
                    || !this.nativeLantern.sourceOwns(source, raw, slot)) {
                return this.nativeLantern.sourceItem(source, slot);
            }
            Vector motion = event.getVelocity();
            if (!Double.isFinite(motion.getX()) || !Double.isFinite(motion.getY()) || !Double.isFinite(motion.getZ())) {
                return this.nativeLantern.sourceItem(source, slot);
            }
            ItemDisplay lantern = spawn(target.clone().add(0.5, 0.5, 0.5), motion, null);
            if (lantern == null) {
                return this.nativeLantern.sourceItem(source, slot);
            }
            if (!known(at) || !stack.equals(before) || !at.getBlock().getBlockData().equals(state)
                    || !this.nativeLantern.sourceOwns(source, raw, slot)) {
                lantern.remove();
                return this.nativeLantern.sourceItem(source, slot);
            }
            this.nativeLantern.consume(raw);
            this.nativeLantern.launchSound(target);
            return this.nativeLantern.sourceItem(source, slot);
        } finally {
            this.dispensing.remove(key);
        }
    }

    @Override
    public void close() {
        this.closed = true;
        for (Flight flight : this.flights.values()) {
            if (flight.task != null) {
                flight.task.cancel();
            }
        }
        this.flights.clear();
        this.dispensing.clear();
    }
}

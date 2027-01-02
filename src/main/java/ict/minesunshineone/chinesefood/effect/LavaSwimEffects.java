package ict.minesunshineone.chinesefood.effect;

import ict.minesunshineone.chinesefood.compat.CompatBridge;
import ict.minesunshineone.chinesefood.plugin.KaleidoscopeChineseFoodPlugin;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kaleidoscope.lib.effect.EffectCategory;
import net.kaleidoscope.lib.effect.LivingEffects;
import net.kaleidoscope.lib.effect.TrackedLivingEffect;
import net.kaleidoscope.lib.plugin.FeatureSwitches;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageEvent;

public class LavaSwimEffects extends LivingEffects {
    public static final String ID = "kaleidoscope_chinesefood:lava_swim";
    private final Set<UUID> users = ConcurrentHashMap.newKeySet();
    private final FeatureSwitches features;
    private final TrackedLivingEffect tracked;
    private final CompatBridge.LavaSwimService nativeSwim;

    public LavaSwimEffects(KaleidoscopeChineseFoodPlugin plugin) {
        super(plugin, plugin.namespace());
        this.features = plugin.features();
        this.tracked = new TrackedLivingEffect(plugin, "lava_swim_prediction/tracked_v1");
        this.nativeSwim = CompatBridge.get().lavaSwim();
    }

    @Override
    protected void beforeRestore(LivingEntity actor) {
        KitchenEffectMigration.migrate(actor);
    }

    @Override
    protected Set<String> supported() {
        return Set.of(ID);
    }

    @Override
    public boolean effectEnabled(String id) {
        return !ID.equals(id) || features.enabled("lava-swimming");
    }

    @Override
    public EffectCategory effectCategory(String id) {
        return ID.equals(id) ? EffectCategory.BENEFICIAL : EffectCategory.NEUTRAL;
    }

    @Override
    protected int effectColor(String id) {
        return ID.equals(id) ? 16737792 : -1;
    }

    @Override
    public void start() {
        this.tracked.start();
        super.start();
    }

    @Override
    public void close() {
        try {
            this.users.clear();
            this.nativeSwim.syncActive();
            this.tracked.close();
        } finally {
            super.close();
        }
    }

    @Override
    protected void changed(LivingEntity actor) {
        boolean active = effectEnabled(ID) && has(actor, ID);
        if (active) {
            this.users.add(actor.getUniqueId());
        } else {
            this.users.remove(actor.getUniqueId());
        }
        this.nativeSwim.syncActive();
        this.tracked.update(actor, active);
    }

    @Override
    protected void departed(LivingEntity actor) {
        this.users.remove(actor.getUniqueId());
        this.nativeSwim.syncActive();
        this.tracked.departed(actor);
    }

    public boolean needed() {
        return !this.users.isEmpty() && effectEnabled(ID);
    }

    @Override
    protected void tick(LivingEntity actor, int tick) {
        // Finish on the owning entity thread, also clearing tracked prediction and the saved clock.
        if (!effectEnabled(ID)) remove(actor, ID);
    }

    public Object nativeOverride(Object rawActor, String method) {
        return effectEnabled(ID) ? this.nativeSwim.nativeOverride(this.users, rawActor, method) : null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent event) {
        if (this.users.isEmpty() || !effectEnabled(ID) || !has(event.getEntity().getUniqueId(), ID)) {
            return;
        }
        DamageType type = event.getDamageSource().getDamageType();
        if (type.equals(DamageType.LAVA) || type.equals(DamageType.IN_FIRE) || type.equals(DamageType.ON_FIRE)) {
            event.setCancelled(true);
        }
    }
}

package ict.minesunshineone.chinesefood.compat;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;

/**
 * Paper 1.21.4+ DATAPACK_DISCOVERY hook for Chef profession registration with 1.21.1 fallback.
 */
final class ChefBootstrapCompat {
    private ChefBootstrapCompat() { }

    static void register(BootstrapContext context) {
        try {
            Discovery1214.register(context);
        } catch (LinkageError legacyPaper1211) {
            // Paper 1.21.1 lacks LifecycleEvents.DATAPACK_DISCOVERY; register immediately if ready,
            // otherwise ChefRegistryCompat.loadExisting() will install and sync Bukkit registry on enable.
            try {
                ChefRegistryCompat.install();
            } catch (RuntimeException | LinkageError deferred) {
                context.getLogger().info("Deferring Chef registry install until plugin enable on Paper 1.21.1");
            }
        }
    }

    private static final class Discovery1214 {
        static void register(BootstrapContext context) {
            context.getLifecycleManager().registerEventHandler(
                    LifecycleEvents.DATAPACK_DISCOVERY,
                    event -> ChefRegistryCompat.install());
        }
    }
}

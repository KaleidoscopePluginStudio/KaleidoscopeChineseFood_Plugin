package ict.minesunshineone.chinesefood.bootstrap;

import ict.minesunshineone.chinesefood.compat.CompatBridge;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import net.kaleidoscope.lib.plugin.SourceDataBootstrap;

public final class ChineseFoodBootstrap implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        // This call must live in the addon: an older core cannot know our minimum ABI.
        try {
            net.kaleidoscope.lib.plugin.KaleidoscopeLibVersion.requireApiLevel(null, 15);
        } catch (NoClassDefFoundError | NoSuchMethodError missingApi) {
            throw new IllegalStateException("请先更新 KaleidoscopeCookeryPlugin（需要 kaleidoscope-lib API >= 15）", missingApi);
        }
        CompatBridge.get().bootstrapChef(context);
        new SourceDataBootstrap().bootstrap(context);
    }
}

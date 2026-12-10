package ict.minesunshineone.chinesefood.bootstrap;

import ict.minesunshineone.chinesefood.compat.CompatBridge;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import net.kaleidoscope.lib.plugin.SourceDataBootstrap;

public final class ChineseFoodBootstrap implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        CompatBridge.get().bootstrapChef(context);
        new SourceDataBootstrap().bootstrap(context);
    }
}

package com.ecolera.ecera.rules;

import com.ecolera.ecera.common.config.ImaginaryGameplay;
import com.mojang.brigadier.ParseResults;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import org.slf4j.LoggerFactory;

/** Optional Monetera integration. Only the active catalog is changed, never its data files. */
final class MoneteraGoods {
    private final Method catalog;
    private final Method allGoods;
    private final Method unregister;
    private final Method itemId;
    private final Method id;

    private MoneteraGoods(Class<?> data) throws ReflectiveOperationException {
        catalog = data.getMethod("goodsCatalog");
        var type = catalog.getReturnType();
        allGoods = type.getMethod("allGoods");
        unregister = type.getMethod("unregister", String.class);
        var good = Class.forName("com.monetera.mnera.core.TradeGood");
        itemId = good.getMethod("itemId");
        id = good.getMethod("id");
    }

    static Runnable connect(String dataClass) {
        try {
            var data = Class.forName(dataClass, false, MoneteraGoods.class.getClassLoader());
            return new MoneteraGoods(data)::filter;
        } catch (ReflectiveOperationException | LinkageError failure) {
            LoggerFactory.getLogger(MoneteraGoods.class)
                    .warn("Monetera catalog API unavailable", failure);
            return () -> {};
        }
    }

    // Monetera can also rebuild the catalog without a vanilla data-pack reload.
    static void afterReloadCommand(ParseResults<CommandSourceStack> parsed, Runnable filter) {
        for (var ctx = parsed.getContext(); ctx != null; ctx = ctx.getChild()) {
            var nodes = ctx.getNodes();
            if (nodes.size() >= 2
                    && nodes.get(0).getNode().getName().equals("mnera")
                    && nodes.get(1).getNode().getName().equals("reload")) {
                parsed.getContext().getSource().getServer().submitAsync(filter);
                return;
            }
        }
    }

    private void filter() {
        if (!WorldRules.disabled()) return;
        try {
            var current = catalog.invoke(null);
            for (Object good : (List<?>) allGoods.invoke(current)) {
                if (ImaginaryGameplay.IDS.contains(itemId.invoke(good))) {
                    unregister.invoke(current, id.invoke(good));
                }
            }
        } catch (ReflectiveOperationException failure) {
            LoggerFactory.getLogger(MoneteraGoods.class)
                    .warn("Could not filter Monetera goods", failure);
        }
    }
}

package org.seedatlas.xaero.mixin;

import org.seedatlas.xaero.integration.guimap.GuiMapHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.lib.client.config.ClientConfigManager;
import xaero.lib.common.config.option.ConfigOption;

/** NeoForge: zooming out further with the seed layer on; see {@link GuiMapHooks#unlimitedZoomOut}. */
@Mixin(value = ClientConfigManager.class, remap = false)
abstract class ClientConfigManagerMixin {
    @Inject(method = "getEffective(Lxaero/lib/common/config/option/ConfigOption;)Ljava/lang/Object;",
        at = @At("RETURN"), cancellable = true)
    private void seedAtlas$unlimitedZoomOut(ConfigOption<?> option, CallbackInfoReturnable<Object> cir) {
        if (GuiMapHooks.unlimitedZoomOut(option)) cir.setReturnValue(Boolean.TRUE);
    }
}

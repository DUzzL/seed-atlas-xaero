package org.seedatlas.xaero.mixin;

import org.seedatlas.xaero.integration.guimap.GuiMapHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.MapProcessor;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

/** NeoForge: GuiMap is about to draw its terrain; see {@link GuiMapHooks}. */
@Mixin(value = MapProcessor.class, remap = false)
abstract class MapProcessorMixin {
    @Inject(method = "getMultiTextureRenderTypeRenderers", at = @At("HEAD"))
    private void seedAtlas$beforeTerrain(CallbackInfoReturnable<MultiTextureRenderTypeRendererProvider> cir) {
        GuiMapHooks.beforeTerrain((MapProcessor)(Object)this);
    }
}

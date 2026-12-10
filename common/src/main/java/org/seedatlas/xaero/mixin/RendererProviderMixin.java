package org.seedatlas.xaero.mixin;

import net.minecraft.client.renderer.rendertype.RenderType;
import org.seedatlas.xaero.integration.guimap.GuiMapHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRenderer;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

/** NeoForge: GuiMap's terrain render type and batches; see {@link GuiMapHooks}. */
@Mixin(value = MultiTextureRenderTypeRendererProvider.class, remap = false)
abstract class RendererProviderMixin {
    @ModifyVariable(method = "getRenderer(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lxaero/map/graphics/renderer/multitexture/MultiTextureRenderTypeRenderer;", at = @At("HEAD"), argsOnly = true)
    private RenderType seedAtlas$exploredTerrainType(RenderType type) {
        return GuiMapHooks.terrainRenderType(type);
    }

    @Inject(method = "getRenderer(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lxaero/map/graphics/renderer/multitexture/MultiTextureRenderTypeRenderer;", at = @At("RETURN"))
    private void seedAtlas$rendererTaken(RenderType type, CallbackInfoReturnable<MultiTextureRenderTypeRenderer> cir) {
        GuiMapHooks.rendererTaken(cir.getReturnValue());
    }

    @Inject(method = "draw", at = @At("RETURN"))
    private void seedAtlas$afterDraw(MultiTextureRenderTypeRenderer renderer, CallbackInfo ci) {
        GuiMapHooks.afterDraw(renderer);
    }
}

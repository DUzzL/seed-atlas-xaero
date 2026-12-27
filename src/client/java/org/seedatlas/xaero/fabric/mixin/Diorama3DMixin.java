package org.seedatlas.xaero.fabric.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.seedatlas.xaero.fabric.Map3DSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional: puts the seed layer into the 3D view of Xaero's Map: 3D when that mod is installed. */
@Pseudo
@Mixin(targets = "com.kuronami.xaerodiorama.client.Diorama3D", remap = false)
abstract class Diorama3DMixin {
    @Shadow private static boolean picked;
    @Shadow private static int pickedX;
    @Shadow private static int pickedZ;

    @Shadow
    private static GuiRenderState renderState() {
        throw new AssertionError();
    }

    @WrapOperation(method = "draw", require = 0, at = @At(value = "INVOKE",
        target = "Lcom/kuronami/xaerodiorama/client/DrawTilesInvoker;invoke(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;IZLjava/lang/Runnable;F)V"))
    private static void seedAtlas$drawSeedLayer(
        Object viewport, Object graphics, Object level, Object view, Object frame,
        int overlays, boolean flag, Runnable lit, float night, Operation<Void> original
    ) {
        Map3DSupport.draw(renderState(), view, night, false);
        original.call(viewport, graphics, level, view, frame, overlays, flag, lit, night);
        Map3DSupport.draw(renderState(), view, night, true);
    }

    /** Markers over unexplored land stand on the predicted ground. */
    @ModifyVariable(method = "terrainY", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private static double seedAtlas$seedGround(double fallback, double x, double z, double unused) {
        return Map3DSupport.groundY(x, z, fallback);
    }

    @Inject(method = "pickBlock", at = @At("TAIL"), require = 0)
    private static void seedAtlas$pickSeedGround(CallbackInfo ci) {
        Map3DSupport.pick(picked, pickedX, pickedZ);
    }
}

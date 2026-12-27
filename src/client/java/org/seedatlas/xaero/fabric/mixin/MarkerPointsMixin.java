package org.seedatlas.xaero.fabric.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.seedatlas.xaero.integration.marker.SeedAtlasStructureMarker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Optional: Xaero's Map: 3D leaves elements without a height at their 2D position. */
@Pseudo
@Mixin(targets = "com.kuronami.xaerodiorama.client.MarkerPoints", remap = false)
abstract class MarkerPointsMixin {
    @ModifyReturnValue(method = "ownY", at = @At("RETURN"), require = 0)
    private static double seedAtlas$structureHeight(double y, @Local(argsOnly = true, ordinal = 0) Object element) {
        if (!(element instanceof SeedAtlasStructureMarker marker)) return y;
        // Only the fallback where no ground is known; sea level when the structure's height is unknown too.
        return marker.y() == Integer.MIN_VALUE ? 63 : marker.y();
    }
}

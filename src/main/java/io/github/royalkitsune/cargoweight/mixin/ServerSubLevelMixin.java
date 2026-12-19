package io.github.royalkitsune.cargoweight.mixin;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.royalkitsune.cargoweight.CargoTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerSubLevel.class, remap = false)
public abstract class ServerSubLevelMixin {
    /** Sable rebuilds mass from blocks only; re-add cargo afterwards. */
    @Inject(method = "buildMassTracker", at = @At("TAIL"))
    private void cargoweight$afterBuildMassTracker(final CallbackInfo ci) {
        CargoTracker.onMassTrackerRebuilt((ServerSubLevel) (Object) this);
    }
}

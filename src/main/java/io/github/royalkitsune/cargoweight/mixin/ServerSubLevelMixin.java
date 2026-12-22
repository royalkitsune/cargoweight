package io.github.royalkitsune.cargoweight.mixin;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.github.royalkitsune.cargoweight.ShipCargoTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sable rebuilds a ship's mass from its blocks only, so the cargo has to be added again afterwards. */
@Mixin(value = ServerSubLevel.class, remap = false)
public abstract class ServerSubLevelMixin {
    @Inject(method = "buildMassTracker", at = @At("TAIL"))
    private void cargoweight$afterMassRebuilt(final CallbackInfo callback) {
        ShipCargoTracker.onShipMassRebuilt((ServerSubLevel) (Object) this);
    }
}

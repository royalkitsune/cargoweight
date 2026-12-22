package io.github.royalkitsune.cargoweight.mixin;

import io.github.royalkitsune.cargoweight.ShipCargoTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every BlockEntity#setChanged call ends up here, and Create item vaults call this directly when their
 * items change, so this one hook sees every container change.
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "blockEntityChanged(Lnet/minecraft/core/BlockPos;)V", at = @At("HEAD"))
    private void cargoweight$onBlockEntityChanged(final BlockPos pos, final CallbackInfo callback) {
        ShipCargoTracker.onBlockEntityChanged((Level) (Object) this, pos);
    }
}

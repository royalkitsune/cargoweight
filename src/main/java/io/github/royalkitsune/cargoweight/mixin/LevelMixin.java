package io.github.royalkitsune.cargoweight.mixin;

import io.github.royalkitsune.cargoweight.CargoTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * BlockEntity#setChanged ends up here, and Create vaults call it directly when their items change.
 */
@Mixin(Level.class)
public abstract class LevelMixin {
    @Inject(method = "blockEntityChanged(Lnet/minecraft/core/BlockPos;)V", at = @At("HEAD"))
    private void cargoweight$onBlockEntityChanged(final BlockPos pos, final CallbackInfo ci) {
        CargoTracker.markDirty((Level) (Object) this, pos);
    }
}

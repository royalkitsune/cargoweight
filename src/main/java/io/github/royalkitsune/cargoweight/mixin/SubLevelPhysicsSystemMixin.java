package io.github.royalkitsune.cargoweight.mixin;

import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import io.github.royalkitsune.cargoweight.ShipCargoTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Removes a container's cargo weight before Sable removes the container block's own weight. */
@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
public abstract class SubLevelPhysicsSystemMixin {
    @Inject(method = "updateMassDataFromBlockChange", at = @At("HEAD"))
    private void cargoweight$beforeBlockMassChange(final SubLevel subLevel, final BlockPos pos, final BlockState oldState,
                                                   final BlockState newState, final boolean notifyPipeline,
                                                   final CallbackInfo callback) {
        // Only when the block itself changes, not when e.g. a barrel opens and only its state changes.
        if (oldState.getBlock() != newState.getBlock()) {
            ShipCargoTracker.onShipBlockReplaced(subLevel, pos);
        }
    }
}

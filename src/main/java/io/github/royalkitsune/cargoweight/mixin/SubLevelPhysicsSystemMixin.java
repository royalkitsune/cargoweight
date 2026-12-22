package io.github.royalkitsune.cargoweight.mixin;

import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import io.github.royalkitsune.cargoweight.CargoTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
public abstract class SubLevelPhysicsSystemMixin {
    /**
     * When a container block is replaced or broken, take its cargo off BEFORE Sable updates the block mass,
     * so a ship whose last block is removed still reaches zero mass and gets cleaned up by Sable.
     */
    @Inject(method = "updateMassDataFromBlockChange", at = @At("HEAD"))
    private void cargoweight$beforeBlockMassChange(final SubLevel subLevel, final BlockPos pos, final BlockState oldState,
                                                   final BlockState newState, final boolean notifyPipeline, final CallbackInfo ci) {
        if (oldState.getBlock() != newState.getBlock()) {
            CargoTracker.onContainerBlockReplaced(subLevel, pos);
        }
    }
}

package io.github.royalkitsune.cargoweight.mixin;

import io.github.royalkitsune.cargoweight.ShipCargoTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A container that is removed from a ship must lose its cargo weight. */
@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin {
    @Inject(method = "setRemoved()V", at = @At("HEAD"))
    private void cargoweight$onRemoved(final CallbackInfo callback) {
        final BlockEntity blockEntity = (BlockEntity) (Object) this;
        ShipCargoTracker.onBlockEntityChanged(blockEntity.getLevel(), blockEntity.getBlockPos());
    }
}

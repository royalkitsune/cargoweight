package io.github.royalkitsune.cargoweight.mixin;

import io.github.royalkitsune.cargoweight.CargoTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntity.class)
public abstract class BlockEntityMixin {
    @Inject(method = "setChanged()V", at = @At("HEAD"))
    private void cargoweight$onChanged(final CallbackInfo ci) {
        final BlockEntity self = (BlockEntity) (Object) this;
        CargoTracker.markDirty(self.getLevel(), self.getBlockPos());
    }

    @Inject(method = "setRemoved()V", at = @At("HEAD"))
    private void cargoweight$onRemoved(final CallbackInfo ci) {
        final BlockEntity self = (BlockEntity) (Object) this;
        CargoTracker.markDirty(self.getLevel(), self.getBlockPos());
    }
}

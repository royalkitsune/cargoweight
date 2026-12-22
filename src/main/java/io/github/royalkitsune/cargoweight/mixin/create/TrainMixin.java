package io.github.royalkitsune.cargoweight.mixin.create;

import com.simibubi.create.content.trains.entity.Train;
import io.github.royalkitsune.cargoweight.TrainCargo;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Train.class, remap = false)
public abstract class TrainMixin implements TrainCargo.Holder {
    @Unique private double cargoweight$cargo = 0.0;
    @Unique private int cargoweight$timer = 0;

    @Override
    public double cargoweight$getCargo() {
        return this.cargoweight$cargo;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void cargoweight$recount(final Level level, final CallbackInfo ci) {
        if (level == null || level.isClientSide()) return;
        if (--this.cargoweight$timer > 0) return;
        this.cargoweight$timer = TrainCargo.recountIntervalTicks();
        final double cargo = TrainCargo.count((Train) (Object) this);
        if (cargo >= 0.0) {
            this.cargoweight$cargo = cargo; // -1 = no carriage loaded right now: keep the last known value
        }
    }

    @Inject(method = "acceleration", at = @At("RETURN"), cancellable = true)
    private void cargoweight$acceleration(final CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValue() * TrainCargo.accelerationMultiplier((Train) (Object) this, this.cargoweight$cargo));
    }

    @Inject(method = "maxSpeed", at = @At("RETURN"), cancellable = true)
    private void cargoweight$maxSpeed(final CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValue() * TrainCargo.topSpeedMultiplier((Train) (Object) this, this.cargoweight$cargo));
    }

    @Inject(method = "maxTurnSpeed", at = @At("RETURN"), cancellable = true)
    private void cargoweight$maxTurnSpeed(final CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(cir.getReturnValue() * TrainCargo.topSpeedMultiplier((Train) (Object) this, this.cargoweight$cargo));
    }
}

package io.github.royalkitsune.cargoweight.mixin.create;

import com.simibubi.create.content.trains.entity.Train;
import io.github.royalkitsune.cargoweight.TrainCargoEffects;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create reads a train's acceleration, top speed and curve top speed from these three methods,
 * both when a player drives and when a schedule does, so scaling their results is enough.
 */
@Mixin(value = Train.class, remap = false)
public abstract class TrainMixin implements TrainCargoEffects.CargoHolder {
    @Unique
    private double cargoweight$cargoMass = 0.0;
    @Unique
    private int cargoweight$ticksUntilRecount = 0;

    @Override
    public double cargoweight$getCargoMass() {
        return this.cargoweight$cargoMass;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void cargoweight$recountCargo(final Level level, final CallbackInfo callback) {
        if (level == null || level.isClientSide()) {
            return;
        }
        this.cargoweight$ticksUntilRecount--;
        if (this.cargoweight$ticksUntilRecount > 0) {
            return;
        }
        this.cargoweight$ticksUntilRecount = TrainCargoEffects.ticksBetweenRecounts();

        final double cargoMass = TrainCargoEffects.countCargoMass((Train) (Object) this);
        final boolean anyCarriageLoaded = cargoMass >= 0.0;
        if (anyCarriageLoaded) {
            this.cargoweight$cargoMass = cargoMass;
        }
        // Otherwise keep the last known cargo while the train travels through unloaded chunks.
    }

    @Inject(method = "acceleration", at = @At("RETURN"), cancellable = true)
    private void cargoweight$scaleAcceleration(final CallbackInfoReturnable<Float> callback) {
        final float multiplier = TrainCargoEffects.accelerationMultiplier((Train) (Object) this, this.cargoweight$cargoMass);
        callback.setReturnValue(callback.getReturnValue() * multiplier);
    }

    @Inject(method = "maxSpeed", at = @At("RETURN"), cancellable = true)
    private void cargoweight$scaleTopSpeed(final CallbackInfoReturnable<Float> callback) {
        final float multiplier = TrainCargoEffects.topSpeedMultiplier((Train) (Object) this, this.cargoweight$cargoMass);
        callback.setReturnValue(callback.getReturnValue() * multiplier);
    }

    @Inject(method = "maxTurnSpeed", at = @At("RETURN"), cancellable = true)
    private void cargoweight$scaleCurveTopSpeed(final CallbackInfoReturnable<Float> callback) {
        final float multiplier = TrainCargoEffects.topSpeedMultiplier((Train) (Object) this, this.cargoweight$cargoMass);
        callback.setReturnValue(callback.getReturnValue() * multiplier);
    }
}

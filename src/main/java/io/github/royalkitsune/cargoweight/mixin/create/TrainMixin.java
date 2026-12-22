package io.github.royalkitsune.cargoweight.mixin.create;

import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.graph.DimensionPalette;
import com.simibubi.create.content.trains.graph.TrackGraph;
import io.github.royalkitsune.cargoweight.CargoWeightConfig;
import io.github.royalkitsune.cargoweight.TrainCargoEffects;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

/**
 * Create reads a train's acceleration, top speed and curve top speed from these three methods,
 * both when a player drives and when a schedule does, so scaling their results is enough.
 *
 * <p>The cargo of each carriage is remembered, so carriages in unloaded chunks keep their weight,
 * and it is saved with the train so a restart does not reset it.
 */
@Mixin(value = Train.class, remap = false)
public abstract class TrainMixin implements TrainCargoEffects.CargoHolder {
    @Unique
    private static final String SAVE_KEY = "cargoweight:carriage_cargo_mass";

    @Unique
    private double[] cargoweight$massByCarriage = new double[0];
    @Unique
    private int cargoweight$ticksUntilRecount = 0;

    @Override
    public double cargoweight$getCargoMass() {
        double total = 0.0;
        for (final double carriageMass : this.cargoweight$massByCarriage) {
            total += carriageMass;
        }
        return total;
    }

    @Unique
    private double[] cargoweight$massByCarriage() {
        final int carriageCount = ((Train) (Object) this).carriages.size();
        if (this.cargoweight$massByCarriage.length != carriageCount) {
            this.cargoweight$massByCarriage = Arrays.copyOf(this.cargoweight$massByCarriage, carriageCount);
        }
        return this.cargoweight$massByCarriage;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void cargoweight$recountCargo(final Level level, final CallbackInfo callback) {
        if (level == null || level.isClientSide() || !CargoWeightConfig.TRAINS_ENABLED.get()) {
            return;
        }
        this.cargoweight$ticksUntilRecount--;
        if (this.cargoweight$ticksUntilRecount > 0) {
            return;
        }
        this.cargoweight$ticksUntilRecount = TrainCargoEffects.ticksBetweenRecounts();
        TrainCargoEffects.recountLoadedCarriages((Train) (Object) this, this.cargoweight$massByCarriage());
    }

    @Inject(method = "acceleration", at = @At("RETURN"), cancellable = true)
    private void cargoweight$scaleAcceleration(final CallbackInfoReturnable<Float> callback) {
        final float multiplier = TrainCargoEffects.accelerationMultiplier((Train) (Object) this, this.cargoweight$getCargoMass());
        callback.setReturnValue(callback.getReturnValue() * multiplier);
    }

    @Inject(method = "maxSpeed", at = @At("RETURN"), cancellable = true)
    private void cargoweight$scaleTopSpeed(final CallbackInfoReturnable<Float> callback) {
        final float multiplier = TrainCargoEffects.topSpeedMultiplier((Train) (Object) this, this.cargoweight$getCargoMass());
        callback.setReturnValue(callback.getReturnValue() * multiplier);
    }

    @Inject(method = "maxTurnSpeed", at = @At("RETURN"), cancellable = true)
    private void cargoweight$scaleCurveTopSpeed(final CallbackInfoReturnable<Float> callback) {
        final float multiplier = TrainCargoEffects.topSpeedMultiplier((Train) (Object) this, this.cargoweight$getCargoMass());
        callback.setReturnValue(callback.getReturnValue() * multiplier);
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void cargoweight$saveCargo(final DimensionPalette dimensions, final HolderLookup.Provider registries,
                                       final CallbackInfoReturnable<CompoundTag> callback) {
        final ListTag savedMasses = new ListTag();
        for (final double carriageMass : this.cargoweight$massByCarriage()) {
            savedMasses.add(DoubleTag.valueOf(carriageMass));
        }
        callback.getReturnValue().put(SAVE_KEY, savedMasses);
    }

    @Inject(method = "read", at = @At("RETURN"))
    private static void cargoweight$loadCargo(final CompoundTag tag, final HolderLookup.Provider registries,
                                              final Map<UUID, TrackGraph> trackNetworks, final DimensionPalette dimensions,
                                              final CallbackInfoReturnable<Train> callback) {
        final Train train = callback.getReturnValue();
        if (train == null || !tag.contains(SAVE_KEY, Tag.TAG_LIST)) {
            return;
        }
        final ListTag savedMasses = tag.getList(SAVE_KEY, Tag.TAG_DOUBLE);
        final double[] massByCarriage = new double[train.carriages.size()];
        for (int index = 0; index < massByCarriage.length && index < savedMasses.size(); index++) {
            massByCarriage[index] = savedMasses.getDouble(index);
        }
        ((TrainMixin) (Object) train).cargoweight$massByCarriage = massByCarriage;
    }
}

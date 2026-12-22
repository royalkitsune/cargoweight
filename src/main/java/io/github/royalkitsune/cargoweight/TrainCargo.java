package io.github.royalkitsune.cargoweight;

import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.MountedStorageManager;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Cargo on Create trains: a loaded train speeds up / brakes slower and has a lower top speed.
 * Only loaded from the Create train mixin, so Create classes are never touched without Create.
 */
public final class TrainCargo {
    private TrainCargo() {}

    public interface Holder {
        double cargoweight$getCargo();
    }

    public static int recountIntervalTicks() {
        return Math.max(20, CargoConfig.UPDATE_INTERVAL_TICKS.get());
    }

    /** @return total cargo mass, or -1 if no carriage of the train is loaded as an entity right now */
    public static double count(final Train train) {
        if (!CargoConfig.TRAINS_ENABLED.get()) return 0.0;
        double total = 0.0;
        boolean any = false;
        for (final Carriage carriage : train.carriages) {
            final CarriageContraptionEntity entity = carriage.anyAvailableEntity();
            if (entity == null) continue;
            final Contraption contraption = entity.getContraption();
            if (contraption == null) continue;
            final MountedStorageManager storage = contraption.getStorage();
            if (storage == null) continue;
            any = true;
            try {
                if (CargoConfig.COUNT_ITEMS.get()) {
                    final IItemHandler items = storage.getAllItems();
                    for (int i = 0; i < items.getSlots(); i++) total += CargoWeights.itemMass(items.getStackInSlot(i));
                }
                if (CargoConfig.COUNT_FLUIDS.get()) {
                    final IFluidHandler fluids = storage.getFluids();
                    for (int i = 0; i < fluids.getTanks(); i++) total += CargoWeights.fluidMass(fluids.getFluidInTank(i));
                }
            } catch (final IllegalStateException notReady) {
                // storage not initialised yet
            }
        }
        return any ? total : -1.0;
    }

    /** Text for /cargoweight train: the train the player rides, or the nearest one within 16 blocks. */
    public static net.minecraft.network.chat.Component describe(final net.minecraft.server.level.ServerPlayer player) {
        CarriageContraptionEntity found = player.getVehicle() instanceof final CarriageContraptionEntity riding ? riding : null;
        if (found == null) {
            double best = Double.MAX_VALUE;
            for (final CarriageContraptionEntity e : player.level().getEntitiesOfClass(CarriageContraptionEntity.class, player.getBoundingBox().inflate(16.0))) {
                final double d = e.distanceToSqr(player);
                if (d < best) { best = d; found = e; }
            }
        }
        if (found == null || found.getCarriage() == null || found.getCarriage().train == null) {
            return null;
        }
        final Train train = found.getCarriage().train;
        final double cargo = ((Holder) train).cargoweight$getCargo();
        return net.minecraft.network.chat.Component.literal(String.format(java.util.Locale.ROOT,
                "Train %s: cargo %.2f kpg over %d carriage(s), load %.0f%% | acceleration/braking x%.2f | top speed x%.2f",
                train.name.getString(), cargo, train.carriages.size(), load(train, cargo) * 100.0,
                accelerationMultiplier(train, cargo), topSpeedMultiplier(train, cargo)));
    }

    /** 0 = empty, 1 = every carriage carries the "full carriage" mass, capped at 3. */
    private static double load(final Train train, final double cargo) {
        final int carriages = Math.max(1, train.carriages.size());
        final double full = CargoConfig.TRAIN_FULL_CARRIAGE_MASS.get();
        if (full <= 0.0) return 0.0;
        return Math.min(3.0, cargo / carriages / full);
    }

    public static float accelerationMultiplier(final Train train, final double cargo) {
        if (cargo <= 0.0 || !CargoConfig.TRAINS_ENABLED.get() || !CargoConfig.TRAIN_ACCELERATION_EFFECT.get()) return 1.0f;
        final double lossAtFull = CargoConfig.TRAIN_ACCELERATION_LOSS.get() / 100.0;
        return (float) Math.max(0.1, 1.0 - lossAtFull * load(train, cargo));
    }

    public static float topSpeedMultiplier(final Train train, final double cargo) {
        if (cargo <= 0.0 || !CargoConfig.TRAINS_ENABLED.get() || !CargoConfig.TRAIN_TOP_SPEED_EFFECT.get()) return 1.0f;
        final double lossAtFull = CargoConfig.TRAIN_TOP_SPEED_LOSS.get() / 100.0;
        return (float) Math.max(CargoConfig.TRAIN_MIN_TOP_SPEED.get() / 100.0, 1.0 - lossAtFull * load(train, cargo));
    }
}

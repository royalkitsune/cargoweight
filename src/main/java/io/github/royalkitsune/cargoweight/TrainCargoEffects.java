package io.github.royalkitsune.cargoweight;

import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.MountedStorageManager;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cargo on Create trains: a loaded train speeds up and brakes more slowly, and has a lower top speed.
 * This class uses Create's classes, so only call it when Create is installed.
 */
public final class TrainCargoEffects {
    /** Load is capped so a hugely overloaded train still moves. */
    private static final double MAX_LOAD = 3.0;
    /** Acceleration never drops below this fraction. */
    private static final double MIN_ACCELERATION_FRACTION = 0.1;

    private TrainCargoEffects() {}

    /** Added to Create's Train class by TrainMixin. */
    public interface CargoHolder {
        double cargoweight$getCargoMass();
    }

    public static double getCargoMass(final Train train) {
        return ((CargoHolder) train).cargoweight$getCargoMass();
    }

    /** Trains whose cargo could not be read. Each one is logged only once. */
    private static final Set<UUID> UNREADABLE_TRAINS = ConcurrentHashMap.newKeySet();

    public static int ticksBetweenRecounts() {
        return Math.max(20, CargoWeightConfig.UPDATE_INTERVAL_TICKS.get());
    }

    /**
     * Recounts every carriage that is loaded in the world right now and updates its entry in
     * {@code massByCarriage}. Carriages that are not loaded keep their last known mass.
     */
    public static void recountLoadedCarriages(final Train train, final double[] massByCarriage) {
        for (int index = 0; index < train.carriages.size() && index < massByCarriage.length; index++) {
            final Carriage carriage = train.carriages.get(index);
            final CarriageContraptionEntity carriageEntity = carriage.anyAvailableEntity();
            if (carriageEntity == null) {
                continue;
            }
            final Contraption contraption = carriageEntity.getContraption();
            final MountedStorageManager storage = contraption == null ? null : contraption.getStorage();
            if (storage == null) {
                continue;
            }
            try {
                double carriageMass = 0.0;
                if (CargoWeightConfig.COUNT_ITEMS.get()) {
                    carriageMass += CargoMassCalculator.massOfInventory(storage.getAllItems());
                }
                if (CargoWeightConfig.COUNT_FLUIDS.get()) {
                    carriageMass += CargoMassCalculator.massOfFluids(storage.getFluids());
                }
                massByCarriage[index] = carriageMass;
            } catch (final IllegalStateException storageNotReady) {
                // Create throws this while a carriage's storage is still being set up. It is counted next time.
            } catch (final Throwable error) {
                // Never let a broken container stop Create's train tick.
                if (UNREADABLE_TRAINS.add(train.id)) {
                    CargoWeightMod.LOGGER.warn("Could not read the cargo of train {}; keeping its last known weight", train.name.getString(), error);
                }
            }
        }
    }

    /**
     * Gets how loaded the train is: 0 when empty, and 1 when the average cargo per carriage equals
     * {@code fullCarriageMass}. The value never exceeds {@code MAX_LOAD}.
     */
    public static double loadFraction(final Train train, final double cargoMass) {
        final double fullCarriageMass = CargoWeightConfig.TRAIN_FULL_CARRIAGE_MASS.get();
        if (fullCarriageMass <= 0.0) {
            return 0.0;
        }
        final int carriageCount = Math.max(1, train.carriages.size());
        return Math.min(MAX_LOAD, cargoMass / carriageCount / fullCarriageMass);
    }

    /** Multiplier for Create's acceleration and braking. */
    public static float accelerationMultiplier(final Train train, final double cargoMass) {
        if (cargoMass <= 0.0 || !CargoWeightConfig.TRAINS_ENABLED.get() || !CargoWeightConfig.TRAIN_ACCELERATION_EFFECT_ENABLED.get()) {
            return 1.0f;
        }
        final double lossWhenFull = CargoWeightConfig.TRAIN_ACCELERATION_LOSS_PERCENT.get() / 100.0;
        return (float) Math.max(MIN_ACCELERATION_FRACTION, 1.0 - lossWhenFull * loadFraction(train, cargoMass));
    }

    /** Multiplier for Create's top speed, used for straight track and curves. */
    public static float topSpeedMultiplier(final Train train, final double cargoMass) {
        if (cargoMass <= 0.0 || !CargoWeightConfig.TRAINS_ENABLED.get() || !CargoWeightConfig.TRAIN_TOP_SPEED_EFFECT_ENABLED.get()) {
            return 1.0f;
        }
        final double lossWhenFull = CargoWeightConfig.TRAIN_TOP_SPEED_LOSS_PERCENT.get() / 100.0;
        final double minimum = CargoWeightConfig.TRAIN_MIN_TOP_SPEED_PERCENT.get() / 100.0;
        return (float) Math.max(minimum, 1.0 - lossWhenFull * loadFraction(train, cargoMass));
    }

    /** Text for /cargoweight train, about the train the player rides or the nearest one within 16 blocks. */
    public static @Nullable Component describeNearestTrain(final ServerPlayer player) {
        final Train train = findNearestTrain(player);
        if (train == null) {
            return null;
        }
        final double cargoMass = getCargoMass(train);
        return Component.literal(String.format(Locale.ROOT,
                "Train %s: cargo %.2f kpg over %d carriage(s), load %.0f%% | acceleration/braking x%.2f | top speed x%.2f",
                train.name.getString(),
                cargoMass,
                train.carriages.size(),
                loadFraction(train, cargoMass) * 100.0,
                accelerationMultiplier(train, cargoMass),
                topSpeedMultiplier(train, cargoMass)));
    }

    private static @Nullable Train findNearestTrain(final ServerPlayer player) {
        CarriageContraptionEntity nearest = player.getVehicle() instanceof final CarriageContraptionEntity ridden ? ridden : null;
        if (nearest == null) {
            double nearestDistance = Double.MAX_VALUE;
            for (final CarriageContraptionEntity carriageEntity : player.level().getEntitiesOfClass(
                    CarriageContraptionEntity.class, player.getBoundingBox().inflate(16.0))) {
                final double distance = carriageEntity.distanceToSqr(player);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = carriageEntity;
                }
            }
        }
        if (nearest == null || nearest.getCarriage() == null) {
            return null;
        }
        return nearest.getCarriage().train;
    }
}

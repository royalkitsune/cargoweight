package io.github.royalkitsune.cargoweight;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * /cargoweight info    - weight of the ship you stand on or look at
 * /cargoweight train   - cargo and speed effect of the train you ride or the nearest one
 * /cargoweight recount - recount the ship now (operators only)
 */
public final class CargoWeightCommand {
    private static final double LOOK_DISTANCE = 8.0;

    private CargoWeightCommand() {}

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cargoweight")
                .then(Commands.literal("info").executes(context -> showShipInfo(context, false)))
                .then(Commands.literal("train").executes(CargoWeightCommand::showTrainInfo))
                .then(Commands.literal("recount")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> showShipInfo(context, true))));
    }

    private static int showShipInfo(final CommandContext<CommandSourceStack> context, final boolean recountFirst) {
        final CommandSourceStack source = context.getSource();
        final ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Run this as a player standing on or looking at a ship."));
            return 0;
        }
        final ServerSubLevel ship = findShip(player);
        if (ship == null) {
            source.sendFailure(Component.literal("No ship found. Stand on a ship or look at one."));
            return 0;
        }
        if (recountFirst) {
            ShipCargoTracker.recountNow(ship);
        }

        final ShipCargoTracker.ShipCargo cargo = ShipCargoTracker.getCargo(ship);
        final double totalMass = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        final double cargoMass = cargo == null ? 0.0 : cargo.totalCargoMass();
        final int loadedContainerBlocks = cargo == null ? 0 : cargo.loadedContainerBlockCount();

        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Ship mass %.2f kpg: blocks %.2f + cargo %.2f (%d loaded container blocks)",
                totalMass, totalMass - cargoMass, cargoMass, loadedContainerBlocks)), false);
        return 1;
    }

    private static int showTrainInfo(final CommandContext<CommandSourceStack> context) {
        final CommandSourceStack source = context.getSource();
        if (!ModList.get().isLoaded("create")) {
            source.sendFailure(Component.literal("Create is not installed."));
            return 0;
        }
        final ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Run this as a player on or near a train."));
            return 0;
        }
        final Component trainInfo = TrainCargoEffects.describeNearestTrain(player);
        if (trainInfo == null) {
            source.sendFailure(Component.literal("No train found. Sit on a train or stand within 16 blocks of one."));
            return 0;
        }
        source.sendSuccess(() -> trainInfo, false);
        return 1;
    }

    /** The ship the player stands on, or else the ship block they are looking at. */
    private static @Nullable ServerSubLevel findShip(final ServerPlayer player) {
        final SubLevel standingOn = Sable.HELPER.getTrackingSubLevel(player);
        if (standingOn instanceof final ServerSubLevel ship && !ship.isRemoved()) {
            return ship;
        }
        final HitResult lookingAt = player.pick(LOOK_DISTANCE, 1.0f, false);
        if (lookingAt.getType() == HitResult.Type.BLOCK && lookingAt instanceof final BlockHitResult blockHit) {
            final SubLevel lookingAtShip = Sable.HELPER.getContaining(player.level(), blockHit.getBlockPos());
            if (lookingAtShip instanceof final ServerSubLevel ship && !ship.isRemoved()) {
                return ship;
            }
        }
        return null;
    }
}

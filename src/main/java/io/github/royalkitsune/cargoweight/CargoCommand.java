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

import java.util.Locale;

public final class CargoCommand {
    private CargoCommand() {}

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cargoweight")
                .then(Commands.literal("info").executes(ctx -> info(ctx, false)))
                .then(Commands.literal("train").executes(CargoCommand::train))
                .then(Commands.literal("rescan").requires(s -> s.hasPermission(2)).executes(ctx -> info(ctx, true))));
    }

    private static int info(final CommandContext<CommandSourceStack> ctx, final boolean rescan) {
        final CommandSourceStack source = ctx.getSource();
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
        if (rescan) {
            CargoTracker.rescanNow(ship);
        }
        final CargoTracker.ShipCargo cargo = CargoTracker.get(ship);
        final double total = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        final double cargoMass = cargo == null ? 0.0 : cargo.totalCargo();
        final int blocks = cargo == null ? 0 : cargo.containerCount();
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Ship mass %.2f kpg: blocks %.2f + cargo %.2f (%d container blocks)",
                total, total - cargoMass, cargoMass, blocks)), false);
        return 1;
    }

    private static int train(final CommandContext<CommandSourceStack> ctx) {
        final CommandSourceStack source = ctx.getSource();
        if (!net.neoforged.fml.ModList.get().isLoaded("create")) {
            source.sendFailure(Component.literal("Create is not installed."));
            return 0;
        }
        final ServerPlayer player = source.getPlayer();
        if (player == null) return 0;
        final Component text = TrainCargo.describe(player);
        if (text == null) {
            source.sendFailure(Component.literal("No train found. Sit on a train or stand within 16 blocks of one."));
            return 0;
        }
        source.sendSuccess(() -> text, false);
        return 1;
    }

    private static ServerSubLevel findShip(final ServerPlayer player) {
        final SubLevel tracking = Sable.HELPER.getTrackingSubLevel(player);
        if (tracking instanceof final ServerSubLevel ship && !ship.isRemoved()) {
            return ship;
        }
        final HitResult hit = player.pick(8.0, 1.0f, false);
        if (hit instanceof final BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            final SubLevel looked = Sable.HELPER.getContaining(player.level(), blockHit.getBlockPos());
            if (looked instanceof final ServerSubLevel ship && !ship.isRemoved()) {
                return ship;
            }
        }
        return null;
    }
}

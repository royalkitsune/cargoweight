package io.github.royalkitsune.cargoweight;

import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(CargoWeightMod.MOD_ID)
public final class CargoWeightMod {
    public static final String MOD_ID = "cargoweight";
    public static final Logger LOGGER = LoggerFactory.getLogger("Cargo Weight");

    public CargoWeightMod(final IEventBus modEventBus, final ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, CargoWeightConfig.SPEC);

        modEventBus.addListener(CargoWeightMod::onConfigReloaded);
        NeoForge.EVENT_BUS.addListener(CargoWeightMod::onServerTick);
        NeoForge.EVENT_BUS.addListener(CargoWeightMod::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(CargoWeightMod::onTagsUpdated);
        NeoForge.EVENT_BUS.addListener(CargoWeightMod::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(CargoWeightMod::onServerStopped);
    }

    /** Weights may have changed, so recount every ship, even ones nobody is touching. */
    private static void onConfigReloaded(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == CargoWeightConfig.SPEC) {
            ShipCargoTracker.markAllShipsForRecount();
        }
    }

    private static void onServerTick(final ServerTickEvent.Post event) {
        ShipCargoTracker.tick();
    }

    private static void onRegisterCommands(final RegisterCommandsEvent event) {
        CargoWeightCommand.register(event.getDispatcher());
    }

    /** Item and fluid weights come from tags, so recount everything when datapacks reload. */
    private static void onTagsUpdated(final TagsUpdatedEvent event) {
        CargoMassCalculator.clearBlockMassCache();
        ShipCargoTracker.markAllShipsForRecount();
    }

    private static void onChunkLoad(final ChunkEvent.Load event) {
        if (event.getLevel() instanceof final Level level && !level.isClientSide()) {
            ShipCargoTracker.onChunkLoaded(level, event.getChunk().getPos());
        }
    }

    private static void onServerStopped(final ServerStoppedEvent event) {
        ShipCargoTracker.forgetAllShips();
    }
}

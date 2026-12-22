package io.github.royalkitsune.cargoweight;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(CargoWeight.MOD_ID)
public final class CargoWeight {
    public static final String MOD_ID = "cargoweight";
    public static final Logger LOGGER = LoggerFactory.getLogger("Cargo Weight");

    public CargoWeight(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, CargoConfig.SPEC);

        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> CargoTracker.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> CargoCommand.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> {
            CargoWeights.clearCache();
            CargoTracker.markAllDirty();
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> CargoTracker.clear());
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (e.getLevel() instanceof final net.minecraft.world.level.Level level && !level.isClientSide()) {
                CargoTracker.markChunkDirty(level, e.getChunk().getPos());
            }
        });
    }
}

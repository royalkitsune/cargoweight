package io.github.royalkitsune.cargoweight;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Keeps a per-ship ledger of how much cargo mass we added at each container position,
 * and applies only the difference to Sable's mass tracker when contents change.
 */
public final class CargoTracker {
    /** All cargo is added as a centred point mass, so add and remove always use the same centre. */
    private static final BlockState CARGO_STATE = Blocks.STONE.defaultBlockState();

    private static final Map<ServerSubLevel, ShipCargo> SHIPS = Collections.synchronizedMap(new WeakHashMap<>());

    private static long tickCount = 0;

    private CargoTracker() {}

    public static final class ShipCargo {
        final Long2DoubleOpenHashMap applied = new Long2DoubleOpenHashMap();
        volatile boolean dirty = true;
        long lastScanTick = Long.MIN_VALUE / 2;
        long lastFullScanTick = Long.MIN_VALUE / 2;

        public double totalCargo() {
            double total = 0.0;
            for (final double v : this.applied.values()) total += v;
            return total;
        }

        public int containerCount() {
            return this.applied.size();
        }
    }

    private static ShipCargo cargo(final ServerSubLevel ship) {
        return SHIPS.computeIfAbsent(ship, s -> new ShipCargo());
    }

    public static @Nullable ShipCargo get(final ServerSubLevel ship) {
        return SHIPS.get(ship);
    }

    /** Called from BlockEntity#setChanged / #setRemoved. Must stay cheap. */
    public static void markDirty(final @Nullable Level level, final BlockPos pos) {
        if (!(level instanceof final ServerLevel serverLevel)) {
            return;
        }
        final MinecraftServer server = serverLevel.getServer();
        if (!server.isSameThread()) {
            return; // the periodic full rescan picks this up
        }
        final SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        if (subLevel instanceof final ServerSubLevel ship && !ship.isRemoved()) {
            cargo(ship).dirty = true;
        }
    }

    /** Sable rebuilt the ship's mass from blocks only (load, assembly, recovery): our additions are gone. */
    public static void onMassTrackerRebuilt(final ServerSubLevel ship) {
        final ShipCargo cargo = cargo(ship);
        cargo.applied.clear();
        cargo.dirty = true;
        cargo.lastScanTick = Long.MIN_VALUE / 2;
    }

    /** A block at pos is being replaced: drop any cargo we added there right away (no Sable notify; Sable does that next). */
    public static void onContainerBlockReplaced(final SubLevel subLevel, final BlockPos pos) {
        if (!(subLevel instanceof final ServerSubLevel ship)) return;
        final ShipCargo cargo = SHIPS.get(ship);
        if (cargo == null) return;
        final long key = pos.asLong();
        if (!cargo.applied.containsKey(key)) return;
        final double old = cargo.applied.remove(key);
        final MassTracker self = ship.getSelfMassTracker();
        if (self != null && self.getCenterOfMass() != null && old != 0.0) {
            self.addBlockMass(ship.getLevel(), CARGO_STATE, pos, -old, null);
        }
        cargo.dirty = true;
    }

    public static void markChunkDirty(final Level level, final net.minecraft.world.level.ChunkPos chunkPos) {
        if (!(level instanceof ServerLevel)) return;
        final SubLevel subLevel = Sable.HELPER.getContaining(level, chunkPos);
        if (subLevel instanceof final ServerSubLevel ship && !ship.isRemoved()) {
            cargo(ship).dirty = true;
        }
    }

    public static void markAllDirty() {
        synchronized (SHIPS) {
            SHIPS.values().forEach(c -> c.dirty = true);
        }
    }

    public static void clear() {
        SHIPS.clear();
    }

    public static void tick(final MinecraftServer server) {
        tickCount++;
        if (SubLevelPhysicsSystem.IN_PHYSICS_STEP) {
            return;
        }
        final int interval = CargoConfig.UPDATE_INTERVAL_TICKS.get();
        final long fullRescanTicks = CargoConfig.FULL_RESCAN_SECONDS.get() * 20L;

        final List<Map.Entry<ServerSubLevel, ShipCargo>> ships;
        synchronized (SHIPS) {
            ships = new ArrayList<>(SHIPS.entrySet());
        }
        for (final Map.Entry<ServerSubLevel, ShipCargo> entry : ships) {
            final ServerSubLevel ship = entry.getKey();
            final ShipCargo cargo = entry.getValue();
            if (ship == null || ship.isRemoved()) {
                if (ship != null) SHIPS.remove(ship);
                continue;
            }
            if (tickCount - cargo.lastScanTick < interval) {
                continue;
            }
            final boolean fullDue = fullRescanTicks > 0 && tickCount - cargo.lastFullScanTick >= fullRescanTicks;
            if (!cargo.dirty && !fullDue) {
                continue;
            }
            try {
                rescan(ship, cargo);
            } catch (final Throwable t) {
                CargoWeight.LOGGER.error("Cargo recount failed for {}", ship, t);
            }
            cargo.dirty = false;
            cargo.lastScanTick = tickCount;
            cargo.lastFullScanTick = tickCount;
        }
    }

    /** Force a recount of one ship right now (command). */
    public static void rescanNow(final ServerSubLevel ship) {
        final ShipCargo cargo = cargo(ship);
        rescan(ship, cargo);
        cargo.dirty = false;
        cargo.lastScanTick = tickCount;
        cargo.lastFullScanTick = tickCount;
    }

    private static void rescan(final ServerSubLevel ship, final ShipCargo cargo) {
        final ServerLevel level = ship.getLevel();
        final Long2DoubleOpenHashMap target = new Long2DoubleOpenHashMap();
        final Map<BlockPos, List<BlockPos>> multiblocks = new HashMap<>();

        for (final PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            final LevelChunk chunk = holder.getChunk();
            if (chunk == null) continue;
            for (final BlockEntity be : chunk.getBlockEntities().values()) {
                if (be.isRemoved()) continue;
                final BlockState state = be.getBlockState();
                if (state.is(CargoTags.IGNORED)) continue;
                final BlockPos pos = be.getBlockPos().immutable();

                final BlockPos controller = MultiblockCompat.controllerOf(be);
                if (controller != null) {
                    multiblocks.computeIfAbsent(controller, c -> new ArrayList<>()).add(pos);
                    continue;
                }
                final double mass = CargoWeights.contentsOf(level, pos, be);
                if (mass > 0.0) target.put(pos.asLong(), mass);
            }
        }

        // A multiblock's inventory is counted once at its controller and spread over all its blocks,
        // so weight sits where the vault / tank really is.
        for (final Map.Entry<BlockPos, List<BlockPos>> group : multiblocks.entrySet()) {
            final BlockEntity controllerBe = level.getBlockEntity(group.getKey());
            if (controllerBe == null || controllerBe.getBlockState().is(CargoTags.IGNORED)) continue;
            final double mass = CargoWeights.contentsOf(level, group.getKey(), controllerBe);
            if (mass <= 0.0) continue;
            final double share = mass / group.getValue().size();
            for (final BlockPos member : group.getValue()) {
                target.put(member.asLong(), share);
            }
        }

        apply(ship, cargo, target);
    }

    private static void apply(final ServerSubLevel ship, final ShipCargo cargo, final Long2DoubleOpenHashMap target) {
        final MassTracker self = ship.getSelfMassTracker();
        if (self == null || self.getCenterOfMass() == null) {
            return;
        }
        final ServerLevel level = ship.getLevel();
        final double minChange = CargoConfig.MIN_CHANGE.get();
        final boolean log = CargoConfig.LOG_CHANGES.get();

        final LongOpenHashSet keys = new LongOpenHashSet(cargo.applied.keySet());
        keys.addAll(target.keySet());

        boolean changed = false;
        for (final long key : keys) {
            final double old = cargo.applied.get(key);
            final double now = target.get(key);
            final double delta = now - old;
            if (delta == 0.0) continue;
            // Small wobbles are skipped, but emptying or a first fill always applies.
            if (Math.abs(delta) < minChange && now != 0.0 && old != 0.0) continue;
            // Never let a partial change drive the ship's mass to zero or below (Sable would delete it).
            // Fully removing cargo is always allowed: then only real blocks are left.
            if (now != 0.0 && self.getMass() + delta <= 1.0e-3) continue;

            self.addBlockMass(level, CARGO_STATE, BlockPos.of(key), delta, null);
            if (now == 0.0) cargo.applied.remove(key);
            else cargo.applied.put(key, now);
            changed = true;
            if (log) {
                CargoWeight.LOGGER.info("Cargo at {} on {}: {} -> {} kpg", BlockPos.of(key), ship, old, now);
            }
        }

        if (changed) {
            ship.updateMergedMassData(1.0f);
            final SubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container instanceof final dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer serverContainer) {
                serverContainer.physicsSystem().getPipeline().onStatsChanged(ship);
            }
        }
    }
}

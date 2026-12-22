package io.github.royalkitsune.cargoweight;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.mass.MassTracker;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Adds the weight of stored items and fluids to Sable ships.
 *
 * <p>Sable keeps one mass total per ship. For each ship we remember how much cargo mass we have added at each
 * container position. When a container changes, the ship is marked for a recount; the recount works out the new
 * mass per position and passes only the difference to Sable.
 */
public final class ShipCargoTracker {
    /**
     * Sable places mass at the centre of a block shape. We always use a full block so that adding and later
     * removing cargo at a position uses exactly the same point.
     */
    private static final BlockState POINT_MASS_SHAPE = Blocks.STONE.defaultBlockState();

    /** Weak keys: a ship that Sable has dropped is forgotten automatically. */
    private static final Map<ServerSubLevel, ShipCargo> CARGO_BY_SHIP = Collections.synchronizedMap(new WeakHashMap<>());

    /** Containers whose contents could not be read. Each one is logged only once. */
    private static final Set<BlockPos> UNREADABLE_CONTAINERS = Collections.synchronizedSet(new HashSet<>());

    private static long serverTicks = 0;

    private ShipCargoTracker() {}

    /** What we know about one ship's cargo. */
    public static final class ShipCargo {
        /** Cargo mass [kpg] that we have added to Sable, by block position (BlockPos#asLong). */
        private final Long2DoubleOpenHashMap addedMassByPosition = new Long2DoubleOpenHashMap();
        private volatile boolean needsRecount = true;
        private long lastRecountTick = Long.MIN_VALUE / 2;

        public double totalCargoMass() {
            double total = 0.0;
            for (final double mass : this.addedMassByPosition.values()) {
                total += mass;
            }
            return total;
        }

        public int loadedContainerBlockCount() {
            return this.addedMassByPosition.size();
        }
    }

    public static @Nullable ShipCargo getCargo(final ServerSubLevel ship) {
        return CARGO_BY_SHIP.get(ship);
    }

    private static ShipCargo getOrCreateCargo(final ServerSubLevel ship) {
        return CARGO_BY_SHIP.computeIfAbsent(ship, newShip -> new ShipCargo());
    }

    private static @Nullable ServerSubLevel findShipAt(final Level level, final BlockPos pos) {
        final SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
        return subLevel instanceof final ServerSubLevel ship && !ship.isRemoved() ? ship : null;
    }

    // ---- Events that mark a ship for a recount ----

    /** Called whenever any block entity in any world changes or is removed, so it has to be cheap. */
    public static void onBlockEntityChanged(final @Nullable Level level, final BlockPos pos) {
        if (!(level instanceof final ServerLevel serverLevel) || !serverLevel.getServer().isSameThread()) {
            return; // Changes from other threads are caught by the regular full recount.
        }
        final ServerSubLevel ship = findShipAt(level, pos);
        if (ship != null) {
            getOrCreateCargo(ship).needsRecount = true;
        }
    }

    /** A chunk of a ship finished loading, so it may hold containers we have not counted yet. */
    public static void onChunkLoaded(final Level level, final ChunkPos chunkPos) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        final SubLevel subLevel = Sable.HELPER.getContaining(level, chunkPos);
        if (subLevel instanceof final ServerSubLevel ship && !ship.isRemoved()) {
            getOrCreateCargo(ship).needsRecount = true;
        }
    }

    /**
     * Sable rebuilt the ship's mass from its blocks alone (when the ship is loaded, assembled or recovered),
     * so all the cargo mass we had added is gone and has to be added again.
     */
    public static void onShipMassRebuilt(final ServerSubLevel ship) {
        keepBlocksInPlaceAfterRebuild(ship);
        final ShipCargo cargo = getOrCreateCargo(ship);
        cargo.addedMassByPosition.clear();
        cargo.needsRecount = true;
        cargo.lastRecountTick = Long.MIN_VALUE / 2;
    }

    /**
     * The block at {@code pos} is about to be replaced or broken. Remove its cargo now, before Sable takes off
     * the block's own mass, so a ship whose last block is broken still reaches zero mass and gets cleaned up.
     */
    public static void onShipBlockReplaced(final SubLevel subLevel, final BlockPos pos) {
        if (!(subLevel instanceof final ServerSubLevel ship)) {
            return;
        }
        final ShipCargo cargo = CARGO_BY_SHIP.get(ship);
        if (cargo == null || !cargo.addedMassByPosition.containsKey(pos.asLong())) {
            return;
        }
        final double removedMass = cargo.addedMassByPosition.remove(pos.asLong());
        final MassTracker shipMass = ship.getSelfMassTracker();
        if (shipMass != null && shipMass.getCenterOfMass() != null && removedMass != 0.0) {
            shipMass.addBlockMass(ship.getLevel(), POINT_MASS_SHAPE, pos, -removedMass, null);
        }
        cargo.needsRecount = true;
    }

    /**
     * Sable places a ship by its centre of mass. A rebuild drops the cargo, so the centre of mass moves.
     * Move the ship's position by the same amount, so its blocks stay exactly where they were.
     */
    private static void keepBlocksInPlaceAfterRebuild(final ServerSubLevel ship) {
        final MassTracker shipMass = ship.getSelfMassTracker();
        final Vector3dc blocksCenterOfMass = shipMass == null ? null : shipMass.getCenterOfMass();
        if (blocksCenterOfMass == null) {
            return; // The ship's blocks are not loaded yet. Sable sets the pose itself once they are.
        }
        final Pose3d pose = ship.logicalPose();
        final Vector3d centerShift = new Vector3d(blocksCenterOfMass).sub(pose.rotationPoint());
        if (centerShift.lengthSquared() < 1.0e-12) {
            return;
        }
        pose.position().add(pose.orientation().transform(centerShift, new Vector3d()));
        pose.rotationPoint().set(blocksCenterOfMass);
    }

    /**
     * The ship's centre of mass without our cargo, in the ship's own coordinates. Sable saves a ship's position
     * around its centre of mass and rebuilds that centre from blocks only when it loads the ship, so the
     * position must be saved around the same blocks-only centre, or a loaded ship would shift on every reload.
     */
    public static Vector3dc centerOfMassWithoutCargo(final ServerSubLevel ship, final Vector3dc centerOfMassWithCargo) {
        final ShipCargo cargo = CARGO_BY_SHIP.get(ship);
        final MassTracker shipMass = ship.getSelfMassTracker();
        if (cargo == null || shipMass == null || cargo.addedMassByPosition.isEmpty()) {
            return centerOfMassWithCargo;
        }
        final double totalMass = shipMass.getMass();
        final double cargoMass = cargo.totalCargoMass();
        final double blocksMass = totalMass - cargoMass;
        if (blocksMass <= 1.0e-6) {
            return centerOfMassWithCargo;
        }
        // centre with cargo = (blocksMass * blocksCentre + sum of cargo mass * cargo point) / totalMass
        final Vector3d weightedSum = new Vector3d(centerOfMassWithCargo).mul(totalMass);
        for (final Long2DoubleMap.Entry entry : cargo.addedMassByPosition.long2DoubleEntrySet()) {
            final BlockPos pos = BlockPos.of(entry.getLongKey());
            weightedSum.sub(new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).mul(entry.getDoubleValue()));
        }
        return weightedSum.div(blocksMass);
    }

    public static void markAllShipsForRecount() {
        synchronized (CARGO_BY_SHIP) {
            CARGO_BY_SHIP.values().forEach(cargo -> cargo.needsRecount = true);
        }
    }

    public static void forgetAllShips() {
        CARGO_BY_SHIP.clear();
    }

    // ---- Recounting ----

    /** Runs at the end of every server tick, outside Sable's physics step. */
    public static void tick() {
        serverTicks++;
        if (SubLevelPhysicsSystem.IN_PHYSICS_STEP) {
            return;
        }
        final int minTicksBetweenRecounts = CargoWeightConfig.UPDATE_INTERVAL_TICKS.get();
        final long fullRecountTicks = CargoWeightConfig.FULL_RECOUNT_SECONDS.get() * 20L;

        final List<Map.Entry<ServerSubLevel, ShipCargo>> ships;
        synchronized (CARGO_BY_SHIP) {
            ships = new ArrayList<>(CARGO_BY_SHIP.entrySet());
        }

        for (final Map.Entry<ServerSubLevel, ShipCargo> entry : ships) {
            final ServerSubLevel ship = entry.getKey();
            final ShipCargo cargo = entry.getValue();
            if (ship == null) {
                continue;
            }
            if (ship.isRemoved()) {
                CARGO_BY_SHIP.remove(ship);
                continue;
            }

            final long ticksSinceRecount = serverTicks - cargo.lastRecountTick;
            if (ticksSinceRecount < minTicksBetweenRecounts) {
                continue;
            }
            final boolean fullRecountDue = fullRecountTicks > 0 && ticksSinceRecount >= fullRecountTicks;
            if (!cargo.needsRecount && !fullRecountDue) {
                continue;
            }

            try {
                recount(ship, cargo);
            } catch (final Throwable error) {
                CargoWeightMod.LOGGER.error("Could not recount the cargo of {}", ship, error);
            }
        }
    }

    /** Recount one ship right away (used by /cargoweight recount). */
    public static void recountNow(final ServerSubLevel ship) {
        recount(ship, getOrCreateCargo(ship));
    }

    private static void recount(final ServerSubLevel ship, final ShipCargo cargo) {
        try {
            final CargoCount count = countCargo(ship);
            applyMassChanges(ship, cargo, count);
        } finally {
            // Even if something failed, wait for the next interval instead of retrying every tick.
            cargo.needsRecount = false;
            cargo.lastRecountTick = serverTicks;
        }
    }

    /** Cargo mass per container block, and which container (vault, tank or single block) each block belongs to. */
    private record CargoCount(Long2DoubleOpenHashMap massByPosition, Long2LongOpenHashMap containerByPosition) {
    }

    /** Counts the cargo in every container block of the ship. */
    private static CargoCount countCargo(final ServerSubLevel ship) {
        final ServerLevel level = ship.getLevel();
        final Long2DoubleOpenHashMap massByPosition = new Long2DoubleOpenHashMap();
        final Long2LongOpenHashMap containerByPosition = new Long2LongOpenHashMap();
        final Map<BlockPos, List<BlockPos>> multiblockMembersByController = new HashMap<>();

        for (final PlotChunkHolder chunkHolder : ship.getPlot().getLoadedChunks()) {
            final LevelChunk chunk = chunkHolder.getChunk();
            if (chunk == null) {
                continue;
            }
            for (final BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                if (blockEntity.isRemoved() || blockEntity.getBlockState().is(CargoTags.IGNORED_BLOCKS)) {
                    continue;
                }
                final BlockPos pos = blockEntity.getBlockPos().immutable();

                final BlockPos controllerPos = CreateMultiblockHelper.findControllerPos(blockEntity);
                if (controllerPos != null) {
                    multiblockMembersByController.computeIfAbsent(controllerPos, key -> new ArrayList<>()).add(pos);
                    continue;
                }

                final double mass = readContainerMass(level, pos, blockEntity);
                if (mass > 0.0) {
                    massByPosition.put(pos.asLong(), mass);
                    containerByPosition.put(pos.asLong(), pos.asLong());
                }
            }
        }

        // Count a vault or tank once, through its controller, then spread the mass evenly over all of its
        // blocks so the weight sits where the vault or tank really is.
        for (final Map.Entry<BlockPos, List<BlockPos>> multiblock : multiblockMembersByController.entrySet()) {
            final BlockPos controllerPos = multiblock.getKey();
            final List<BlockPos> members = multiblock.getValue();
            final BlockEntity controller = level.getBlockEntity(controllerPos);
            if (controller == null || controller.getBlockState().is(CargoTags.IGNORED_BLOCKS)) {
                continue;
            }
            final double mass = readContainerMass(level, controllerPos, controller);
            if (mass <= 0.0) {
                continue;
            }
            final double massPerBlock = mass / members.size();
            for (final BlockPos member : members) {
                massByPosition.put(member.asLong(), massPerBlock);
                containerByPosition.put(member.asLong(), controllerPos.asLong());
            }
        }

        return new CargoCount(massByPosition, containerByPosition);
    }

    /** Reads one container. A container that throws counts as empty, so it cannot block the rest of the ship. */
    private static double readContainerMass(final ServerLevel level, final BlockPos pos, final BlockEntity blockEntity) {
        try {
            return CargoMassCalculator.massOfContents(level, pos, blockEntity);
        } catch (final Throwable error) {
            if (UNREADABLE_CONTAINERS.add(pos.immutable())) {
                CargoWeightMod.LOGGER.warn("Could not read the contents of {} at {}; counting it as empty",
                        blockEntity.getBlockState().getBlock(), pos, error);
            }
            return 0.0;
        }
    }

    /** Passes the difference between the old and new cargo mass at each position to Sable. */
    private static void applyMassChanges(final ServerSubLevel ship, final ShipCargo cargo, final CargoCount count) {
        final Long2DoubleOpenHashMap newMassByPosition = count.massByPosition();
        final MassTracker shipMass = ship.getSelfMassTracker();
        if (shipMass == null || shipMass.getCenterOfMass() == null) {
            return;
        }
        final ServerLevel level = ship.getLevel();
        final double minChange = CargoWeightConfig.MIN_WEIGHT_CHANGE_KPG.get();

        final LongOpenHashSet positions = new LongOpenHashSet(cargo.addedMassByPosition.keySet());
        positions.addAll(newMassByPosition.keySet());

        // Small changes are judged per container, so a big vault is not off by many small skipped amounts.
        final Long2DoubleOpenHashMap changeByContainer = new Long2DoubleOpenHashMap();
        for (final long position : positions) {
            final long container = count.containerByPosition().getOrDefault(position, position);
            final double change = newMassByPosition.get(position) - cargo.addedMassByPosition.get(position);
            changeByContainer.addTo(container, change);
        }

        boolean massChanged = false;
        for (final long position : positions) {
            final double oldMass = cargo.addedMassByPosition.get(position);
            final double newMass = newMassByPosition.get(position);
            final double difference = newMass - oldMass;
            if (difference == 0.0) {
                continue;
            }
            final long container = count.containerByPosition().getOrDefault(position, position);
            final boolean isSmallChange = Math.abs(changeByContainer.get(container)) < minChange && oldMass != 0.0 && newMass != 0.0;
            if (isSmallChange) {
                continue;
            }
            // Sable deletes a ship whose mass reaches zero. Emptying a container is always allowed, because
            // then only the ship's own blocks are left; any other change must not get there.
            final boolean wouldZeroTheShip = newMass != 0.0 && shipMass.getMass() + difference <= 1.0e-3;
            if (wouldZeroTheShip) {
                continue;
            }

            shipMass.addBlockMass(level, POINT_MASS_SHAPE, BlockPos.of(position), difference, null);
            if (newMass == 0.0) {
                cargo.addedMassByPosition.remove(position);
            } else {
                cargo.addedMassByPosition.put(position, newMass);
            }
            massChanged = true;

            if (CargoWeightConfig.LOG_CHANGES.get()) {
                CargoWeightMod.LOGGER.info("Cargo at {} on {}: {} -> {} kpg", BlockPos.of(position), ship, oldMass, newMass);
            }
        }

        if (massChanged) {
            // Same two calls Sable makes after a block change: merge the new mass, then tell the physics engine.
            ship.updateMergedMassData(1.0f);
            final ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (container != null) {
                container.physicsSystem().getPipeline().onStatsChanged(ship);
            }
        }
    }
}

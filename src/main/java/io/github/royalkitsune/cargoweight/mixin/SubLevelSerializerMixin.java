package io.github.royalkitsune.cargoweight.mixin;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer;
import io.github.royalkitsune.cargoweight.ShipCargoTracker;
import net.minecraft.nbt.CompoundTag;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

/**
 * Sable saves a ship's position around its centre of mass, and on load rebuilds that centre from the blocks
 * only. Saving around the blocks-only centre keeps a loaded ship from shifting on every reload.
 */
@Mixin(value = SubLevelSerializer.class, remap = false)
public abstract class SubLevelSerializerMixin {
    @Unique
    private static final ThreadLocal<ServerSubLevel> cargoweight$shipBeingSaved = new ThreadLocal<>();

    @Inject(method = "serialize", at = @At("HEAD"))
    private static void cargoweight$rememberShip(final ServerSubLevel ship, final List<UUID> dependencies,
                                                 final CallbackInfoReturnable<CompoundTag> callback) {
        cargoweight$shipBeingSaved.set(ship);
    }

    /** The first Vector3dc in serialize() is the centre of mass the saved position is built around. */
    @ModifyVariable(method = "serialize", at = @At("STORE"), ordinal = 0)
    private static Vector3dc cargoweight$saveAroundBlocksOnly(final Vector3dc centerOfMass) {
        final ServerSubLevel ship = cargoweight$shipBeingSaved.get();
        if (ship == null || centerOfMass == null) {
            return centerOfMass;
        }
        return ShipCargoTracker.centerOfMassWithoutCargo(ship, centerOfMass);
    }

    @Inject(method = "serialize", at = @At("RETURN"))
    private static void cargoweight$forgetShip(final ServerSubLevel ship, final List<UUID> dependencies,
                                               final CallbackInfoReturnable<CompoundTag> callback) {
        cargoweight$shipBeingSaved.remove();
    }
}

package io.github.royalkitsune.cargoweight;

import dev.ryanhcode.sable.mixinterface.block_properties.BlockStateExtension;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.IdentityHashMap;
import java.util.Map;

/** Computes how much a container's contents weigh. */
public final class CargoWeights {
    private static final Map<Block, Double> BLOCK_MASS = new IdentityHashMap<>();
    private static boolean sableMassBroken = false;

    private CargoWeights() {}

    public static void clearCache() {
        BLOCK_MASS.clear();
    }

    /** Weight of everything inside the block entity at {@code pos}, read the way an outside block would see it. */
    public static double contentsOf(final ServerLevel level, final BlockPos pos, final BlockEntity be) {
        final BlockState state = be.getBlockState();
        double mass = 0.0;

        if (CargoConfig.COUNT_ITEMS.get()) {
            if (be instanceof final Container container) {
                // Read the block's own slots: avoids double counting double chests (their capability covers both halves).
                for (int i = 0; i < container.getContainerSize(); i++) {
                    mass += itemMass(container.getItem(i));
                }
            } else {
                final IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, state, be, null);
                if (items != null) {
                    for (int i = 0; i < items.getSlots(); i++) {
                        mass += itemMass(items.getStackInSlot(i));
                    }
                }
            }
        }

        if (CargoConfig.COUNT_FLUIDS.get()) {
            final IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, state, be, null);
            if (fluids != null) {
                for (int i = 0; i < fluids.getTanks(); i++) {
                    mass += fluidMass(fluids.getFluidInTank(i));
                }
            }
        }

        return mass;
    }

    public static double itemMass(final ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0;
        }
        final double fullStacks = (double) stack.getCount() / Math.max(1, stack.getMaxStackSize());
        return CargoConfig.MASS_PER_FULL_STACK.get() * itemMultiplier(stack) * fullStacks;
    }

    /** Our item tags win; otherwise a block item weighs what Sable says its block weighs; otherwise 1. */
    public static double itemMultiplier(final ItemStack stack) {
        if (stack.is(CargoTags.ITEM_WEIGHTLESS)) return 0.0;
        if (stack.is(CargoTags.ITEM_SUPER_HEAVY)) return 4.0;
        if (stack.is(CargoTags.ITEM_HEAVY)) return 2.0;
        if (stack.is(CargoTags.ITEM_SUPER_LIGHT)) return 0.25;
        if (stack.is(CargoTags.ITEM_LIGHT)) return 0.5;
        if (stack.getItem() instanceof final BlockItem blockItem) {
            return BLOCK_MASS.computeIfAbsent(blockItem.getBlock(), CargoWeights::sableMass);
        }
        return 1.0;
    }

    public static double fluidMass(final FluidStack stack) {
        if (stack.isEmpty()) {
            return 0.0;
        }
        double multiplier = 1.0;
        if (stack.is(CargoTags.FLUID_WEIGHTLESS)) multiplier = 0.0;
        else if (stack.is(CargoTags.FLUID_HEAVY)) multiplier = 2.0;
        else if (stack.is(CargoTags.FLUID_LIGHT)) multiplier = 0.5;
        return CargoConfig.MASS_PER_BUCKET.get() * multiplier * stack.getAmount() / 1000.0;
    }

    private static double sableMass(final Block block) {
        if (sableMassBroken) {
            return 1.0;
        }
        try {
            final Double mass = ((BlockStateExtension) block.defaultBlockState()).sable$getProperty(PhysicsBlockPropertyTypes.MASS.get());
            return mass == null ? 1.0 : Math.max(0.0, mass);
        } catch (final Throwable t) {
            sableMassBroken = true;
            CargoWeight.LOGGER.warn("Could not read Sable block masses; block items will weigh 1.0. Sable API changed?", t);
            return 1.0;
        }
    }
}

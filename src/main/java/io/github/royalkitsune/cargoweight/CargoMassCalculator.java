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

/** Works out how much items, fluids and whole containers weigh. */
public final class CargoMassCalculator {
    private static final Map<Block, Double> SABLE_BLOCK_MASS_CACHE = new IdentityHashMap<>();
    private static boolean sableBlockMassUnavailable = false;

    private CargoMassCalculator() {}

    public static void clearBlockMassCache() {
        SABLE_BLOCK_MASS_CACHE.clear();
    }

    /** Total weight of everything stored in the block entity. */
    public static double massOfContents(final ServerLevel level, final BlockPos pos, final BlockEntity blockEntity) {
        final BlockState state = blockEntity.getBlockState();
        double totalMass = 0.0;

        if (CargoWeightConfig.COUNT_ITEMS.get()) {
            if (blockEntity instanceof final Container container) {
                // Read the block's own slots. A double chest's item handler covers both halves,
                // so using it would count the same items twice.
                for (int slot = 0; slot < container.getContainerSize(); slot++) {
                    totalMass += massOfItems(container.getItem(slot));
                }
            } else {
                final IItemHandler itemHandler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, state, blockEntity, null);
                if (itemHandler != null) {
                    totalMass += massOfItems(itemHandler);
                }
            }
        }

        if (CargoWeightConfig.COUNT_FLUIDS.get()) {
            final IFluidHandler fluidHandler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, state, blockEntity, null);
            if (fluidHandler != null) {
                totalMass += massOfFluids(fluidHandler);
            }
        }

        return totalMass;
    }

    public static double massOfItems(final IItemHandler itemHandler) {
        double totalMass = 0.0;
        for (int slot = 0; slot < itemHandler.getSlots(); slot++) {
            totalMass += massOfItems(itemHandler.getStackInSlot(slot));
        }
        return totalMass;
    }

    public static double massOfFluids(final IFluidHandler fluidHandler) {
        double totalMass = 0.0;
        for (int tank = 0; tank < fluidHandler.getTanks(); tank++) {
            totalMass += massOfFluid(fluidHandler.getFluidInTank(tank));
        }
        return totalMass;
    }

    public static double massOfItems(final ItemStack stack) {
        if (stack.isEmpty()) {
            return 0.0;
        }
        final double fullStacks = (double) stack.getCount() / Math.max(1, stack.getMaxStackSize());
        return CargoWeightConfig.MASS_PER_FULL_STACK.get() * itemWeightMultiplier(stack) * fullStacks;
    }

    public static double massOfFluid(final FluidStack stack) {
        if (stack.isEmpty()) {
            return 0.0;
        }
        final double buckets = stack.getAmount() / 1000.0;
        return CargoWeightConfig.MASS_PER_BUCKET.get() * fluidWeightMultiplier(stack) * buckets;
    }

    /**
     * Our item tags come first. Without a tag, a block item weighs what Sable says its block weighs
     * (stone 2, storage blocks 4, planks 0.5). Everything else weighs 1.
     */
    public static double itemWeightMultiplier(final ItemStack stack) {
        if (stack.is(CargoTags.WEIGHTLESS_ITEMS)) {
            return 0.0;
        }
        if (stack.is(CargoTags.SUPER_HEAVY_ITEMS)) {
            return 4.0;
        }
        if (stack.is(CargoTags.HEAVY_ITEMS)) {
            return 2.0;
        }
        if (stack.is(CargoTags.SUPER_LIGHT_ITEMS)) {
            return 0.25;
        }
        if (stack.is(CargoTags.LIGHT_ITEMS)) {
            return 0.5;
        }
        if (stack.getItem() instanceof final BlockItem blockItem) {
            return SABLE_BLOCK_MASS_CACHE.computeIfAbsent(blockItem.getBlock(), CargoMassCalculator::readSableBlockMass);
        }
        return 1.0;
    }

    public static double fluidWeightMultiplier(final FluidStack stack) {
        if (stack.is(CargoTags.WEIGHTLESS_FLUIDS)) {
            return 0.0;
        }
        if (stack.is(CargoTags.HEAVY_FLUIDS)) {
            return 2.0;
        }
        if (stack.is(CargoTags.LIGHT_FLUIDS)) {
            return 0.5;
        }
        return 1.0;
    }

    private static double readSableBlockMass(final Block block) {
        if (sableBlockMassUnavailable) {
            return 1.0;
        }
        try {
            final BlockStateExtension sableState = (BlockStateExtension) block.defaultBlockState();
            final Double mass = sableState.sable$getProperty(PhysicsBlockPropertyTypes.MASS.get());
            return mass == null ? 1.0 : Math.max(0.0, mass);
        } catch (final Throwable error) {
            sableBlockMassUnavailable = true;
            CargoWeightMod.LOGGER.warn("Could not read Sable block weights, so block items will weigh 1.0. Has Sable's API changed?", error);
            return 1.0;
        }
    }
}

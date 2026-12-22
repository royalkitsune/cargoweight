package io.github.royalkitsune.cargoweight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Create vaults and fluid tanks are one inventory shared by many blocks, run by one "controller" block.
 * Create is optional, so its interface is looked up by name instead of being imported.
 */
final class CreateMultiblockHelper {
    private static final String MULTIBLOCK_INTERFACE = "com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer";

    private static final @Nullable Class<?> multiblockInterface;
    private static final @Nullable Method getControllerMethod;

    static {
        Class<?> foundInterface = null;
        Method foundMethod = null;
        try {
            foundInterface = Class.forName(MULTIBLOCK_INTERFACE);
            foundMethod = foundInterface.getMethod("getController");
        } catch (final Throwable createNotInstalled) {
            foundInterface = null;
            foundMethod = null;
        }
        multiblockInterface = foundInterface;
        getControllerMethod = foundMethod;
    }

    private CreateMultiblockHelper() {}

    /** @return the controller's position if this block is part of a Create multiblock, otherwise null */
    static @Nullable BlockPos findControllerPos(final BlockEntity blockEntity) {
        if (multiblockInterface == null || getControllerMethod == null || !multiblockInterface.isInstance(blockEntity)) {
            return null;
        }
        try {
            final Object controllerPos = getControllerMethod.invoke(blockEntity);
            if (controllerPos instanceof final BlockPos pos) {
                return pos.immutable();
            }
        } catch (final Throwable ignored) {
            // Fall through and treat the block as its own controller.
        }
        return blockEntity.getBlockPos().immutable();
    }
}

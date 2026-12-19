package io.github.royalkitsune.cargoweight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Create vaults and fluid tanks are one inventory spread over many blocks.
 * Read through reflection so Create is optional.
 */
final class MultiblockCompat {
    private static final @Nullable Class<?> CREATE_MULTIBLOCK;
    private static final @Nullable Method GET_CONTROLLER;

    static {
        Class<?> type = null;
        Method method = null;
        try {
            type = Class.forName("com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer");
            method = type.getMethod("getController");
        } catch (final Throwable ignored) {
            type = null;
            method = null;
        }
        CREATE_MULTIBLOCK = type;
        GET_CONTROLLER = method;
    }

    private MultiblockCompat() {}

    /** @return the controller position if this block entity is part of a multiblock container, else null */
    static @Nullable BlockPos controllerOf(final BlockEntity be) {
        if (CREATE_MULTIBLOCK == null || GET_CONTROLLER == null || !CREATE_MULTIBLOCK.isInstance(be)) {
            return null;
        }
        try {
            final Object controller = GET_CONTROLLER.invoke(be);
            return controller instanceof final BlockPos pos ? pos.immutable() : be.getBlockPos().immutable();
        } catch (final Throwable t) {
            return be.getBlockPos().immutable();
        }
    }
}

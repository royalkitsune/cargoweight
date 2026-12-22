package io.github.royalkitsune.cargoweight;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

/** Tags that pack makers can edit with a datapack or KubeJS. */
public final class CargoTags {
    /** Blocks whose contents never count, such as funnels, depots and hoppers that only pass items through. */
    public static final TagKey<Block> IGNORED_BLOCKS = TagKey.create(Registries.BLOCK, id("ignored"));

    public static final TagKey<Item> WEIGHTLESS_ITEMS = itemTag("weightless");
    public static final TagKey<Item> SUPER_LIGHT_ITEMS = itemTag("super_light");
    public static final TagKey<Item> LIGHT_ITEMS = itemTag("light");
    public static final TagKey<Item> HEAVY_ITEMS = itemTag("heavy");
    public static final TagKey<Item> SUPER_HEAVY_ITEMS = itemTag("super_heavy");

    public static final TagKey<Fluid> WEIGHTLESS_FLUIDS = fluidTag("weightless");
    public static final TagKey<Fluid> LIGHT_FLUIDS = fluidTag("light");
    public static final TagKey<Fluid> HEAVY_FLUIDS = fluidTag("heavy");

    private CargoTags() {}

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoWeightMod.MOD_ID, path);
    }

    private static TagKey<Item> itemTag(final String path) {
        return TagKey.create(Registries.ITEM, id(path));
    }

    private static TagKey<Fluid> fluidTag(final String path) {
        return TagKey.create(Registries.FLUID, id(path));
    }
}

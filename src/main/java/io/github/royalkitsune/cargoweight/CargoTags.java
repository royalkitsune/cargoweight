package io.github.royalkitsune.cargoweight;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

public final class CargoTags {
    public static final TagKey<Block> IGNORED = TagKey.create(Registries.BLOCK, id("ignored"));

    public static final TagKey<Item> ITEM_WEIGHTLESS = item("weightless");
    public static final TagKey<Item> ITEM_SUPER_LIGHT = item("super_light");
    public static final TagKey<Item> ITEM_LIGHT = item("light");
    public static final TagKey<Item> ITEM_HEAVY = item("heavy");
    public static final TagKey<Item> ITEM_SUPER_HEAVY = item("super_heavy");

    public static final TagKey<Fluid> FLUID_WEIGHTLESS = fluid("weightless");
    public static final TagKey<Fluid> FLUID_LIGHT = fluid("light");
    public static final TagKey<Fluid> FLUID_HEAVY = fluid("heavy");

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoWeight.MOD_ID, path);
    }

    private static TagKey<Item> item(final String path) {
        return TagKey.create(Registries.ITEM, id(path));
    }

    private static TagKey<Fluid> fluid(final String path) {
        return TagKey.create(Registries.FLUID, id(path));
    }

    private CargoTags() {}
}

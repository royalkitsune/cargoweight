package io.github.royalkitsune.cargoweight;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CargoConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue COUNT_ITEMS;
    public static final ModConfigSpec.BooleanValue COUNT_FLUIDS;
    public static final ModConfigSpec.DoubleValue MASS_PER_FULL_STACK;
    public static final ModConfigSpec.DoubleValue MASS_PER_BUCKET;
    public static final ModConfigSpec.IntValue UPDATE_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue FULL_RESCAN_SECONDS;
    public static final ModConfigSpec.DoubleValue MIN_CHANGE;
    public static final ModConfigSpec.BooleanValue LOG_CHANGES;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Cargo Weight: stored items and fluids add mass to Sable sub-levels (ships).",
                "For reference, a normal block in Sable weighs 1.0 kpg, stone 2.0, a storage block 4.0.").push("cargo");
        COUNT_ITEMS = b.comment("Count items stored in containers on ships.").define("countItems", true);
        COUNT_FLUIDS = b.comment("Count fluids stored in tanks on ships.",
                "Turn this off if Create: Aeronautics or another mod adds its own tank weight.").define("countFluids", true);
        MASS_PER_FULL_STACK = b.comment("Mass [kpg] of one full stack of a normal item (scaled by count / max stack size and the item weight tags).")
                .defineInRange("massPerFullStack", 1.0, 0.0, 1000.0);
        MASS_PER_BUCKET = b.comment("Mass [kpg] of 1000 mB of a normal fluid (scaled by the fluid weight tags).")
                .defineInRange("massPerBucket", 1.0, 0.0, 1000.0);
        b.pop().push("performance");
        UPDATE_INTERVAL_TICKS = b.comment("Minimum ticks between recounts of one ship after its containers change (20 = 1 second).")
                .defineInRange("updateIntervalTicks", 20, 1, 1200);
        FULL_RESCAN_SECONDS = b.comment("Safety net: recount every loaded ship this often even if nothing reported a change. 0 = off.")
                .defineInRange("fullRescanSeconds", 30, 0, 3600);
        MIN_CHANGE = b.comment("Ignore per-container weight changes smaller than this [kpg] (emptying a container always applies).")
                .defineInRange("minChange", 0.25, 0.0, 100.0);
        LOG_CHANGES = b.comment("Log every applied cargo change (debugging).").define("logChanges", false);
        b.pop();
        SPEC = b.build();
    }

    private CargoConfig() {}
}

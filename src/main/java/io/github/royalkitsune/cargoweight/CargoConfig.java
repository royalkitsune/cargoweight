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
    public static final ModConfigSpec.BooleanValue TRAINS_ENABLED;
    public static final ModConfigSpec.DoubleValue TRAIN_FULL_CARRIAGE_MASS;
    public static final ModConfigSpec.BooleanValue TRAIN_ACCELERATION_EFFECT;
    public static final ModConfigSpec.DoubleValue TRAIN_ACCELERATION_LOSS;
    public static final ModConfigSpec.BooleanValue TRAIN_TOP_SPEED_EFFECT;
    public static final ModConfigSpec.DoubleValue TRAIN_TOP_SPEED_LOSS;
    public static final ModConfigSpec.DoubleValue TRAIN_MIN_TOP_SPEED;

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
        b.pop().push("trains");
        TRAINS_ENABLED = b.comment("Cargo on Create trains slows them down (needs Create). Uses the same item/fluid weights as ships.")
                .define("enabled", true);
        TRAIN_FULL_CARRIAGE_MASS = b.comment("Cargo mass [kpg] per carriage that counts as a 'fully loaded' carriage.",
                        "540 = one 3x3x3 Create vault full of normal items. Loads above this keep slowing the train, up to 3x.")
                .defineInRange("fullCarriageMass", 540.0, 1.0, 100000.0);
        TRAIN_ACCELERATION_EFFECT = b.comment("Loaded trains speed up and brake more slowly.").define("accelerationEffect", true);
        TRAIN_ACCELERATION_LOSS = b.comment("Percent of acceleration/braking lost when every carriage is fully loaded (strength).")
                .defineInRange("accelerationLossPercent", 50.0, 0.0, 90.0);
        TRAIN_TOP_SPEED_EFFECT = b.comment("Loaded trains have a lower top speed (also on curves).").define("topSpeedEffect", true);
        TRAIN_TOP_SPEED_LOSS = b.comment("Percent of top speed lost when every carriage is fully loaded (strength).")
                .defineInRange("topSpeedLossPercent", 25.0, 0.0, 90.0);
        TRAIN_MIN_TOP_SPEED = b.comment("Top speed never drops below this percent, however heavy the train.")
                .defineInRange("minTopSpeedPercent", 40.0, 10.0, 100.0);
        b.pop();
        SPEC = b.build();
    }

    private CargoConfig() {}
}

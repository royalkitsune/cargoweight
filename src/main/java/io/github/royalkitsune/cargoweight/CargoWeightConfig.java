package io.github.royalkitsune.cargoweight;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server config, saved as cargoweight-server.toml. */
public final class CargoWeightConfig {
    public static final ModConfigSpec SPEC;

    // [cargo]
    public static final ModConfigSpec.BooleanValue COUNT_ITEMS;
    public static final ModConfigSpec.BooleanValue COUNT_FLUIDS;
    public static final ModConfigSpec.DoubleValue MASS_PER_FULL_STACK;
    public static final ModConfigSpec.DoubleValue MASS_PER_BUCKET;

    // [performance]
    public static final ModConfigSpec.IntValue UPDATE_INTERVAL_TICKS;
    public static final ModConfigSpec.IntValue FULL_RECOUNT_SECONDS;
    public static final ModConfigSpec.DoubleValue MIN_WEIGHT_CHANGE_KPG;
    public static final ModConfigSpec.BooleanValue LOG_CHANGES;

    // [trains]
    public static final ModConfigSpec.BooleanValue TRAINS_ENABLED;
    public static final ModConfigSpec.DoubleValue TRAIN_FULL_CARRIAGE_MASS;
    public static final ModConfigSpec.BooleanValue TRAIN_ACCELERATION_EFFECT_ENABLED;
    public static final ModConfigSpec.DoubleValue TRAIN_ACCELERATION_LOSS_PERCENT;
    public static final ModConfigSpec.BooleanValue TRAIN_TOP_SPEED_EFFECT_ENABLED;
    public static final ModConfigSpec.DoubleValue TRAIN_TOP_SPEED_LOSS_PERCENT;
    public static final ModConfigSpec.DoubleValue TRAIN_MIN_TOP_SPEED_PERCENT;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Stored items and fluids add weight to Sable ships (Create: Aeronautics).",
                "For scale: in Sable a normal block weighs 1.0 kpg, stone 2.0 and a storage block 4.0.").push("cargo");
        COUNT_ITEMS = builder.comment("Count items stored in containers.")
                .define("countItems", true);
        COUNT_FLUIDS = builder.comment("Count fluids stored in tanks.",
                        "Turn this off if Create: Aeronautics or another mod adds its own tank weight.")
                .define("countFluids", true);
        MASS_PER_FULL_STACK = builder.comment("Weight [kpg] of one full stack of a normal item.",
                        "Partial stacks count partly, and the item weight tags scale it.")
                .defineInRange("massPerFullStack", 1.0, 0.0, 1000.0);
        MASS_PER_BUCKET = builder.comment("Weight [kpg] of 1000 mB of a normal fluid. The fluid weight tags scale it.")
                .defineInRange("massPerBucket", 1.0, 0.0, 1000.0);
        builder.pop();

        builder.push("performance");
        UPDATE_INTERVAL_TICKS = builder.comment("Shortest time between two recounts of the same ship, in ticks (20 = 1 second).")
                .defineInRange("updateIntervalTicks", 20, 1, 1200);
        FULL_RECOUNT_SECONDS = builder.comment("Recount every loaded ship this often, even if no container reported a change. 0 = never.")
                .defineInRange("fullRecountSeconds", 30, 0, 3600);
        MIN_WEIGHT_CHANGE_KPG = builder.comment("Skip weight changes smaller than this [kpg] for a single container (a whole vault or tank counts as one). Emptying a container always counts.")
                .defineInRange("minWeightChangeKpg", 0.25, 0.0, 100.0);
        LOG_CHANGES = builder.comment("Write every weight change to the log (for debugging).")
                .define("logChanges", false);
        builder.pop();

        builder.comment("Cargo on Create trains slows them down. Needs Create. Uses the same item and fluid weights as ships.").push("trains");
        TRAINS_ENABLED = builder.comment("Turn the train effects on or off.")
                .define("enabled", true);
        TRAIN_FULL_CARRIAGE_MASS = builder.comment("Cargo weight [kpg] per carriage that counts as a fully loaded carriage.",
                        "540 = one 3x3x3 Create vault full of normal items. Heavier loads slow the train more, up to 3x.")
                .defineInRange("fullCarriageMass", 540.0, 1.0, 100000.0);
        TRAIN_ACCELERATION_EFFECT_ENABLED = builder.comment("Loaded trains speed up and brake more slowly.")
                .define("accelerationEffect", true);
        TRAIN_ACCELERATION_LOSS_PERCENT = builder.comment("How much acceleration and braking a fully loaded train loses, in percent.")
                .defineInRange("accelerationLossPercent", 50.0, 0.0, 90.0);
        TRAIN_TOP_SPEED_EFFECT_ENABLED = builder.comment("Loaded trains have a lower top speed, also on curves.")
                .define("topSpeedEffect", true);
        TRAIN_TOP_SPEED_LOSS_PERCENT = builder.comment("How much top speed a fully loaded train loses, in percent.")
                .defineInRange("topSpeedLossPercent", 25.0, 0.0, 90.0);
        TRAIN_MIN_TOP_SPEED_PERCENT = builder.comment("Top speed never drops below this percent, however heavy the train is.")
                .defineInRange("minTopSpeedPercent", 40.0, 10.0, 100.0);
        builder.pop();

        SPEC = builder.build();
    }

    private CargoWeightConfig() {}
}

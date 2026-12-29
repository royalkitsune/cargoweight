# Create: Cargo Weight

A small NeoForge 1.21.1 add-on that gives cargo weight.

- **Ships** (Create: Aeronautics / Sable): items and fluids stored on a ship add to its mass, right where they sit. A loaded ship needs more lift, and a ship loaded on one side leans.
- **Trains** (Create): a loaded train speeds up and brakes more slowly, and has a lower top speed.

Without this mod, Sable gives every block a fixed weight, so a full vault weighs the same as an empty one, and Create trains run the same loaded or empty.

## How weight is worked out

**Items.** One full stack weighs 1 kpg by default (a normal Sable block also weighs 1). Partial stacks count partly, so 16 ender pearls weigh the same as 64 dirt.

Some items are heavier or lighter. The first rule that fits wins:

1. Our item tags: `cargoweight:weightless` (×0), `super_light` (×0.25), `light` (×0.5), `heavy` (×2), `super_heavy` (×4). Ingots, gems, raw materials, ores, dusts, stone, cobblestone, and obsidian are heavy. Storage blocks and anvils are super heavy. Feathers, paper, wool, leaves, and saplings are super light. Nuggets, crops, food, logs, planks, and sticks are light.
2. A block item with none of these tags weighs what Sable says its block weighs.
3. Everything else is ×1.

**Packed items.** Items inside shulker boxes, bundles and Create packages count too, so a box full of iron weighs as much as the iron. Backpacks that keep their contents somewhere else (not on the item) are weighed as the backpack alone.

**Fluids.** 1,000 mB weighs 1 kpg by default, scaled by the fluid tags `cargoweight:weightless`, `light` and `heavy` (lava is heavy).

**Which blocks count.** Any block that stores items or fluids counts, from any mod. Unopened loot chests weigh nothing until a player opens them. A Create vault or tank is counted once, and its weight is spread over all of its blocks. Blocks that only pass items through (funnels, belts, depots, chutes, frogports, packagers, hoppers, furnaces and similar) are in the block tag `cargoweight:ignored` and never count. The tag also holds droppers, dispensers and postboxes, which store items.

All tags can be changed with a datapack or KubeJS.

## Trains

The effect grows with how loaded the train is. A carriage is "fully loaded" at 540 kpg, which is one full 3×3×3 Create vault of normal items.

| Setting | Default | Meaning |
|---|---|---|
| `enabled` | on | Turns the train effects on or off |
| `accelerationEffect` | on | Loaded trains speed up and brake more slowly |
| `accelerationLossPercent` | 50 | Acceleration lost by a fully loaded train |
| `topSpeedEffect` | on | Loaded trains have a lower top speed, also on curves |
| `topSpeedLossPercent` | 25 | Top speed lost by a fully loaded train |
| `minTopSpeedPercent` | 40 | Top speed never drops below this |
| `fullCarriageMass` | 540 | Cargo per carriage that counts as a full load |

Half a load gives half the effect. Overloaded trains keep slowing, up to three times the full-load effect. Acceleration never drops below 10%, and top speed never drops below `minTopSpeedPercent`.

## Commands

| Command | What it shows |
|---|---|
| `/cargoweight info` | Mass of the ship you stand on or look at, split into blocks and cargo |
| `/cargoweight train` | Cargo, load and speed multipliers of the train you ride or the nearest one |
| `/cargoweight recount` | Recounts the ship right away (operators only) |

## Config

`cargoweight-server.toml`, sections `[cargo]`, `[performance]` and `[trains]`. Every option has a comment in the file.

If Create: Aeronautics ever adds its own tank weight, set `countFluids = false`.

Main options: `countItems`, `countFluids`, `massPerFullStack`, `massPerBucket`, `updateIntervalTicks`, `fullRecountSeconds`, `minWeightChangeKpg`, `logChanges`, and the train options above.

## Performance

A container change only marks its ship for a recount. Each ship is recounted at most once a second, with a safety recount every 30 seconds. Containers on the ground are never counted. Trains are recounted once a second while their carriages are loaded. Each carriage remembers its last known cargo, so carriages in unloaded chunks keep their weight, and train cargo is saved with the world.

The mod only has to be on the server. Players don't need it, but it's fine to include it in a modpack.

## Compatibility

- Needs Sable 2.x. Train support needs Create 6.0.10 or a later 6.x.
- The Contraption Diagram and the Aeronautics Preflight Checklist show the new mass automatically.
- Cargo on moving parts of a ship (a vault on a piston, bearing or gantry) does not count while that part is assembled. This may come in a later version.
- The mod hooks into Sable methods marked internal (such as `ServerSubLevel#buildMassTracker` and how ships are saved), so a large Sable update may need a new release.

## How it works (for developers)

- `ShipCargoTracker` remembers how much cargo mass it has added at each container on each ship. When containers change, it recounts the ship and passes only the difference to Sable's mass tracker.
- `CargoMassCalculator` works out the weight of items, fluids and containers.
- `TrainCargoEffects` counts a train's cargo and works out the speed multipliers. `TrainMixin` applies them to Create's `Train#acceleration`, `maxSpeed` and `maxTurnSpeed`.
- The mixins in `mixin/` tell the tracker when containers change, when Sable rebuilds a ship's mass, and when a block on a ship is replaced. `SubLevelSerializerMixin` saves a ship's position around its centre of mass without cargo, because Sable rebuilds that centre from blocks only when it loads the ship.

## Building

Run `./gradlew build` with Java 21. The jar ends up in `build/libs/`.

## License

MIT. Sable, Create and Create: Aeronautics are separate mods with their own licenses and are not included.

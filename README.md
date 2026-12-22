# Create: Cargo Weight

A small NeoForge 1.21.1 add-on for **Sable** / **Create: Aeronautics**: items and fluids stored on a ship add weight.

In Sable every block has a fixed mass, so a full vault weighs the same as an empty one. This mod adds the contents' weight at the container's position, so a loaded ship is heavier and a one-sided load tips it.

## How weight is counted
- Items: `massPerFullStack` x (count / max stack size) x item multiplier. Default 1 kpg per full stack (a normal Sable block weighs 1).
- Item multiplier: our item tags win (`cargoweight:weightless` 0, `super_light` 0.25, `light` 0.5, `heavy` 2, `super_heavy` 4). Otherwise a block item weighs what Sable says its block weighs (stone 2, storage blocks 4, planks 0.5). Otherwise 1.
- Fluids: `massPerBucket` per 1000 mB x fluid multiplier (`cargoweight:weightless` / `light` / `heavy` fluid tags).
- Create vaults and fluid tanks are counted once and the weight is spread over all their blocks.
- Pass-through blocks (funnels, depots, frogports, hoppers, furnaces...) are in the block tag `cargoweight:ignored`.

All tags can be changed with a datapack or KubeJS.

## Performance
A container change only marks its ship dirty. Ships are recounted at most once per `updateIntervalTicks` (default 1 s), with a safety recount every `fullRescanSeconds` (default 30). Only containers on ships are counted. Server-side only.

## Commands
- `/cargoweight info` - mass of the ship you stand on or look at, split into blocks and cargo.
- `/cargoweight train` - cargo and speed effect of the train you ride or the nearest one.
- `/cargoweight rescan` (op) - recount now.

## Config
`serverconfig/cargoweight-server.toml`: `countItems`, `countFluids`, `massPerFullStack`, `massPerBucket`, `updateIntervalTicks`, `fullRescanSeconds`, `minChange`, `logChanges`.

## Compatibility
- Aeronautics Preflight Checklist: shows cargo weight automatically (it reads the server mass).
- Sable 2.x. Uses one Sable method marked internal (`ServerSubLevel#buildMassTracker`), so big Sable updates may need a fix.

## Building
`./gradlew build` (Java 21). Output: `build/libs/`.

## License
MIT. Sable is a separate mod under its own license and is not bundled.

## Create trains (0.2.0+, needs Create)
Cargo in train carriages (vaults, chests, tanks) slows the train. Two separate effects, each with its own on/off switch and strength:
- `accelerationEffect` / `accelerationLossPercent` (default 50): slower to speed up and brake.
- `topSpeedEffect` / `topSpeedLossPercent` (default 25), floor `minTopSpeedPercent` (default 40): lower top speed, also on curves.
The loss is reached when every carriage carries `fullCarriageMass` (default 540 kpg = one full 3x3x3 vault of normal items); lighter loads lose proportionally less, heavier loads up to 3x more (within the floors).

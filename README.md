# Just Powers

Just Powers is a Forge 47.4.16 mod for Minecraft Java 1.20.1. Install [GeckoLib 4.8.2 for Forge 1.20.1](https://modrinth.com/mod/geckolib) and the Just Powers JAR in the mods folder on each client and server. Use matching builds. The mod ID is `justpowers`.

## Playing

**Use a disposable world for the first test.** Dismantle and Malevolent Shrine permanently destroy blocks by default. To disable block damage for both skills, set `terrainDamage = false` separately under `[arc]` and `[domain]` in `<world>/serverconfig/justpowers-server.toml` while the world is closed. Entity damage still applies.

Press **M**, select Shrine and choose **Equip power**. Hover over a skill to see its description, cost and cooldown. Use the wheel to scroll long lists, arrow keys to change the power and Enter to equip it. Escape closes the screen. The picker reads the registry every time it opens.

| Default | Ability | Energy | Cooldown | Effect before mitigation |
| --- | --- | ---: | ---: | --- |
| M | Select power | | | Browse powers and equip one |
| Z | Dismantle | 50 | 2 s | Instantly hits each enemy along a 25-block line for 8 damage. Carves the first solid surface. |
| X | Execution Edge | 100 | 5 s | Aim at an enemy within 5 blocks. Deals 14 plus 0.35 per armor point, up to 6 extra, with knockback. |
| C | Crimson Barrage | 175 | 10 s | Eight hits of 3 in a 15-block cone, three ticks apart. |
| V | Infernal Lance | 250 | 15 s | Aim during the 1.5-second charge. The bolt flies up to 64 blocks and deals 30 on contact. Other targets within 5 blocks take distance-based damage. Burns for 4 seconds. |
| B | Fracture Field | 300 | 25 s | A stationary 10-block field strikes for 4 each second for 5 seconds. |
| R | Malevolent Shrine | 800 | 120 s | Select a radius of 1–150 blocks. After 10 seconds of buildup the domain strikes for 6 each second for 50 seconds. |
| Passive | Blood Resonance | | | Hostile kills restore 25 energy. Skill damage increases 10% below 30% health. |

Two damage equals one heart before mitigation. All six manual skills use press events. Rebind them under **Options → Controls → Key Binds → Just Powers**. The HUD displays your bindings, cooldowns and energy. F1 hides it. A dark icon indicates insufficient energy. A flash and chime signal cooldown completion.

Shrine starts at 1000 Cursed Energy and regenerates 15 per second after a 3-second delay. Skill costs and cooldowns apply on successful activation, including the start of a channel. An invalid Execution Edge target costs nothing. The server saves each player's power pools and cooldown deadlines in Forge's persisted player NBT. Switching or removing a power retains its pool. Cooldowns use world game time. Regeneration runs only while equipped and alive. Death, logout, switching powers or dimensions cancels ongoing casts.

## Dismantle

Aim at a wall, floor or ceiling and press **Z**. The server picks a horizontal, vertical or diagonal stroke relative to the struck face. A four-frame red and black slash follows the same direction as the cut. Enemies behind the original surface stay shielded for that cast. The cast sound uses the Players volume. The crumble sound uses the Blocks volume and plays once if the cut actually removes blocks.

The first skill keeps the saved ID `justpowers:shrine/arc`. Under `[arc]`, `halfWidth = 3` gives seven positions across the surface and `depth = 5` cuts five blocks inward at the center. The groove tapers to two blocks deep at each end. Each lane stops at air or a protected block. The default `maxHardness` is 5. Aiming down can cut through the floor, including while your domain is active.

## Malevolent Shrine

Press **R**, set the radius and choose **Expand domain**. The slider starts at 30 blocks or the server limit if lower. At 150 blocks, the domain spans 300 blocks across. Cancel to leave without spending energy. Once the server accepts the cast, the soundtrack starts from its introduction. The shrine rises behind the caster at 5 seconds. Its position and direction stay fixed. At 8 seconds the title appears. At 9.5 seconds the camera starts to return. Other players keep their own viewpoint.

The first barrage targets **00:10.000**. The server permits damage and block cuts only from that point until the end of the cast. You can move and use other skills during this window. The final surge starts at 00:55, followed by a shockwave, dissolution and music fade at 00:58. Level 1 ends at **01:00.000**. The sky, fog and tint are client effects. Broken blocks remain gone.

Thin black and red strokes vary from short jabs to long sweeping cuts. Each lasts three or four rendered frames, with frames skipped during slowdowns. Block cuts sweep outward through loaded columns, scattering fragments, red dust and ash. The caster's original foot height sets the lower limit. For example, at Y=64, the domain can cut blocks at Y=64 and higher. The floor at Y=63 and everything below it are protected from direct cuts. On a half slab at Y=64.5, cuts start at Y=65. Moving or jumping afterward leaves this boundary fixed. The floor rule applies only to block cuts.

| Level | Total time | Active time | Availability |
| --- | ---: | ---: | --- |
| 1 | 60 s | 50 s | Only playable level |
| 2 | Unset | Unset | Reserved. A zero `levelTwoDurationMs` leaves it unconfigured. |
| 3 | 137.691429 s | 127.691429 s | Reserved. The ending uses the full track without the Level 1 fade. |

The supplied `1224.MP3` and the packaged Vorbis track each decode to 6,072,192 stereo frames at 44,100 Hz. Level 3 uses that frame count. Its final five seconds start at 02:12.691429. There is no progression or unlock system.

The server uses a monotonic clock and a bounded playback acknowledgement. Clients preload the track and follow the server timeline using the OpenAL playback position. A player arriving mid-cast receives the current position and stage. Only one domain soundtrack plays per client. Network delay, audio output latency, frame times and server tick times can all affect the observed offset. The first eligible server tick applies the attack and a stalled server skips missed damage pulses. See the [14-point playtest](tests/MALEVOLENT_SHRINE.md) to measure the 50 ms target.

## Commands

| Command | Permission | Result |
| --- | --- | --- |
| `/justpowers list` | Everyone | List registered IDs |
| `/justpowers give <player> justpowers:shrine` | Operator level 2 | Equip a registered power by ID |
| `/justpowers remove <player>` | Operator level 2 | Unequip the current power |
| `/justpowers energy <player> <amount>` | Operator level 2 | Set current energy to a nonnegative integer, capped at maximum |
| `/justpowers resetcooldowns <player>` | Operator level 2 | Clear cooldowns for the equipped power |
| `/justpowers info <player>` | Operator level 2 | Report power, energy and number of skills cooling down |

## Configuration

Forge generates `<world>/serverconfig/justpowers-server.toml` and synchronizes it to clients. Edit while the world is closed. The energy section controls the maximum, starting amount, regeneration per second and delay in ticks. Each move has energy, cooldown ticks, damage and range settings. Additional values control Edge's armor bonus cap, Lance's blast radius, the passive reward and low-health multiplier. At normal speed there are 20 ticks per second.

The ultimate keeps the saved skill ID `justpowers:shrine/cathedral` and the `[cathedral]` balance section. Its `range` limits the radius slider to at most 150. On first load the server upgrades the previous defaults of 30 blocks, 36 blocks per burst and 100 ms between bursts. Values that differ from those defaults and the terrain damage toggle are preserved. To keep a previous default, set that value again after the first load. Update the server and clients together for network protocol 2.

| Server setting under `[domain]` | Default | Effect |
| --- | ---: | --- |
| `width`, `height`, `depth` | 40, 30, 24 | Nominal model dimensions in blocks, independent of combat radius |
| `terrainDamage` | true | Allow permanent cuts inside the selected radius |
| `maxHardness` | 5 | Upper bound for eligible blocks. Softer blocks break more easily. |
| `blocksPerBurst` | 160 | Maximum blocks per heavy burst. Lighter bursts use half the budget. Hardness of 3 or more costs two units per block. |
| `destructionIntervalMs` | 50 | Target interval. The server runs at most one burst per tick per domain and stops scanning after about 4 ms of work. |
| `visualIntensity` | 1 | Domain effects strength from 0 to 1 |
| `levelTwoDurationMs` | 0 | Future duration field. Changing it does not unlock the level. |

Direct cuts check build permissions, world borders and Forge block break events. They skip unloaded chunks, block entities, fluids and immune blocks. Dense builds may take multiple passes. Normal consequences such as flowing liquids and falling blocks can still affect nearby structures.

In `config/justpowers-client.toml`, use `reducedEffects` to lower rendering cost. Set `cinematicCamera = false` to skip camera control while retaining the ten-second buildup. Adjust `effectIntensity`, `cameraShake` and `flashIntensity` between 0 and 1.

The Shrine soundtrack has its own `domainMusicVolume` setting, from 0 (muted) to 1 (full volume), with a default of 0.8. Minecraft's Master Volume applies. You can leave vanilla Music muted. The stereo slash recording begins at the ten-second mark with 20% of the soundtrack's gain. Both layers follow the same playback clock and stop together. The domain groups block destruction sounds to at most one per 4.55 seconds per cast. Set `domainTimingDebug = true` to show timing measurements. The default `audioOffsetMillis` is 0. Positive values advance playback and negative values delay it, up to 500 ms either way. These settings do not change server hit detection.

## Development

Use Java 17, the Gradle 8.8 wrapper and official mappings. On Windows, `Setup.cmd` requests Blockbench via WinGet, builds and generates VS Code launch profiles. If the cached Temurin JDK is unavailable, point JAVA_HOME and the VS Code Gradle JVM to JDK 17. Let the Gradle import finish before launching.

- `.\dev.cmd build` produces the reobfuscated JAR under `build/libs/`.
- `.\dev.cmd -I tests/check.gradle powerChecks` runs the opt-in gameplay and resource checks without changing the normal build.
- `.\dev.cmd runClient` starts the isolated playtest client. See the [manual checklist](tests/MANUAL.md).
- `.\dev.cmd runServer` starts the development server. The server owner must review Minecraft's EULA before use.

Keep `run/` and `build/` untracked. Preserve the GeckoLib development refmap properties and the `createSrgToMcp` dependency in Gradle. See [artwork](artwork/README.md) for the editable shrine and texture. Forge arm poses and hand transforms animate ordinary player skins. The renderer animates the baked GeckoLib bones. The bell is original generated audio. The client reads the full soundtrack directly from `sounds/malevolent_shrine.ogg`.

### Where the domain runs

- `skill/LevelProfile` holds a single level's balance. `power/shrine/DomainSkill` resolves it and validates the choice of level server-side. `DomainTime` defines the stage boundaries and audio duration.
- `power/shrine/DomainManager` owns server sessions, cancellation, the first strike and periodic snapshots. `DomainTerrain` performs bounded cuts. `network/DomainSync` carries each session's origin, orientation, radius, elapsed time and first attack time.
- `client/gui/RadiusScreen` confirms the radius. `client/shrine/DomainClient` selects a scene and manages its lifetime. `DomainCamera`, `DomainAtmosphere` and `ShrineRenderer` handle camera movement, sky, fog, titles, countdown and cutting effects. `client/model/MalevolentShrine` draws the structure. `client/sound/DomainMusic` owns playback, synchronization and background volume reduction.

## Adding a power

1. Create a package under `net.aaron.justpowers.power` and extend [Power](src/main/java/net/aaron/justpowers/power/Power.java). Give it a stable ID such as `justpowers:storm`, a texture location, an RGB accent color and a [SkillSet](src/main/java/net/aaron/justpowers/skill/SkillSet.java). Override the four energy methods for its balance.
2. Provide five active skills in slot order, one ultimate and a list of passives. Extend `Skill` with unique IDs such as `justpowers:storm/gust` and pass fixed values or deferred config suppliers for costs and cooldowns. Return true from `activate(ServerPlayer)` only when the action starts. The server handles expenditure and cooldowns. Hook passives to the relevant server events and verify the equipped power.
3. Use `Targets` to check allies, PvP, line of sight and attack geometry. Use `CastTimeline.start` for timed actions. Send visual cues with `Effect.emit` and install the corresponding physical-client handler alongside the existing effect dispatch in client setup. Keep render, input and audio presentation code in the client package.
4. Add text to [en_us.json](src/main/resources/assets/justpowers/lang/en_us.json). Example keys are `power.justpowers.storm`, `power.justpowers.storm.description`, `power.justpowers.storm.energy`, `skill.justpowers.storm.gust` and `skill.justpowers.storm.gust.description`. An icon at `assets/justpowers/textures/gui/gust.png` uses `justpowers:textures/gui/gust.png`.
5. Add the new instance beside `new ShrinePower()` in [JustPowers.POWERS](src/main/java/net/aaron/justpowers/JustPowers.java) and register any additional config specs at startup. The picker and skill HUD discover the new definition automatically. Never store mutable player state on a shared definition. Test cost, cooldown and damage changes on both sides.

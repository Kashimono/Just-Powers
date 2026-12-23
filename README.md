# Just Powers

Just Powers is a Forge 47.4.16 mod for Minecraft Java 1.20.1. Install [GeckoLib 4.8.2 for Forge 1.20.1](https://modrinth.com/mod/geckolib) and the Just Powers JAR in the mods folder on each client and server. Use matching builds. The mod ID is `justpowers`.

## Playing

Press **M**, select Shrine and choose **Equip power**. Hover over a skill to see its description, cost and cooldown. Use the wheel to scroll long lists, arrow keys to change the power and Enter to equip it. Escape closes the screen. The picker reads the registry every time it opens.

| Default | Ability | Energy | Cooldown | Effect before mitigation |
| --- | --- | ---: | ---: | --- |
| M | Select power | | | Browse powers and equip one |
| Z | Rending Arc | 50 | 2 s | A wave deals 8 damage once per enemy along a 25-block path. Solid blocks stop it. |
| X | Execution Edge | 100 | 5 s | Aim at an enemy within 5 blocks. Deals 14 plus 0.35 per armor point, up to 6 extra, with knockback. |
| C | Crimson Barrage | 175 | 10 s | Eight hits of 3 in a 15-block cone, three ticks apart. |
| V | Infernal Lance | 250 | 15 s | Aim during the 1.5-second charge. The bolt flies up to 64 blocks and deals 30 on contact. Other targets within 5 blocks take distance-based damage. Burns for 4 seconds. |
| B | Fracture Field | 300 | 25 s | A stationary 10-block field strikes for 4 each second for 5 seconds. |
| R | Cathedral of Ruin | 800 | 120 s | After a 2-second windup, a 30-block arena strikes for 6 each second for 15 seconds. |
| Passive | Blood Resonance | | | Hostile kills restore 25 energy. Skill damage increases 10% below 30% health. |

Two damage equals one heart before mitigation. All six manual skills use press events. Rebind them under **Options → Controls → Key Binds → Just Powers**. The HUD displays your bindings, cooldowns and energy. F1 hides it. A dark icon indicates insufficient energy. A flash and chime signal cooldown completion.

Shrine starts at 1000 Cursed Energy and regenerates 15 per second after a 3-second delay. Skill costs and cooldowns apply on successful activation, including the start of a channel. An invalid Execution Edge target costs nothing. The server saves each player's power pools and cooldown deadlines in Forge's persisted player NBT. Switching or removing a power retains its pool. Cooldowns use world game time. Regeneration runs only while equipped and alive. Death, logout, switching powers or dimensions cancels ongoing casts.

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

Forge generates `<world>/serverconfig/justpowers-server.toml` for balance and synchronizes it to clients. The energy section controls maximum, starting amount, regeneration per second and delay in ticks. Each move has energy, cooldown ticks, damage and range settings. Range is the radius for Field and Cathedral. Additional values control Edge's armor bonus cap, Lance's blast radius, the passive reward and low-health multiplier. One second is 20 game ticks. Edit while the world is closed.

In `config/justpowers-client.toml`, set `reducedEffects` to limit particle counts, mesh detail and draw distance. Adjust `effectIntensity` and `cameraShake` from 0 to 1. Zero shake disables camera movement and arena lens distortion. Local visual settings never change hit detection.

## Development

Use Java 17, the Gradle 8.8 wrapper and official mappings. On Windows, `Setup.cmd` requests Blockbench via WinGet, builds and generates VS Code launch profiles. If the cached Temurin JDK is unavailable, point JAVA_HOME and the VS Code Gradle JVM to JDK 17. Let the Gradle import finish before launching.

- `.\dev.cmd build` produces the reobfuscated JAR under `build/libs/`.
- `.\dev.cmd -I tests/check.gradle powerChecks` runs the opt-in gameplay and resource checks without changing the normal build.
- `.\dev.cmd runClient` starts the isolated playtest client. See the [manual checklist](tests/MANUAL.md).
- `.\dev.cmd runServer` starts the development server. The server owner must review Minecraft's EULA before use.

Keep `run/` and `build/` untracked. Preserve the GeckoLib development refmap properties and the `createSrgToMcp` dependency in Gradle. See [artwork](artwork/README.md) for editable assets. The cathedral uses a GeckoLib baked model. Forge arm poses and hand transforms animate normal player skins. The bell is original generated audio. Other cues use Minecraft sound events.

## Adding a power

1. Create a package under `net.aaron.justpowers.power` and extend [Power](src/main/java/net/aaron/justpowers/power/Power.java). Give it a stable ID such as `justpowers:storm`, a texture location, an RGB accent color and a [SkillSet](src/main/java/net/aaron/justpowers/skill/SkillSet.java). Override the four energy methods for its balance.
2. Provide five active skills in slot order, one ultimate and a list of passives. Extend `Skill` with unique IDs such as `justpowers:storm/gust` and pass fixed values or deferred config suppliers for costs and cooldowns. Return true from `activate(ServerPlayer)` only when the action starts. The server handles expenditure and cooldowns. Hook passives to the relevant server events and verify the equipped power.
3. Use `Targets` to check allies, PvP, line of sight and attack geometry. Use `CastTimeline.start` for timed actions. Send visual cues with `Effect.emit` and install the corresponding physical-client handler alongside the existing effect dispatch in client setup. Keep render, input and audio presentation code in the client package.
4. Add text to [en_us.json](src/main/resources/assets/justpowers/lang/en_us.json). Example keys are `power.justpowers.storm`, `power.justpowers.storm.description`, `power.justpowers.storm.energy`, `skill.justpowers.storm.gust` and `skill.justpowers.storm.gust.description`. An icon at `assets/justpowers/textures/gui/gust.png` uses `justpowers:textures/gui/gust.png`.
5. Add the new instance beside `new ShrinePower()` in [JustPowers.POWERS](src/main/java/net/aaron/justpowers/JustPowers.java) and register any additional config specs at startup. The picker and skill HUD discover the new definition automatically. Never store mutable player state on a shared definition. Test cost, cooldown and damage changes on both sides.

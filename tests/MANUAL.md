# Just Powers playtest

Use a fresh test world with commands enabled and default balance settings. Rebuild and run the Java checks first. For repeatable damage measurements, use a flat area, face horizontally and summon an unarmored husk in the shade or a husk in daylight.

```mcfunction
/summon minecraft:husk ^ ^ ^3 {Tags:["jp_target"],NoAI:1b,PersistenceRequired:1b,Health:120f,Attributes:[{Name:"minecraft:generic.max_health",Base:120.0d},{Name:"minecraft:generic.armor",Base:0.0d},{Name:"minecraft:generic.knockback_resistance",Base:1.0d}]}
/data get entity @e[tag=jp_target,limit=1,sort=nearest] Health
```

Use one target at a time. Wait out invulnerability between attacks. Reset between trials with `/justpowers energy @s 1000` and `/justpowers resetcooldowns @s`. Resetting cooldowns does not end an active cast.

## Client and save data

- [ ] Run `.\dev.cmd runClient`. Confirm Forge 47.4.16, GeckoLib 4.8.2 and Just Powers in Mods. Look for missing textures, sound or model errors in `run/logs/latest.log`.
- [ ] Join a world with no equipped power. M opens the picker. Inspect all seven tooltips, switch GUI scale, scroll and confirm Shrine. Reopen the picker to check the equipped indicator.
- [ ] Confirm 1000/1000 and six icons. Check F1, inventory, chat, armor, extra hearts, riding, swimming, hunger, air and experience. Check chat messages and action bar feedback.
- [ ] Rebind every action, including one to a mouse button. Type Z, X, C, V, B, R and M in chat and other text fields. Holding a key through its cooldown should cast only once.
- [ ] Activate a skill. Check that recovery waits 60 ticks and then adds 15 energy per second. Check separate timer overlays, the ready flash and chime, insufficient energy feedback, and failed casts with no cost.
- [ ] Die, respawn, change dimensions, disconnect and restart with a cooldown running. Check power, energy and deadlines. Remove and re-equip to check that it cannot refill energy or clear a cooldown.
- [ ] Run all commands in the README. Test unknown IDs, energy above maximum, and negative input. A non-operator can list powers and cannot administer another player.

## Combat and presentation

- [ ] In a disposable world, press Z in Survival and Creative. Dismantle should play at the caster and hit each enemy once for 8 up to 25 blocks. Check an enemy behind a thin wall before and after cutting it.
- [ ] Aim Z at the middle of a solid wall at least 9 blocks wide, 9 high and 6 deep. Inspect the fast thin slash, impact particles and brief shake. Check one crumble sound per successful cut. Repeat on fresh surfaces until you see horizontal, vertical and both diagonal orientations. Measure seven surface positions with a five-block-deep center and two-block-deep tips.
- [ ] Aim at floors and ceilings. Try a gap before a second wall, a protected target, a container and bedrock. Check that a denied center prevents the entire cut. Set `[arc]` → `terrainDamage = false` and verify that Z still damages enemies and plays the swipe without block removal or crumble audio.
- [ ] X misses an empty crosshair for free. On an unarmored target, check 14 damage. Test knockback on an ordinary mob. Test the armor bonus and cap separately from normal armor mitigation.
- [ ] C deals eight hits of 3 over 22 ticks. Check a mob behind the caster and one behind a wall. Check ordinary damage immunity afterward.
- [ ] Turn during V's charge. Check the aim at release, 30 direct damage, burning, falloff, no second full hit and no terrain damage.
- [ ] B strikes for 4 five times within 10 blocks. Walk out and verify its center stays fixed. Check that the ring, fragments and slashes end.
- [ ] Test R using the [Malevolent Shrine checklist](MALEVOLENT_SHRINE.md). Use a disposable world because block destruction is permanent by default.
- [ ] Kill a hostile mob below maximum energy and check a single 25-point reward. Repeat with a passive and allied mob for no reward. At less than 30% health, Z should deal 8.8 instead of 8.
- [ ] Check camera feedback, poses, charge audio, impacts, the bell and ambient sound in first and third person. Try both player arm widths. Toggle reduced effects and set intensity and shake to zero. Verify no change to gameplay.

## Dedicated multiplayer

- [ ] After the server owner reviews and accepts the Minecraft EULA, run the server in a separate test installation. Join two clients with matching Forge, GeckoLib and mod builds.
- [ ] Verify each client's HUD, cooldowns and energy are independent. Watch a nearby player cast, die, leave and change dimensions. Confirm state stays synchronized after reconnecting.
- [ ] Check server PvP disabled and enabled, same-team friendly fire disabled, hostile targets, spectators, invulnerable targets, pets, and Forge protection event cancellation.
- [ ] Try rapid inputs with latency. Confirm that the server accepts only equipped manual skills with sufficient energy and no active cooldown. Check logs for exceptions, client-only class loading and missing assets.

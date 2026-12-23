Keep editable .bbmodel projects here. Use File > Plugins in Blockbench and install GeckoLib Models & Animations. Create a GeckoLib Animated Model and choose the matching model type. Use the GeckoLib 4 format for Minecraft 1.20.1.

For an entity named wisp, export under src/main/resources/assets/justpowers/

- geo/wisp.geo.json
- animations/wisp.animation.json
- textures/entity/wisp.png

Use lowercase filenames with underscores. Save the editable project before exporting. The Java renderer must reference the exported paths.

## Malevolent Shrine

Open [malevolent_shrine.bbmodel](malevolent_shrine.bbmodel) in Blockbench. The editable Bedrock project contains the 1024 × 1024 texture and 24 named groups. At default scale, four model units represent a block. The mouth faces positive Z. Preserve the top-level bone names, unrotated cubes and box UVs. The renderer reads each group's baked vertices directly. It animates the roof, horns, mouth and dissolution in Java and lights the `flame`, `lantern_core` and `lattice` groups.

Save the edited project here. Export the Bedrock geometry as `geo/malevolent_shrine.geo.json` and the texture as `textures/entity/malevolent_shrine.png` under `src/main/resources/assets/justpowers/`. Keep the geometry identifier `geometry.malevolent_shrine`. Run the Java checks in the main README to test GeckoLib baking and UV bounds.

### Regenerating the original assets

**These commands overwrite the corresponding editable project or exported files.** Save copies of any manual changes first. From the repository root, run only the steps you need.

1. `java artwork/ShrineAtlas.java` writes the material atlas.
2. `python artwork/malevolent_shrine.py` generates both the Blockbench project with its embedded atlas and the GeckoLib geometry.
3. `java artwork/Icons.java` writes all eight 32-pixel icons under `textures/gui/`. The ultimate retains its original filename `cathedral.png`.

The build uses the exported assets directly. The earlier `cathedral.py` is archived source for the retired model.

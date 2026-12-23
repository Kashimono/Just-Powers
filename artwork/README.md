Keep editable .bbmodel projects here. Use File > Plugins in Blockbench and install GeckoLib Models & Animations. Create a GeckoLib Animated Model and choose the matching model type. Use the GeckoLib 4 format for Minecraft 1.20.1.

For an entity named wisp, export under src/main/resources/assets/justpowers/

- geo/wisp.geo.json
- animations/wisp.animation.json
- textures/entity/wisp.png

Use lowercase filenames with underscores. Save the editable project before exporting. The Java renderer must reference the exported paths.

The original Shrine assets in this folder have editable procedural sources. From the repository root run `java artwork/Icons.java` with JDK 17 to export the eight transparent 32-pixel icons under `textures/gui/`. Run `python artwork/cathedral.py` with Python 3 to export `geo/cathedral.geo.json`. The exports are checked in and neither generator is required to build or run the mod.

The cathedral uses unrotated GeckoLib cubes grouped by material. The client reads the baked cube positions and assigns emissive vertex colors by bone name. The rising and fading animation runs in the temporary arena renderer. The facade does not require a separate texture or animation file.

# Just Powers

This starter registers an empty mod. No gameplay features are included.

Run Setup.cmd in the project directory on Windows with internet access. It requests Blockbench through WinGet, builds with the Gradle 8.8 wrapper, resolves GeckoLib and generates VS Code launch profiles. The local VS Code settings point to Aaron's cached Temurin 17. On another PC set JAVA_HOME and the VS Code Gradle JVM to JDK 17.

In VS Code, let the Gradle import finish. Use Terminal > Run Task > Forge runClient and look for Just Powers and GeckoLib in Mods. For debugging select the generated client profile and press F5. Ctrl+Shift+B builds the jar in build/libs. The isolated test directory is run/. A dedicated server requires reviewing the Minecraft EULA before use.

See artwork/README.md for the separate Blockbench plugin and exports. For a normal Forge installation use the built jar alongside GeckoLib 4.8.2 for Forge 1.20.1. Keep the development setup separate from Fabric.

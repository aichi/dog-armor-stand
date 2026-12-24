# Dog Armor Stand for Paper

This is the Paper companion for the Fabric mod. Paper servers cannot load Fabric mods, so install the Paper JAR separately.

Build the plugin and resource pack from the repository root:

```powershell
./gradlew :paper:build :paper:resourcePack
```

Install `paper/build/libs/dogarmorstand-paper-0.1.3.jar` in the server's `plugins` folder. Clients can load the models and textures with the companion Fabric client resources mod, or use `paper/build/distributions/dogarmorstand-paper-resourcepack-0.1.3.zip` as a resource pack. The plugin adds the crafting recipe and `/dogarmorstand give` command. Right-click a placed stand with wolf armor to store it; use an empty hand to retrieve it.

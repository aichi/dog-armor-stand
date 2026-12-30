# Dog Armor Stand for Paper

Paper servers cannot load Fabric mods, so install the Paper JAR separately.

Build the plugin and resource pack from the repository root:

```powershell
./gradlew :paper:build :paper:resourcePack
```

Install `paper/build/libs/dogarmorstand-paper-0.1.10.jar` in the server's `plugins` folder. The plugin adds the crafting recipe and `/dogarmorstand give` command. Right-click a placed stand with wolf armor to store it; use an empty hand to retrieve it.

The custom stand model and texture are delivered in the resource pack. Host `paper/build/distributions/dogarmorstand-paper-resourcepack-0.1.10.zip` at a public HTTPS URL, then put that URL in `plugins/DogArmorStand/config.yml` as `resource-pack-url`. The plugin sends the pack to players when they join. If the URL is empty, players must install the ZIP themselves or the custom model will be missing.

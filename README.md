# Dog Armor Stand

This repository builds two separate server/client distributions for Minecraft 26.1.2:

- **Fabric mod**: `build/libs/dogarmorstand-0.1.2.jar`. Install it with Fabric and Fabric API. This is the file to upload to CurseForge as a Fabric mod.
- **Paper plugin**: `paper/build/libs/dogarmorstand-paper-0.1.2.jar`. Install it in the server's `plugins` folder.
- **Paper resource pack**: `paper/build/distributions/dogarmorstand-paper-resourcepack-0.1.2.zip`. Paper clients need this pack for the stand's custom model. Install it on each client.

Build the distributables from the repository root with:

```powershell
./gradlew jar :paper:jar :paper:resourcePack
```

Paper does not load Fabric mods; use the Paper plugin on Paper servers and the Fabric JAR on Fabric installations.

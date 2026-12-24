# Dog Armor Stand

This repository builds two separate server/client distributions for Minecraft 26.1.2:

- **Fabric client resources**: `build/libs/dogarmorstand-0.1.4.jar`. Install it in the client's Fabric profile. It supplies the stand models and textures and is client-only.
- **Paper plugin**: `paper/build/libs/dogarmorstand-paper-0.1.4.jar`. Install it in the server's `plugins` folder.
- **Paper resource pack**: `paper/build/distributions/dogarmorstand-paper-resourcepack-0.1.4.zip`. This is an alternative for clients that do not use Fabric.

Build the distributables from the repository root with:

```powershell
./gradlew jar :paper:jar :paper:resourcePack
```

Paper does not load Fabric mods; use the Paper plugin on Paper servers and the Fabric JAR on Fabric installations.

# Dog Armor Stand 0.2.0

Stojan na vlčí brnění pro Minecraft Java Edition 26.4 a 26.4.1. Konstrukce ze smrkových prken a kamenná základna používají stejný model na Fabricu i na Paperu. Nasazené brnění vykresluje Minecraft včetně barvy a prasklin.

## Instalace

Sestavené soubory najdeš v `build/distribution/`.

| Kde hraješ | Co nainstalovat |
| --- | --- |
| Singleplayer s Fabricem | `dogarmorstand-0.2.0.jar` do `mods/` spolu s Fabric API pro danou verzi hry. Použij Java 25 a Fabric Loader 0.20.1 nebo novější. |
| Fabric server | Plný mod a Fabric API na server i na klienty. |
| Paper | `dogarmorstand-paper-0.2.0.jar` do `plugins/`. Pro distribuci modelu použij `dogarmorstand-paper-resourcepack-0.2.0.zip`. Podrobnosti v [návodu pro Paper](paper/README.md). |
| Běžný hráč na Paperu | Stačí přijmout serverový balíček nebo nahrát ZIP do `resourcepacks/` a aktivovat ho. |
| Hráč na Paperu s Fabric Loaderem | Volitelný `dogarmorstand-0.2.0-client-resources.jar` do `mods/` poskytuje stejnou grafiku bez vlastních registrů. Nevyžaduje Fabric API. |

**Zvol jen jeden Fabric JAR.** Plný mod obnovuje původní vlastní blok, předmět a blokovou entitu. Pro profil určený výhradně pro Paper stačí klientská varianta. Server může i při lokálně dostupném modelu vyžadovat svůj balíček. Další verze Minecraftu vyžadují novou kontrolu rendereru, formátu prostředků a API.

## Použití

Recept se odemyká při připojení do hry. Otevři knihu u pracovního stolu 3 × 3. Pokud nemáš všechny suroviny, vypni filtr vyrobitelných předmětů.

| 1 | 2 | 3 |
| --- | --- | --- |
| Provázek | Klacek | Železný ingot |
| Cobblestone slab | Cobblestone slab | Cobblestone slab |

Polož stojan na pevný povrch. Klikni pravým tlačítkem s vlčím brněním pro vložení, prázdnou hlavní rukou pro vyzvednutí. Při rozebrání se uložené brnění vrátí i v kreativním režimu. V survivalu se vrátí také stojan. Na Paperu lze využít i spodní půlblok.

## Společné zdroje

- `common/src/main/java` – identifikátory, výška brnění a pravidla vkládání a vyjímání.
- `src/main/resources/assets/dogarmorstand` – jediný zdroj modelů, transformací a překladů pro všechny tři klientské balíčky. Textury smrkových prken, dlažebních kostek i brnění poskytuje hra.
- `src/main/resources/data/dogarmorstand/recipe/dog_armor_stand.json` – stejný předpis načítá Fabric a ze svého JAR i Paper. Zachovej tvar `crafting_shaped`, jednotlivá ID vanilla surovin a výsledek jeden stojan.
- `src/main/java` – plný Fabric mod včetně klientského rendereru. Vrstva `WolfArmorLayer` se vyhledá po výměně rendereru. Přístup k seznamu vrstev zajišťuje `dogarmorstand.accesswidener`.
- `paper/` – serverová implementace a `pack.mcmeta`. Stav uloženého brnění spravuje vždy server daného světa. Přímý přenos uložených světů mezi Fabricem a Paperem není součástí pluginu.

## Sestavení a ověření

```sh
./gradlew clean build
./gradlew :test :validateAccessWidener -Pminecraft_version=26.4.1 -Pfabric_api_version=0.170.1+26.4.1
```

Na Windows použij `gradlew.bat`. Hlavní sestavení cílí na nejnižší podporovanou verzi 26.4. Úloha `distribution` vytvoří čtyři soubory bez testů. `check` spustí také `verifyDistribution`, která srovná obsah prostředků, oba recepty a vazby modelu. Testy Fabricu používají registry a kodeky Minecraftu. Paper testy běží na MockBukkit 4.134.1 s odpovídajícími testovacími registry 26.3; tato závislost se do pluginu nebalí.

Před vydáním zkontroluj ve hře orientaci modelu ve všech čtyřech směrech, obarvené a poškozené brnění, chování dvou hráčů, ochrany pozemků, opětovné připojení i návrat do chunku po restartu.

# 1.19.2 changelog

## 1.5.3
Backport of Create Ore Excavation 1.5.3 (Minecraft 1.20.1) to Forge 1.19.2 and Create 0.5.1.

New since 1.2.3:
- Sample Drill and Ore Vein Atlas
- Ore Vein Finder shows the distance to the nearest vein and can be filtered using the atlas
- Ore Vein Finder turtles (CC: Tweaked), JourneyMap overlay
- `/coe locate` and `/coe removevein`
- Drilling fluid for the Fluid Well Extractor
- New Lapis, Nether Gold and Netherite veins, new item textures and translations

Before updating an existing world:
- Veins saved by 1.2.x are converted, including how much was already extracted. Machines keep working.
- Chunks that had not been checked yet use the new generator. Veins are much rarer than in 1.2.x, use the Ore Vein Finder to locate them.
- 1.2.x did not always save a vein that was only found with the Ore Vein Finder. Such a vein can change after the update.
- The recipe format changed: veins are now separate from the drilling and extracting recipes. Custom veins made for 1.2.x (KubeJS or data packs) have to be rewritten, see the README.
- `generationChance` is gone from the server config, every vein has its own `placement` instead.

Fixed compared to the original 1.5.3:
- `/coe setvein` with a multiplier did nothing
- Vein changes were not always saved
- The atlas showed wrong vein sizes
- Excluding a vein in the atlas did not clear the selected target

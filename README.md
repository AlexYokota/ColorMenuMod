<h1>
  <img src="preview.png" width="72" align="middle" alt="Color (nearly) Everything icon">
  Color (nearly) Everything
</h1>

A Necesse mod that recolors tiles, objects, liquids, clothes, armor, weapons, tools, pets and mounts, with automatic color regions and a built-in pixel editor to redraw them.<br>
**[Steam Workshop](https://steamcommunity.com/sharedfiles/filedetails/?id=3801441584)** · Java · Gradle

## Overview

Necesse is pixel art, and its sprites have no color metadata: a wall, a table and a sword are plain images. To recolor them without a texture pack per color, this mod analyzes every sprite, splits it into up to five color regions and rebuilds the texture with your colors at draw time. The regions are found automatically by an algorithm, and a pixel editor lets you correct them or paint entirely new ones, which can be applied to a single object or to every object of that type. Everything is built to run on dedicated servers, where each player sees their own colors.

![The Color Menu with five region swatches and recolored chests and house](preview1.png)

*The main window: five region swatches, the apply, copy and remove tools, the pixel editor, the variant browser and the item, pet and mount window. The house, floors, bench and chests in the background are recolored.*

![The pixel editor showing a bench and its painted regions](preview2.png)

*The pixel editor: the original sprites on the left and the painted color regions on the right, with brush sizes, a line tool, undo and redo, and a choice between this instance and all instances.*

![The item, pet and mount window with a recolored armor set](preview3.png)

*Items, pets and mounts have their own window with the same swatches and pixel editor.*

![The color picker with a hex field and favorite colors](preview4.png)

*The color picker: gradient, hue slider, hex input, an on-screen pipette and 24 favorite slots.*

## Features

- **Recolor nearly everything.** Tiles, terrain, liquids, objects (including multi-tile, wall, door, window, fence, bed, flower, seed and grass objects), clothes and cosmetics, armor, weapons, tools, pets and mounts
- **Automatic color regions.** Up to five regions per sprite are detected from the pixels themselves, and each gets its own color. An empty slot keeps the vanilla color of that region
- **Pixel editor.** Redraw the region map of any sprite with 1, 3 and 5 pixel brushes, a line tool, undo and redo and zoom and pan. An extra eraser swatch removes areas from the coloring, for example to keep a tree trunk vanilla and put all five regions on the crown
- **Variants.** A region map you painted is stored as a named variant. Apply it to the selected instance only, or set it as the default for all objects of that type (the latter needs moderator permissions on a server). A browser lists, applies and deletes your variants
- **Color picker.** Gradient picker with hex input, 24 favorite slots, and an on-screen pipette that copies the color under the cursor, which also makes it easy to start from a vanilla color
- **Copy and remove.** Copy the coloring of one object to other objects of the same type, or remove colors and variants to go back to vanilla
- **Items stay colored.** Item colors are stored in the item itself, so a recolored sword keeps its look when you give it to another player
- **Per player colors in multiplayer.** Each player sees their own coloring. Where a player has not colored something, they see the first coloring someone applied, or the last one if the server uses the override option
- **Config for the algorithm.** All region detection and color application parameters are in a config file
- **Hotkeys.** N opens the menu and R cycles through the object layers while selecting. Both can be rebound in the controls menu

## How it works

Recoloring is a texture swap. The mod never edits the world, it changes which texture a draw call receives. That makes the interesting parts the region detection that decides what gets which color, and the many places where a texture can be drawn from.

### Finding the color regions

`TextureColorRegions.analyze` turns a sprite into a region map without any clustering library, in five steps:

1. **Perceptual color space.** Every visible pixel is converted to Oklab and split into hue, chroma and lightness.
2. **Region growing.** Starting from an unassigned pixel, the region grows over its 8 neighbors. A pixel joins when its lightness is close to the region's running average and its hue is close to the region's chroma-weighted average hue. Both thresholds loosen for pixels with low chroma, because the hue of a gray pixel is meaningless.
3. **Merging.** Regions smaller than a minimum size are held back. The rest are merged greedily, always the pair that fits its merge thresholds with the most slack, until no pair fits. The thresholds scale with how many regions are left, so the algorithm merges more eagerly when it is far above the cap and stops sooner when it is below it.
4. **Folding and adjacent merging.** Small regions are absorbed by the neighbor they share the longest border with. Regions that touch each other get extra hue and lightness leniency, because a shadow and its surface usually belong together. The result is merged once more.
5. **Capping and snapping.** The largest regions are kept up to the maximum, and the map is snapped to the game's visual pixel grid by majority vote per block, so a region boundary never cuts through a screen pixel.

The number of regions is not fixed. A sprite with one dominant color ends up with one region, and a complex sprite is reduced to the cap. Earlier attempts with k-means clustering and smoothing passes produced sub-pixel artifacts, which the grid snapping and the merge-only design avoid. The map for a variant is stored as a small PNG (`RegionMapCodec`), so a painted region map survives a restart and can be sent to other players.

### Applying a color

`TextureRecolorer` rebuilds the texture pixel by pixel in HSB. The hue and saturation come from the region's target color, and the brightness keeps the sprite's own shading: the new value is the target value plus the pixel's deviation from the region's mean brightness, scaled by a contrast setting. Very dark targets reduce the saturation so black stays black, and alpha is untouched. Results are cached by source texture, region colors and level, and `TextureSnapshot` keeps an independent pixel copy of the vanilla texture, so recoloring never reads back from the already recolored one.

### Hooking into the rendering

Every kind of thing the game draws needed its own entry point, and the hooks were chosen for what they could safely reach. Several hooks into the game's rendering code crashed the graphics driver during development, so the final set of hooks is deliberately small and sits on the methods listed below.

| Target | Hook |
| --- | --- |
| Objects, multi-tile objects, walls, doors, windows, beds, plants, fruit bushes | A per-thread context of "which objects are being drawn on this tile" is pushed by patches on `GameObject.addDrawables`, `addLayerDrawables` and `ObjectRegionLayer.addObjectDrawablesByRegion`. A patch on `TextureDrawOptions.initDraw` then swaps the texture argument if it is one of the registered object textures |
| Carpets, edged tiles, terrain splat tiles | Patches on `ModularCarpetObject.addLayerDrawables`, `EdgedTiledTexture.addDrawables` and `TerrainSplatterTile.addDrawables` add recolored drawables after the vanilla ones |
| Liquids | `LiquidTile.addFullDrawables` (both variants) is skipped and replaced, and `LevelTileLiquidDrawOptions.draw` draws the extra layers. The water sheets are recolored into per-color atlases |
| Armor and chest armor | One patch per texture getter (main, front, back, left and right arms) swaps the returned texture |
| Held items, item icons | Patches on `Item.getItemSprite`, `getAttackSprite`, `holdsItem` and `getHoldItemDrawOptions` |
| Pets and mounts | `Mob.addDrawables` swaps the texture fields of the mob before it draws and restores them after. The coloring is looked up by the mob's unique ID |
| Wall and door previews | Placement preview patches lock the wall so the preview is not recolored by a neighboring object |
| Pixel editor | Patches on the sprite and section calls of the draw options record which sprite pieces an object draws, so the editor can offer each piece of a multi-sprite object |

```mermaid
sequenceDiagram
    participant Level as Level drawing
    participant Ctx as Draw context
    participant Draw as TextureDrawOptions.initDraw
    participant Cache as Recolor cache
    Level->>Ctx: Push the objects on this tile (patched addDrawables)
    Level->>Draw: Draw with the vanilla texture
    Draw->>Ctx: Which object owns this texture?
    Ctx-->>Draw: Object, layer and tile
    Draw->>Cache: Texture for this source, region map and colors
    Cache-->>Draw: Cached or freshly recolored texture
    Note over Draw: The recolored texture replaces the argument
    Level->>Ctx: Pop the context when the method exits
```

### Finding what can be recolored

Objects are not listed by hand. At resource loading the mod walks the object registry and registers every class with a texture field the mod can read: a `GameTexture` field named `texture` or `baseTexture`, plus any other texture field and the vanilla damage-stage wrapper `ObjectDamagedTextureArray`, found with reflection. That also covers objects added by other mods. Texture snapshots of the registered objects are captured eagerly while the game loads.

### Where the data lives

- **World data.** The server stores the colors and variant assignments in a custom `WorldData` saved with the world, keyed by the world's unique ID and the character that applied them.
- **Variant library and favorites.** Variants are saved as PNG files in the mod's folder, with an index, and your favorite colors live next to them.
- **Items.** The colors and the variant of an item are written into its own game data, so they travel with it.

### Multiplayer

Every change is a request that the server accepts, stores and pushes to the players who should see it. Each player's own coloring wins for that player, and otherwise the first coloring stays visible, unless the server turned on the override option, in which case the last one wins for everybody. Destroying an object clears its colors for everyone. Setting a variant as default for all instances is checked against the player's permission level on the server.

Updates are delivered reliably. The server remembers the latest pending update per target, resends it every 1.2 seconds until the client acknowledges it and gives up after five attempts. Initial synchronization is sent in chunks. Custom variant images are uploaded to the server and pushed to the other players, so a player sees the same region map as the one who painted it.

## Installation

Subscribe on the [Steam Workshop page](https://steamcommunity.com/sharedfiles/filedetails/?id=3801441584) and Steam downloads the mod for you. Enable it in Necesse's mod list if it is not already enabled, then load your world.

**Multiplayer.** The mod has to be installed on the server as well as on the players' clients. The setting that decides which coloring wins is read on the server.

**Using it.** Press N or use the Color Menu button to open the window. Pick colors in the slots, press Apply and select a tile or object. Press R while selecting to cycle through the layers, and use it to reach tiles under an object.

**Controls.**

| Action | Default key |
| --- | --- |
| Open Color Menu | N |
| Layer Cycling | R |

**Configuration.** On first start the mod writes its files to the `mods/ColorMenu` folder inside the game's app data folder (on Windows, `C:\Users\<Username>\AppData\Roaming\Necesse\mods\ColorMenu`). The files are read once when the game starts.

`serverconfig.txt` has one option:

| Option | Default | Description |
| --- | --- | --- |
| `multiplayerColorOverride` | `false` | When `true`, the most recent coloring wins for everyone. When `false`, every player sees their own and otherwise the first one |

`regionconfig.txt` controls region detection and recoloring. The defaults are tuned, so change them with care.

| Option | Default | Description |
| --- | --- | --- |
| `maxRegions` | `5` | Maximum number of regions per sprite |
| `minRegionPixels` | `4` | Regions smaller than this are folded into a neighbor |
| `visualPixelBlockSize` | `2` | Size of the block the region map snaps to |
| `hueThresholdDegrees` | `13` | Hue distance within which pixels and regions count as the same |
| `fullConfidenceChroma` | `13` | Chroma above which the hue is trusted fully |
| `maxLeniencyDegrees` | `8` | Extra hue tolerance for low-chroma pixels |
| `adjacentHueLeniencyDegrees` | `12` | Extra hue tolerance between touching regions |
| `baseLightnessThreshold` | `8` | Lightness distance within which pixels and regions count as the same |
| `maxLightnessLeniency` | `50` | Extra lightness tolerance for high-chroma pixels |
| `adjacentLightnessLeniency` | `30` | Extra lightness tolerance between touching regions |
| `minRegionCountBiasMultiplier`, `maxRegionCountBiasMultiplier`, `regionCountBiasCurve` | `0.4`, `1.8`, `1.0` | How strongly the merge thresholds scale with the number of regions left |
| `recolorMinValue`, `recolorMaxValue` | `0.08`, `0.75` | Range of the target brightness |
| `recolorShadingContrast` | `1.0` | How much of the sprite's own shading is kept. At `0` the older blend settings below are used |
| `recolorBrightenStrength`, `recolorDarkenStrength` | `0.25`, `0.75` | Blend strength towards a brighter or darker target when the contrast is `0` |

**Known limitations.**
- The starter shirt and shoes do not show the right color, because they are drawn with a special shader that sits on top of the texture the mod changes
- Liquids cannot have their own region variants, because their look is composed from several texture maps and a wave shader
- The arms of cosmetic shirts are separate sprites. They take the color of the largest region, and custom regions for them are not supported
- Summons other than pets and mounts, other mobs and animals, and the underground rock wall cannot be recolored

## Building from source

The build compiles against the game's own `Necesse.jar` and `lib` folder, so you need Necesse installed and a JDK. I build with JDK 12, while the code itself is compiled at Java 8 level. The Gradle wrapper is included, so no separate Gradle install is needed.

1. Set `gameDirectory` at the top of `build.gradle` to your Necesse install folder. The build stops with an error if it cannot find `Necesse.jar` there.
2. Point `JAVA_HOME` at your JDK and run the `buildModJar` task from the repository root. In PowerShell:

   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-12.0.2"
   .\gradlew.bat buildModJar
   ```

   The mod jar is written to `build/jar/Color Menu.jar`.
3. To test the built mod without being subscribed to it on Steam, and to publish or update it, add a launch option to Necesse in Steam that points at the build output:

   ```
   -mod G:\path\to\ColorMenu\build\jar
   ```

   When the game is started with that option, the in-game mod browser lets you upload the mod as a new Workshop item or update the existing one.

## Tech stack

- Java, compiled at source and target level 1.8
- Gradle build (wrapper included) that generates the mod info file and packages the mod jar
- Necesse modding API: game tools, forms and custom UI components, network packets, world data, item game data, the object registry and mod controls
- ByteBuddy method advice on about 30 game methods, with reflection to read texture fields and swap them
- Image processing in plain Java: Oklab conversion, region growing, greedy region merging and HSB recoloring, with no external libraries
- Mod ID `thealmightylootius.colormenu`
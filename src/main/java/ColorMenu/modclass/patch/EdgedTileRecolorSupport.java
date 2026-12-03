package ColorMenu.modclass.patch;

import java.awt.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelTileTerrainDrawOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;
import necesse.gfx.gameTexture.MergeFunction;
import necesse.level.gameTile.EdgedTiledTexture;
import necesse.level.gameTile.GameTile;
import necesse.level.maps.Level;

public class EdgedTileRecolorSupport {

    private static volatile Field textureNameField;
    private static volatile Field texturesField;
    private static volatile Method getEdgeMergeFunctionMethod;
    private static volatile Method isMergeTileMethod;
    private static final Map<String, Method> quadrantMethodCache = new ConcurrentHashMap<>();

    public static boolean isColorableTile(Level level, int tileX, int tileY) {
        return level.getTile(tileX, tileY) instanceof EdgedTiledTexture;
    }

    public static boolean hasPendingColor(Level level, int tileX, int tileY) {
        if (!isColorableTile(level, tileX, tileY)) {
            return false;
        }
        GameTile tile = level.getTile(tileX, tileY);
        return resolveColors(tile, level, tileX, tileY) != null;
    }

    public static void addColoredOverlay(EdgedTiledTexture tile, Level level, int tileX, int tileY, GameCamera camera, LevelTileTerrainDrawOptions underLiquidList) {
        if (level.getTile(tileX, tileY) != tile) {
            return;
        }
        Color[] regionColors = resolveColors(tile, level, tileX, tileY);
        if (regionColors == null) {
            return;
        }
        GameTexture rawSource = getOrLoadRawSource(tile);
        if (rawSource == null) {
            return;
        }
        GameTextureSection[][] textures = getTexturesGrid(tile);
        if (textures == null || textures.length == 0 || textures[0].length == 0) {
            return;
        }
        int tilesWidth = textures.length;
        int tilesHeight = textures[0].length;
        int tileSpriteX = Math.floorMod(tileX, tilesWidth);
        int tileSpriteY = Math.floorMod(tileY, tilesHeight);
        MergeFunction edgeMergeFunction = getEdgeMergeFunction(tile);
        GameTexture recoloredCell = getRecoloredCell(tile, rawSource, tileSpriteX, tileSpriteY, edgeMergeFunction, regionColors, level, tileX, tileY);
        if (recoloredCell == null) {
            return;
        }
        GameTextureSection cellSection = new GameTextureSection(recoloredCell);

        Boolean[] mergeTile = level.getRelative(tileX, tileY, Level.adjacentGetters, (x, y) -> isMergeTile(tile, level, (int) x, (int) y), Boolean[]::new);
        boolean isSameTile = true;
        for (Boolean value : mergeTile) {
            if (value == null || !value) {
                isSameTile = false;
                break;
            }
        }

        int drawX = camera.getTileDrawX(tileX);
        int drawY = camera.getTileDrawY(tileY);

        if (isSameTile) {
            TileRecolorSupport.addUnderLiquidSection(underLiquidList, cellSection.sprite(0, 0, 32), drawX, drawY);
            return;
        }

        GameTextureSection topLeft = invokeQuadrant("getTopLeftDrawOptions", tile, cellSection, mergeTile);
        GameTextureSection topRight = invokeQuadrant("getTopRightDrawOptions", tile, cellSection, mergeTile);
        GameTextureSection botLeft = invokeQuadrant("getBotLeftDrawOptions", tile, cellSection, mergeTile);
        GameTextureSection botRight = invokeQuadrant("getBotRightDrawOptions", tile, cellSection, mergeTile);
        if (topLeft == null || topRight == null || botLeft == null || botRight == null) {
            return;
        }
        TileRecolorSupport.addUnderLiquidSection(underLiquidList, topLeft, drawX, drawY);
        TileRecolorSupport.addUnderLiquidSection(underLiquidList, topRight, drawX + 16, drawY);
        TileRecolorSupport.addUnderLiquidSection(underLiquidList, botLeft, drawX, drawY + 16);
        TileRecolorSupport.addUnderLiquidSection(underLiquidList, botRight, drawX + 16, drawY + 16);
    }

    public static GameTexture getVanillaCell(EdgedTiledTexture tile, Level level, int tileX, int tileY) {
        GameTexture rawSource = getOrLoadRawSource(tile);
        if (rawSource == null) {
            return null;
        }
        GameTextureSection[][] textures = getTexturesGrid(tile);
        if (textures == null || textures.length == 0 || textures[0].length == 0) {
            return null;
        }
        int tilesWidth = textures.length;
        int tilesHeight = textures[0].length;
        int tileSpriteX = Math.floorMod(tileX, tilesWidth);
        int tileSpriteY = Math.floorMod(tileY, tilesHeight);
        MergeFunction edgeMergeFunction = getEdgeMergeFunction(tile);
        return ensureOriginalCell(tile, rawSource, tileSpriteX, tileSpriteY, edgeMergeFunction);
    }

    public static String getCellSourceKey(EdgedTiledTexture tile, int tileX, int tileY) {
        GameTextureSection[][] textures = getTexturesGrid(tile);
        if (textures == null || textures.length == 0 || textures[0].length == 0) {
            return null;
        }
        int tilesWidth = textures.length;
        int tilesHeight = textures[0].length;
        int tileSpriteX = Math.floorMod(tileX, tilesWidth);
        int tileSpriteY = Math.floorMod(tileY, tilesHeight);
        return cellCacheKey(tile, tileSpriteX, tileSpriteY);
    }

    private static GameTexture getRecoloredCell(EdgedTiledTexture tile, GameTexture rawSource, int tileSpriteX, int tileSpriteY, MergeFunction edgeMergeFunction, Color[] regionColors, Level level, int tileX, int tileY) {
        String cellCacheKey = cellCacheKey(tile, tileSpriteX, tileSpriteY);
        if (ensureOriginalCell(tile, rawSource, tileSpriteX, tileSpriteY, edgeMergeFunction) == null) {
            return null;
        }
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(cellCacheKey, worldKey, levelStringID, tileX, tileY);
        return RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
    }

    private static GameTexture ensureOriginalCell(EdgedTiledTexture tile, GameTexture rawSource, int tileSpriteX, int tileSpriteY, MergeFunction edgeMergeFunction) {
        String cellCacheKey = cellCacheKey(tile, tileSpriteX, tileSpriteY);
        GameTexture original = RecoloredTextureCache.getOriginal(cellCacheKey);
        if (original == null) {
            GameTexture rawCell = new GameTexture(cellCacheKey, 64, 96);
            for (int tx = 0; tx < 2; ++tx) {
                for (int ty = 0; ty < 3; ++ty) {
                    rawCell.copy(rawSource, tx * 32, ty * 32, 64 + tileSpriteX * 32, tileSpriteY * 32, 32, 32);
                }
            }
            rawCell.merge(rawSource, 0, 0, edgeMergeFunction);
            RecoloredTextureCache.registerOriginal(cellCacheKey, rawCell);
            RecoloredTextureCache.registerSnapshot(cellCacheKey, TextureSnapshot.captureFromIndependent(rawCell));
            original = rawCell;
        }
        return original;
    }

    private static String cellCacheKey(EdgedTiledTexture tile, int tileSpriteX, int tileSpriteY) {
        return tile.getStringID() + "#cell" + tileSpriteX + "," + tileSpriteY;
    }

    private static GameTexture getOrLoadRawSource(EdgedTiledTexture tile) {
        String cacheKey = tile.getStringID() + "#rawsource";
        GameTexture cached = RecoloredTextureCache.getOriginal(cacheKey);
        if (cached != null) {
            return cached;
        }
        String textureName = getTextureName(tile);
        if (textureName == null) {
            return null;
        }
        GameTexture loaded = TextureSnapshot.loadIndependentCopy("tiles/" + textureName + ".png");
        if (loaded == null) {
            return null;
        }
        RecoloredTextureCache.registerOriginal(cacheKey, loaded);
        return loaded;
    }

    private static String getTextureName(EdgedTiledTexture tile) {
        try {
            Field field = textureNameField;
            if (field == null) {
                field = EdgedTiledTexture.class.getDeclaredField("textureName");
                field.setAccessible(true);
                textureNameField = field;
            }
            return (String) field.get(tile);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: EdgedTileRecolorSupport failed to read textureName: " + e);
            System.out.flush();
            return null;
        }
    }

    private static GameTextureSection[][] getTexturesGrid(EdgedTiledTexture tile) {
        try {
            Field field = texturesField;
            if (field == null) {
                field = EdgedTiledTexture.class.getDeclaredField("textures");
                field.setAccessible(true);
                texturesField = field;
            }
            return (GameTextureSection[][]) field.get(tile);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: EdgedTileRecolorSupport failed to read textures grid: " + e);
            System.out.flush();
            return null;
        }
    }

    private static MergeFunction getEdgeMergeFunction(EdgedTiledTexture tile) {
        try {
            Method method = getEdgeMergeFunctionMethod;
            if (method == null) {
                method = EdgedTiledTexture.class.getDeclaredMethod("getEdgeMergeFunction");
                method.setAccessible(true);
                getEdgeMergeFunctionMethod = method;
            }
            return (MergeFunction) method.invoke(tile);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: EdgedTileRecolorSupport failed to call getEdgeMergeFunction: " + e);
            System.out.flush();
            return MergeFunction.NORMAL;
        }
    }

    private static boolean isMergeTile(EdgedTiledTexture tile, Level level, int tileX, int tileY) {
        try {
            Method method = isMergeTileMethod;
            if (method == null) {
                method = EdgedTiledTexture.class.getDeclaredMethod("isMergeTile", Level.class, int.class, int.class);
                method.setAccessible(true);
                isMergeTileMethod = method;
            }
            return (boolean) method.invoke(tile, level, tileX, tileY);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: EdgedTileRecolorSupport failed to call isMergeTile: " + e);
            System.out.flush();
            return false;
        }
    }

    private static GameTextureSection invokeQuadrant(String methodName, EdgedTiledTexture tile, GameTextureSection cellSection, Boolean[] mergeTile) {
        try {
            Method method = quadrantMethodCache.computeIfAbsent(methodName, name -> {
                try {
                    Method m = EdgedTiledTexture.class.getDeclaredMethod(name, GameTextureSection.class, Boolean[].class);
                    m.setAccessible(true);
                    return m;
                } catch (NoSuchMethodException e) {
                    throw new RuntimeException(e);
                }
            });
            return (GameTextureSection) method.invoke(tile, cellSection, mergeTile);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: EdgedTileRecolorSupport failed to call " + methodName + ": " + e);
            System.out.flush();
            return null;
        }
    }

    private static Color[] resolveColors(GameTile tile, Level level, int tileX, int tileY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        return TileColorStore.get(worldKey, levelStringID, tile.getStringID(), TileRecolorSupport.TILE_LAYER_ID, tileX, tileY);
    }
}
package ColorMenu.modclass.patch;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawOptions.texture.SharedTextureDrawOptions;
import necesse.gfx.drawables.LevelTileTerrainDrawOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;
import necesse.level.gameTile.EdgedTiledTexture;
import necesse.level.gameTile.GameTile;
import necesse.level.gameTile.LiquidTile;
import necesse.level.gameTile.TerrainSplatterTile;
import necesse.level.maps.Level;
import necesse.level.maps.splattingManager.SplattingOptions;

public class TileRecolorSupport {

    public static final int TILE_LAYER_ID = -3;
    public static final int UNDER_LIQUID_PRIORITY = -1000;

    private static final Map<Class<?>, Field> terrainTextureNameFieldCache = new ConcurrentHashMap<>();

    public static boolean isColorableTile(Level level, int tileX, int tileY) {
        GameTile tile = level.getTile(tileX, tileY);
        if (tile instanceof EdgedTiledTexture) {
            return true;
        }
        if (tile instanceof LiquidTile) {
            return ((LiquidTile) tile).isUsingNewTerrainSplatting(level, tileX, tileY);
        }
        if (!(tile instanceof TerrainSplatterTile)) {
            return false;
        }
        TerrainSplatterTile terrainTile = (TerrainSplatterTile) tile;
        if (!terrainTile.isUsingNewTerrainSplatting()) {
            return false;
        }
        SplattingOptions splat = level.regionManager.getSplatTiles(tileX, tileY);
        if (splat == null) {
            return true;
        }
        return SplatEdgeRecolorSupport.isSupportedSplat(splat);
    }

    public static boolean isPixelEditableTile(Level level, int tileX, int tileY) {
        return isColorableTile(level, tileX, tileY) && !(level.getTile(tileX, tileY) instanceof LiquidTile);
    }

    public static boolean isSplatEdge(Level level, int tileX, int tileY) {
        if (level.getTile(tileX, tileY) instanceof LiquidTile) {
            return false;
        }
        return level.regionManager.getSplatTiles(tileX, tileY) != null;
    }

    public static boolean hasPendingColor(Level level, int tileX, int tileY) {
        if (!isColorableTile(level, tileX, tileY)) {
            return false;
        }
        GameTile tile = level.getTile(tileX, tileY);
        return resolveColors(tile, level, tileX, tileY) != null;
    }

    public static void addColoredOverlay(TerrainSplatterTile tile, Level level, int tileX, int tileY, GameCamera camera, LevelTileTerrainDrawOptions underLiquidList) {
        if (level.getTile(tileX, tileY) != tile || !tile.isUsingNewTerrainSplatting()) {
            return;
        }
        SplattingOptions splat = level.regionManager.getSplatTiles(tileX, tileY);
        if (splat != null) {
            if (SplatEdgeRecolorSupport.isSupportedSplat(splat)) {
                SplatEdgeRecolorSupport.addColoredOverlay(tile, splat, level, tileX, tileY, camera, underLiquidList);
            }
            return;
        }
        Color[] regionColors = resolveColors(tile, level, tileX, tileY);
        if (regionColors == null) {
            return;
        }
        GameTexture recoloredPiece = getRecoloredPiece(tile, level, tileX, tileY, regionColors);
        if (recoloredPiece == null) {
            return;
        }
        int drawX = camera.getTileDrawX(tileX);
        int drawY = camera.getTileDrawY(tileY);
        addUnderLiquidOverlay(underLiquidList, recoloredPiece, drawX, drawY);
    }

    public static void addUnderLiquidOverlay(LevelTileTerrainDrawOptions underLiquidList, GameTexture recolored, int drawX, int drawY) {
        addUnderLiquidSection(underLiquidList, new GameTextureSection(recolored), drawX, drawY);
    }

    public static void addUnderLiquidSection(LevelTileTerrainDrawOptions underLiquidList, GameTextureSection section, int drawX, int drawY) {
        GameTexture texture = section.getTexture();
        String baseID = "colormenu_tile_" + System.identityHashCode(texture);
        String drawableID = baseID;
        SharedTextureDrawOptions draws = underLiquidList.specialDrawables.getOrCreate(drawableID, UNDER_LIQUID_PRIORITY, () -> new SharedTextureDrawOptions(texture));
        int suffix = 0;
        while (draws.texture != texture) {
            ++suffix;
            drawableID = baseID + "_" + suffix;
            draws = underLiquidList.specialDrawables.getOrCreate(drawableID, UNDER_LIQUID_PRIORITY, () -> new SharedTextureDrawOptions(texture));
        }
        draws.add(section).pos(drawX, drawY);
    }

    public static GameTexture getVanillaPiece(TerrainSplatterTile tile, Level level, int tileX, int tileY) {
        GameTextureSection vanillaSection = tile.getTerrainTexture(level, tileX, tileY);
        GameTextureSection baseSection = tile.terrainTexture;
        int relativeX = vanillaSection.getStartX() - baseSection.getStartX();
        int relativeY = vanillaSection.getStartY() - baseSection.getStartY();
        int width = vanillaSection.getWidth();
        int height = vanillaSection.getHeight();
        return ensureOriginalPiece(tile, relativeX, relativeY, width, height);
    }

    public static String getPieceSourceKey(TerrainSplatterTile tile, Level level, int tileX, int tileY) {
        GameTextureSection vanillaSection = tile.getTerrainTexture(level, tileX, tileY);
        GameTextureSection baseSection = tile.terrainTexture;
        int relativeX = vanillaSection.getStartX() - baseSection.getStartX();
        int relativeY = vanillaSection.getStartY() - baseSection.getStartY();
        int width = vanillaSection.getWidth();
        int height = vanillaSection.getHeight();
        return pieceCacheKey(tile, relativeX, relativeY, width, height);
    }

    public static GameTexture getOrLoadRawSplatTexture(TerrainSplatterTile tile) {
        String cacheKey = tile.getStringID();
        GameTexture original = RecoloredTextureCache.getOriginal(cacheKey);
        if (original != null) {
            return original;
        }
        String terrainTextureName = getTerrainTextureName(tile);
        if (terrainTextureName == null) {
            return null;
        }
        original = TextureSnapshot.loadIndependentCopy("tiles/" + terrainTextureName + "_splat.png");
        if (original == null) {
            return null;
        }
        RecoloredTextureCache.registerOriginal(cacheKey, original);
        return original;
    }

    private static GameTexture getRecoloredPiece(TerrainSplatterTile tile, Level level, int tileX, int tileY, Color[] regionColors) {
        GameTextureSection vanillaSection = tile.getTerrainTexture(level, tileX, tileY);
        GameTextureSection baseSection = tile.terrainTexture;
        int relativeX = vanillaSection.getStartX() - baseSection.getStartX();
        int relativeY = vanillaSection.getStartY() - baseSection.getStartY();
        int width = vanillaSection.getWidth();
        int height = vanillaSection.getHeight();
        if (ensureOriginalPiece(tile, relativeX, relativeY, width, height) == null) {
            return null;
        }
        String pieceCacheKey = pieceCacheKey(tile, relativeX, relativeY, width, height);
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(pieceCacheKey, worldKey, levelStringID, tileX, tileY);
        return RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
    }

    private static GameTexture ensureOriginalPiece(TerrainSplatterTile tile, int x, int y, int width, int height) {
        String pieceCacheKey = pieceCacheKey(tile, x, y, width, height);
        GameTexture original = RecoloredTextureCache.getOriginal(pieceCacheKey);
        if (original == null) {
            GameTexture rawSource = getOrLoadRawSplatTexture(tile);
            if (rawSource == null) {
                return null;
            }
            GameTexture piece = new GameTexture(pieceCacheKey, width, height);
            piece.copy(rawSource, 0, 0, x, y, width, height);
            RecoloredTextureCache.registerOriginal(pieceCacheKey, piece);
            RecoloredTextureCache.registerSnapshot(pieceCacheKey, TextureSnapshot.captureFromIndependent(piece));
            original = piece;
        }
        return original;
    }

    private static String pieceCacheKey(TerrainSplatterTile tile, int x, int y, int width, int height) {
        return tile.getStringID() + "@" + x + "," + y + "," + width + "," + height;
    }

    private static String getTerrainTextureName(TerrainSplatterTile tile) {
        try {
            Field field = terrainTextureNameFieldCache.computeIfAbsent(tile.getClass(), TileRecolorSupport::findTerrainTextureNameField);
            if (field == null) {
                return null;
            }
            return (String) field.get(tile);
        } catch (IllegalAccessException e) {
            System.out.println("ColorMenu debug: TileRecolorSupport failed to read terrainTextureName: " + e);
            System.out.flush();
            return null;
        }
    }

    private static Field findTerrainTextureNameField(Class<?> tileClass) {
        Class<?> current = tileClass;
        while (current != null) {
            try {
                Field field = current.getDeclaredField("terrainTextureName");
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    private static Color[] resolveColors(GameTile tile, Level level, int tileX, int tileY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        return TileColorStore.get(worldKey, levelStringID, tile.getStringID(), TILE_LAYER_ID, tileX, tileY);
    }
}
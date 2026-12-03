package ColorMenu.modclass.patch;

import java.awt.Color;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.engine.registries.TileRegistry;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelTileTerrainDrawOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;
import necesse.gfx.gameTexture.MergeFunction;
import necesse.level.gameTile.GameTile;
import necesse.level.gameTile.TerrainSplatterTile;
import necesse.level.maps.Level;
import necesse.level.maps.splattingManager.SplattingOptions;

public class SplatEdgeRecolorSupport {

    private static volatile Field splatsField;

    private static final String TERRAIN_ENTRY = "NewTerrainSplattingOption";
    private static final String LIQUID_ENTRY = "NewLiquidSplattingOption";

    public static boolean isSupportedSplat(SplattingOptions splat) {
        Object splatsArray = getSplatsArray(splat);
        if (splatsArray == null) {
            return false;
        }
        int length = Array.getLength(splatsArray);
        for (int i = 0; i < length; ++i) {
            Object entry = Array.get(splatsArray, i);
            if (entry == null) {
                return false;
            }
            String entryName = entry.getClass().getSimpleName();
            if (!entryName.equals(TERRAIN_ENTRY) && !entryName.equals(LIQUID_ENTRY)) {
                return false;
            }
        }
        return true;
    }

    public static void addColoredOverlay(TerrainSplatterTile baseTile, SplattingOptions splat, Level level, int tileX, int tileY, GameCamera camera, LevelTileTerrainDrawOptions underLiquidList) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        Color[] regionColors = TileColorStore.get(worldKey, levelStringID, baseTile.getStringID(), TileRecolorSupport.TILE_LAYER_ID, tileX, tileY);
        if (regionColors == null) {
            return;
        }
        GameTexture original = getVanillaComposite(baseTile, splat, level, tileX, tileY);
        if (original == null) {
            return;
        }
        String cacheKey = compositeCacheKey(tileX, tileY, level);
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(cacheKey, worldKey, levelStringID, tileX, tileY);
        GameTexture recolored = RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
        if (recolored == null) {
            return;
        }
        int drawX = camera.getTileDrawX(tileX);
        int drawY = camera.getTileDrawY(tileY);
        TileRecolorSupport.addUnderLiquidOverlay(underLiquidList, recolored, drawX, drawY);
    }

    public static GameTexture getVanillaComposite(TerrainSplatterTile baseTile, SplattingOptions splat, Level level, int tileX, int tileY) {
        String cacheKey = compositeCacheKey(tileX, tileY, level);
        GameTexture original = RecoloredTextureCache.getOriginal(cacheKey);
        if (original == null) {
            original = buildBaselineComposite(baseTile, splat, level, tileX, tileY);
            if (original == null) {
                return null;
            }
            RecoloredTextureCache.registerOriginal(cacheKey, original);
            RecoloredTextureCache.registerSnapshot(cacheKey, TextureSnapshot.captureFromIndependent(original));
        }
        return original;
    }

    private static String compositeCacheKey(int tileX, int tileY, Level level) {
        return "splatedge@" + tileX + "," + tileY + "@" + level.getIdentifierHashCode();
    }

    public static String getCompositeSourceKey(int tileX, int tileY, Level level) {
        return compositeCacheKey(tileX, tileY, level);
    }

    private static GameTexture buildBaselineComposite(TerrainSplatterTile baseTile, SplattingOptions splat, Level level, int tileX, int tileY) {
        GameTexture baseSplatSource = TileRecolorSupport.getOrLoadRawSplatTexture(baseTile);
        if (baseSplatSource == null) {
            return null;
        }
        GameTextureSection baseVanillaSection = baseTile.getTerrainTexture(level, tileX, tileY);
        GameTextureSection baseFullSection = baseTile.terrainTexture;
        int baseRelX = baseVanillaSection.getStartX() - baseFullSection.getStartX();
        int baseRelY = baseVanillaSection.getStartY() - baseFullSection.getStartY();
        int size = baseVanillaSection.getWidth();
        GameTexture composite = new GameTexture("splatedge " + tileX + "," + tileY, size, size);
        composite.copy(baseSplatSource, 0, 0, baseRelX, baseRelY, size, size);

        Object splatsArray = getSplatsArray(splat);
        if (splatsArray == null) {
            return null;
        }
        int length = Array.getLength(splatsArray);
        for (int i = 0; i < length; ++i) {
            Object entry = Array.get(splatsArray, i);
            if (entry == null) {
                return null;
            }
            String entryName = entry.getClass().getSimpleName();
            if (entryName.equals(LIQUID_ENTRY)) {
                continue;
            }
            if (!entryName.equals(TERRAIN_ENTRY)) {
                return null;
            }
            short neighborTileID = getShortField(entry, "tile");
            byte spriteX = getByteField(entry, "spriteX");
            byte spriteY = getByteField(entry, "spriteY");
            byte drawXOffset = getByteField(entry, "drawXOffset");
            byte drawYOffset = getByteField(entry, "drawYOffset");
            GameTile neighborTileObj = TileRegistry.getTile(neighborTileID);
            if (!(neighborTileObj instanceof TerrainSplatterTile)) {
                continue;
            }
            TerrainSplatterTile neighborTile = (TerrainSplatterTile) neighborTileObj;
            GameTexture neighborSplatSource = TileRecolorSupport.getOrLoadRawSplatTexture(neighborTile);
            if (neighborSplatSource == null) {
                continue;
            }
            GameTextureSection neighborPieceSection = neighborTile.getSplattingTexture(level, tileX, tileY).sprite(spriteX, spriteY, 32);
            GameTextureSection neighborFullSection = neighborTile.terrainTexture;
            int relX = neighborPieceSection.getStartX() - neighborFullSection.getStartX();
            int relY = neighborPieceSection.getStartY() - neighborFullSection.getStartY();
            int pieceWidth = neighborPieceSection.getWidth();
            int pieceHeight = neighborPieceSection.getHeight();
            GameTexture pieceTexture = new GameTexture("splatpiece " + tileX + "," + tileY + "," + i, pieceWidth, pieceHeight);
            pieceTexture.copy(neighborSplatSource, 0, 0, relX, relY, pieceWidth, pieceHeight);
            composite.merge(pieceTexture, drawXOffset, drawYOffset, MergeFunction.NORMAL);
        }
        return composite;
    }

    private static Object getSplatsArray(SplattingOptions splat) {
        try {
            Field field = splatsField;
            if (field == null) {
                field = SplattingOptions.class.getDeclaredField("splats");
                field.setAccessible(true);
                splatsField = field;
            }
            return field.get(splat);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: SplatEdgeRecolorSupport failed to read splats array: " + e);
            System.out.flush();
            return null;
        }
    }

    private static short getShortField(Object entry, String name) {
        Object value = getFieldValue(entry, name);
        return value instanceof Short ? (Short) value : 0;
    }

    private static byte getByteField(Object entry, String name) {
        Object value = getFieldValue(entry, name);
        return value instanceof Byte ? (Byte) value : 0;
    }

    private static Object getFieldValue(Object entry, String name) {
        try {
            Field field = entry.getClass().getField(name);
            field.setAccessible(true);
            return field.get(entry);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: SplatEdgeRecolorSupport failed to read field " + name + ": " + e);
            System.out.flush();
            return null;
        }
    }
}
package ColorMenu.modclass.patch;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.LiquidSheetRecolorer;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.recolor.TextureRegionMatcher;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.gfx.drawOptions.texture.ShaderSprite;
import necesse.gfx.drawOptions.texture.SharedTextureDrawOptions;
import necesse.gfx.drawables.LevelTileLiquidDrawOptions;
import necesse.gfx.drawables.LevelTileLiquidRegionDrawOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;
import necesse.level.gameTile.GameTile;
import necesse.level.gameTile.LiquidTile;
import necesse.level.maps.Level;
import necesse.level.maps.biomes.Biome;
import necesse.level.maps.regionSystem.Region;

public class LiquidRecolorSupport {

    private static final int REFERENCE_FRAME_WIDTH = 224;
    private static final int QUANTIZE_SHIFT = 3;
    private static final int MAX_ATLASES = 40;
    private static final int MAX_ATLAS_SIZE = 8192;
    private static final int[] NEIGHBOR_DX = {0, 1, 0, -1, 1, 1, -1, -1};
    private static final int[] NEIGHBOR_DY = {-1, 0, 1, 0, -1, 1, 1, -1};

    private static final Object buildLock = new Object();
    private static final Map<String, AtlasEntry> atlasCache = new ConcurrentHashMap<>();
    private static final Set<String> failedKeys = ConcurrentHashMap.newKeySet();
    private static final Map<String, LiquidSheetRecolorer.RegionStats> referenceStats = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Field> splatNamesFieldCache = new ConcurrentHashMap<>();
    private static final Map<LevelTileLiquidDrawOptions, Map<String, ExtraOptions>> extras = Collections.synchronizedMap(new WeakHashMap<>());
    private static long nextAtlasId = 0L;
    private static GameTexture.BlendQuality vanillaBlendQuality;
    private static boolean vanillaBlendQualityResolved;

    private static final class AtlasEntry {
        final long id;
        final GameTexture texture;
        final int[] sheetIndexes;
        final int[] sheetOffsetsY;

        AtlasEntry(long id, GameTexture texture, int[] sheetIndexes, int[] sheetOffsetsY) {
            this.id = id;
            this.texture = texture;
            this.sheetIndexes = sheetIndexes;
            this.sheetOffsetsY = sheetOffsetsY;
        }

        int offsetYOf(int sheetIndex) {
            for (int i = 0; i < this.sheetIndexes.length; ++i) {
                if (this.sheetIndexes[i] == sheetIndex) {
                    return this.sheetOffsetsY[i];
                }
            }
            return -1;
        }
    }

    private static final class ExtraOptions {
        final long atlasId;
        final SharedTextureDrawOptions options;

        ExtraOptions(long atlasId, SharedTextureDrawOptions options) {
            this.atlasId = atlasId;
            this.options = options;
        }
    }

    public static boolean tryAddBlended(LiquidTile tile, LevelTileLiquidDrawOptions liquidList, Level level, int tileX, int tileY, int spriteX, int spriteY, Biome biome, float[] advColor, int subSpriteX, int subSpriteY, int drawX, int drawY) {
        try {
            return tryAdd(tile, liquidList, level, tileX, tileY, spriteX, spriteY, biome, advColor, null, true, subSpriteX, subSpriteY, drawX, drawY);
        } catch (Exception e) {
            reportOnce("blended draw", e);
            return false;
        }
    }

    public static boolean tryAddSimple(LiquidTile tile, LevelTileLiquidDrawOptions liquidList, Level level, int tileX, int tileY, int spriteX, int spriteY, Biome biome, int drawX, int drawY) {
        try {
            Color color = tile.getNewSplattingLiquidColor(level, tileX, tileY, biome);
            return tryAdd(tile, liquidList, level, tileX, tileY, spriteX, spriteY, biome, null, color, false, 0, 0, drawX, drawY);
        } catch (Exception e) {
            reportOnce("simple draw", e);
            return false;
        }
    }

    public static void drawExtras(LevelTileLiquidDrawOptions liquidList) {
        Map<String, ExtraOptions> perList = extras.remove(liquidList);
        if (perList == null) {
            return;
        }
        List<ExtraOptions> toDraw;
        synchronized (perList) {
            toDraw = new ArrayList<>(perList.values());
        }
        for (ExtraOptions extra : toDraw) {
            extra.options.draw();
        }
    }

    private static boolean tryAdd(LiquidTile tile, LevelTileLiquidDrawOptions liquidList, Level level, int tileX, int tileY, int spriteX, int spriteY, Biome biome, float[] advColor, Color color, boolean useSub, int subSpriteX, int subSpriteY, int drawX, int drawY) {
        if (liquidList == null || level == null || !level.isClient()) {
            return false;
        }
        Color[] colors = resolveColors(tile, level, tileX, tileY);
        if (colors == null) {
            return false;
        }
        LiquidTile.TextureIndexes indexes = tile.getTextureIndexes(level, tileX, tileY, biome);
        AtlasEntry atlas = getAtlas(tile, level, indexes, colors);
        if (atlas == null) {
            return false;
        }
        LevelTileLiquidRegionDrawOptions vanillaOptions = liquidList.getByTile(level, tileX, tileY);
        if (vanillaOptions == null) {
            return true;
        }
        SharedTextureDrawOptions options = getExtraOptions(liquidList, level, tileX, tileY, atlas);
        if (options == null) {
            return false;
        }
        GameTextureSection shallowFresh = translate(tile, atlas, indexes.freshShallow, indexes.freshAnimTime, level, tileX, tileY, spriteX, spriteY, useSub, subSpriteX, subSpriteY);
        GameTextureSection deepFresh = translate(tile, atlas, indexes.freshDeep, indexes.freshAnimTime, level, tileX, tileY, spriteX, spriteY, useSub, subSpriteX, subSpriteY);
        GameTextureSection shallowSalt = translate(tile, atlas, indexes.saltShallow, indexes.saltAnimTime, level, tileX, tileY, spriteX, spriteY, useSub, subSpriteX, subSpriteY);
        GameTextureSection deepSalt = translate(tile, atlas, indexes.saltDeep, indexes.saltAnimTime, level, tileX, tileY, spriteX, spriteY, useSub, subSpriteX, subSpriteY);
        if (shallowFresh == null || deepFresh == null || shallowSalt == null || deepSalt == null) {
            return false;
        }
        ShaderSprite dataSprite = useSub ? vanillaOptions.getSubShaderSprite(tileX, tileY, subSpriteX, subSpriteY) : vanillaOptions.getShaderSprite(tileX, tileY);
        SharedTextureDrawOptions.Wrapper wrapper = options.add(shallowFresh).addShaderSprite(new ShaderSprite(1, deepFresh)).addShaderSprite(new ShaderSprite(2, shallowSalt)).addShaderSprite(new ShaderSprite(3, deepSalt)).addShaderSprite(dataSprite);
        if (useSub) {
            wrapper.advColor(advColor).pos(drawX, drawY);
        } else {
            wrapper.color(color).pos(drawX, drawY);
        }
        return true;
    }

    private static GameTextureSection translate(LiquidTile tile, AtlasEntry atlas, int sheetIndex, int animTime, Level level, int tileX, int tileY, int spriteX, int spriteY, boolean useSub, int subSpriteX, int subSpriteY) {
        GameTextureSection baseSection = tile.getNewSplattingSection(sheetIndex);
        int frame = tile.getNewSplattingFrame(baseSection, level, animTime);
        GameTextureSection vanilla = tile.getNewSplattingTexture(baseSection, frame, level, tileX, tileY).sprite(spriteX, spriteY, 32);
        if (useSub) {
            vanilla = vanilla.sprite(subSpriteX, subSpriteY, 16);
        }
        int offsetY = atlas.offsetYOf(sheetIndex);
        if (offsetY < 0) {
            return null;
        }
        int relativeX = vanilla.getStartX() - baseSection.getStartX();
        int relativeY = vanilla.getStartY() - baseSection.getStartY();
        int width = vanilla.getWidth();
        int height = vanilla.getHeight();
        return new GameTextureSection(atlas.texture, relativeX, relativeX + width, offsetY + relativeY, offsetY + relativeY + height);
    }

    private static SharedTextureDrawOptions getExtraOptions(LevelTileLiquidDrawOptions liquidList, Level level, int tileX, int tileY, AtlasEntry atlas) {
        int regionX = level.regionManager.getRegionCoordByTile(tileX);
        int regionY = level.regionManager.getRegionCoordByTile(tileY);
        String key = regionX + "," + regionY + "@" + atlas.id;
        Map<String, ExtraOptions> perList;
        synchronized (extras) {
            perList = extras.get(liquidList);
            if (perList == null) {
                perList = new HashMap<>();
                extras.put(liquidList, perList);
            }
        }
        synchronized (perList) {
            ExtraOptions existing = perList.get(key);
            if (existing != null) {
                return existing.options;
            }
            Region region;
            synchronized (level.entityManager.lock) {
                region = level.regionManager.getRegion(regionX, regionY, false);
            }
            if (region == null) {
                return null;
            }
            SharedTextureDrawOptions options = new SharedTextureDrawOptions(atlas.texture);
            GameTexture smoothTexture = region.liquidData.getSmoothTexture();
            if (smoothTexture != null) {
                options.addShaderBind(1, smoothTexture);
            }
            GameTexture nearestTexture = region.liquidData.getNearestTexture();
            if (nearestTexture != null) {
                options.addShaderBind(2, nearestTexture);
            }
            perList.put(key, new ExtraOptions(atlas.id, options));
            return options;
        }
    }

    private static Color[] resolveColors(LiquidTile tile, Level level, int tileX, int tileY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        String tileStringID = tile.getStringID();
        GameTile current = level.getTile(tileX, tileY);
        if (current == tile) {
            return TileColorStore.get(worldKey, levelStringID, tileStringID, TileRecolorSupport.TILE_LAYER_ID, tileX, tileY);
        }
        for (int i = 0; i < NEIGHBOR_DX.length; ++i) {
            int neighborX = tileX + NEIGHBOR_DX[i];
            int neighborY = tileY + NEIGHBOR_DY[i];
            if (level.getTile(neighborX, neighborY) != tile) {
                continue;
            }
            Color[] colors = TileColorStore.get(worldKey, levelStringID, tileStringID, TileRecolorSupport.TILE_LAYER_ID, neighborX, neighborY);
            if (colors != null) {
                return colors;
            }
        }
        return null;
    }

    private static AtlasEntry getAtlas(LiquidTile tile, Level level, LiquidTile.TextureIndexes indexes, Color[] colors) {
        String key = tile.getStringID() + "|" + indexes.freshShallow + "," + indexes.freshDeep + "," + indexes.saltShallow + "," + indexes.saltDeep + "|" + colorsKey(colors);
        AtlasEntry cached = atlasCache.get(key);
        if (cached != null) {
            return cached;
        }
        if (failedKeys.contains(key)) {
            return null;
        }
        synchronized (buildLock) {
            cached = atlasCache.get(key);
            if (cached != null) {
                return cached;
            }
            if (atlasCache.size() >= MAX_ATLASES) {
                failedKeys.add(key);
                System.out.println("ColorMenu debug: liquid atlas limit of " + MAX_ATLASES + " reached, " + key + " stays vanilla");
                System.out.flush();
                return null;
            }
            AtlasEntry built = buildAtlas(tile, level, indexes, colors, key);
            if (built == null) {
                failedKeys.add(key);
                return null;
            }
            atlasCache.put(key, built);
            return built;
        }
    }

    private static AtlasEntry buildAtlas(LiquidTile tile, Level level, LiquidTile.TextureIndexes indexes, Color[] colors, String key) {
        int[] requested = {indexes.freshShallow, indexes.freshDeep, indexes.saltShallow, indexes.saltDeep};
        List<Integer> distinct = new ArrayList<>();
        for (int sheetIndex : requested) {
            if (!distinct.contains(sheetIndex)) {
                distinct.add(sheetIndex);
            }
        }
        int[] sheetIndexes = new int[distinct.size()];
        int[] offsets = new int[distinct.size()];
        GameTexture[] sheets = new GameTexture[distinct.size()];
        int atlasWidth = 0;
        int atlasHeight = 0;
        for (int i = 0; i < sheets.length; ++i) {
            int sheetIndex = distinct.get(i);
            GameTextureSection vanillaSection = tile.getNewSplattingSection(sheetIndex);
            if (vanillaSection == null) {
                System.out.println("ColorMenu debug: liquid sheet " + sheetIndex + " of " + tile.getStringID() + " has no vanilla section");
                System.out.flush();
                return null;
            }
            GameTexture recolored = recoloredSheet(tile, sheetIndex, level, colors);
            if (recolored == null) {
                return null;
            }
            if (recolored.getWidth() != vanillaSection.getWidth() || recolored.getHeight() != vanillaSection.getHeight()) {
                System.out.println("ColorMenu debug: liquid sheet " + sheetIndex + " of " + tile.getStringID() + " size mismatch, raw " + recolored.getWidth() + "x" + recolored.getHeight() + " vanilla " + vanillaSection.getWidth() + "x" + vanillaSection.getHeight());
                System.out.flush();
                return null;
            }
            sheetIndexes[i] = sheetIndex;
            sheets[i] = recolored;
            offsets[i] = atlasHeight;
            atlasHeight += recolored.getHeight();
            atlasWidth = Math.max(atlasWidth, recolored.getWidth());
        }
        if (atlasWidth > MAX_ATLAS_SIZE || atlasHeight > MAX_ATLAS_SIZE) {
            System.out.println("ColorMenu debug: liquid atlas for " + key + " would be " + atlasWidth + "x" + atlasHeight + ", staying vanilla");
            System.out.flush();
            return null;
        }
        GameTexture atlas = new GameTexture("colormenu liquid atlas " + key, atlasWidth, atlasHeight);
        GameTexture.BlendQuality quality = getVanillaBlendQuality();
        if (quality != null) {
            atlas.setBlendQuality(quality);
        }
        for (int i = 0; i < sheets.length; ++i) {
            atlas.copy(sheets[i], 0, offsets[i], 0, 0, sheets[i].getWidth(), sheets[i].getHeight());
        }
        System.out.println("ColorMenu debug: built liquid atlas " + key + " size=" + atlasWidth + "x" + atlasHeight);
        System.out.flush();
        return new AtlasEntry(nextAtlasId++, atlas, sheetIndexes, offsets);
    }

    private static GameTexture recoloredSheet(LiquidTile tile, int sheetIndex, Level level, Color[] colors) {
        String sheetKey = sheetKey(tile, sheetIndex);
        if (!ensureSheet(tile, sheetIndex, sheetKey)) {
            return null;
        }
        TextureSnapshot snapshot = RecoloredTextureCache.getSnapshot(sheetKey);
        TextureColorRegions regions = RecoloredTextureCache.getRegions(sheetKey);
        LiquidSheetRecolorer.RegionStats stats = getReferenceStats(referenceKey(tile));
        if (snapshot == null || regions == null || stats == null) {
            return null;
        }
        return LiquidSheetRecolorer.recolor(snapshot, regions, stats, colors, sheetKey + " " + colorsKey(colors));
    }

    private static LiquidSheetRecolorer.RegionStats getReferenceStats(String referenceKey) {
        LiquidSheetRecolorer.RegionStats stats = referenceStats.get(referenceKey);
        if (stats != null) {
            return stats;
        }
        TextureSnapshot snapshot = RecoloredTextureCache.getSnapshot(referenceKey);
        TextureColorRegions regions = RecoloredTextureCache.getRegions(referenceKey);
        if (snapshot == null || regions == null) {
            return null;
        }
        stats = LiquidSheetRecolorer.computeStats(snapshot, regions);
        referenceStats.put(referenceKey, stats);
        return stats;
    }

    private static boolean ensureSheet(LiquidTile tile, int sheetIndex, String sheetKey) {
        if (RecoloredTextureCache.getSnapshot(sheetKey) != null) {
            return true;
        }
        if (failedKeys.contains(sheetKey)) {
            return false;
        }
        String referenceKey = referenceKey(tile);
        if (!ensureReference(tile, referenceKey)) {
            failedKeys.add(sheetKey);
            return false;
        }
        GameTexture raw = loadRawSheet(tile, sheetIndex);
        if (raw == null) {
            failedKeys.add(sheetKey);
            return false;
        }
        TextureSnapshot referenceSnapshot = RecoloredTextureCache.getSnapshot(referenceKey);
        TextureColorRegions referenceRegions = RecoloredTextureCache.getRegions(referenceKey);
        if (referenceSnapshot == null || referenceRegions == null) {
            failedKeys.add(sheetKey);
            return false;
        }
        TextureSnapshot snapshot = TextureSnapshot.captureFromIndependent(raw);
        RecoloredTextureCache.registerOriginal(sheetKey, raw);
        RecoloredTextureCache.registerSnapshot(sheetKey, snapshot);
        RecoloredTextureCache.overrideRegions(sheetKey, TextureRegionMatcher.match(snapshot, referenceSnapshot, referenceRegions, QUANTIZE_SHIFT));
        return true;
    }

    private static boolean ensureReference(LiquidTile tile, String referenceKey) {
        if (RecoloredTextureCache.getSnapshot(referenceKey) != null) {
            return true;
        }
        GameTexture rawFirst = loadRawSheet(tile, 0);
        if (rawFirst == null) {
            return false;
        }
        int width = Math.min(REFERENCE_FRAME_WIDTH, rawFirst.getWidth());
        GameTexture reference = new GameTexture(referenceKey, width, rawFirst.getHeight());
        reference.copy(rawFirst, 0, 0, 0, 0, width, rawFirst.getHeight());
        RecoloredTextureCache.registerOriginal(referenceKey, reference);
        RecoloredTextureCache.registerSnapshot(referenceKey, TextureSnapshot.captureFromIndependent(reference));
        return true;
    }

    private static GameTexture loadRawSheet(LiquidTile tile, int sheetIndex) {
        String[] names = getSplatTextureNames(tile);
        if (names == null || sheetIndex < 0 || sheetIndex >= names.length) {
            return null;
        }
        GameTexture raw = TextureSnapshot.loadIndependentCopy("tiles/" + names[sheetIndex] + "_splat.png");
        if (raw == null) {
            System.out.println("ColorMenu debug: liquid sheet tiles/" + names[sheetIndex] + "_splat.png could not be loaded");
            System.out.flush();
        }
        return raw;
    }

    private static String[] getSplatTextureNames(LiquidTile tile) {
        Field field = splatNamesFieldCache.computeIfAbsent(LiquidTile.class, c -> {
            try {
                Field found = c.getDeclaredField("splatTextureNames");
                found.setAccessible(true);
                return found;
            } catch (NoSuchFieldException e) {
                return null;
            }
        });
        if (field == null) {
            return null;
        }
        try {
            return (String[]) field.get(tile);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static GameTexture.BlendQuality getVanillaBlendQuality() {
        if (vanillaBlendQualityResolved) {
            return vanillaBlendQuality;
        }
        try {
            Field field = GameTexture.class.getDeclaredField("blendQuality");
            field.setAccessible(true);
            GameTexture atlas = GameTile.generatedTileTexture;
            if (atlas != null) {
                vanillaBlendQuality = (GameTexture.BlendQuality) field.get(atlas);
                vanillaBlendQualityResolved = true;
            }
        } catch (ReflectiveOperationException e) {
            vanillaBlendQualityResolved = true;
        }
        return vanillaBlendQuality;
    }

    private static String sheetKey(LiquidTile tile, int sheetIndex) {
        return tile.getStringID() + "#liquidsheet" + sheetIndex;
    }

    private static String referenceKey(LiquidTile tile) {
        return tile.getStringID() + "#liquidref";
    }

    private static String colorsKey(Color[] colors) {
        StringBuilder builder = new StringBuilder();
        for (Color color : colors) {
            builder.append(color == null ? "n" : Integer.toString(color.getRGB())).append('.');
        }
        return builder.toString();
    }

    private static void reportOnce(String what, Exception e) {
        String key = "error:" + what + ":" + e.getClass().getName();
        if (failedKeys.add(key)) {
            System.out.println("ColorMenu debug: LiquidRecolorSupport " + what + " failed: " + e);
            e.printStackTrace(System.out);
            System.out.flush();
        }
    }
}
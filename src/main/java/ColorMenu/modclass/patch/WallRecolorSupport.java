package ColorMenu.modclass.patch;

import java.awt.Color;
import java.awt.Point;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.engine.gameLoop.tickManager.Performance;
import necesse.engine.gameLoop.tickManager.PerformanceTimerManager;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawOptions.texture.SharedTextureDrawOptions;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.WallObject;
import necesse.level.maps.Level;
import necesse.level.maps.multiTile.MultiTile;

public class WallRecolorSupport {

    private static final Map<String, GameTexture> combinedTextureCache = new ConcurrentHashMap<>();
    private static final Map<WallObject, ReentrantLock> wallLocks = new ConcurrentHashMap<>();

    public static boolean isWallObject(GameObject object) {
        return object instanceof WallObject && object.getID() != 0;
    }

    public static boolean hasPendingColor(GameObject object, Level level, int layerID, int tileX, int tileY) {
        if (!(object instanceof WallObject) || object.getID() == 0) {
            return false;
        }
        return resolveColors((WallObject) object, level, layerID, tileX, tileY) != null;
    }

    public static void lockWall(WallObject wallObject) {
        getLock(wallObject).lock();
    }

    public static void unlockWall(WallObject wallObject) {
        getLock(wallObject).unlock();
    }

    private static ReentrantLock getLock(WallObject wallObject) {
        return wallLocks.computeIfAbsent(wallObject, key -> new ReentrantLock());
    }

    public static void addColoredOverlay(WallObject wallObject, Level level, int tileX, int tileY, TickManager tickManager, GameCamera camera, PlayerMob perspective, List<LevelSortedDrawable> list) {
        if (wallObject.getID() == 0) {
            return;
        }
        Color[] regionColors = resolveColors(wallObject, level, 0, tileX, tileY);
        if (regionColors == null) {
            return;
        }
        CombinedWallTexture combined = buildCombinedTexture(wallObject, regionColors, level, tileX, tileY);
        if (combined == null) {
            return;
        }
        GameTextureSection originalWallTexture = wallObject.wallTexture;
        GameTextureSection originalOutlineTexture = wallObject.outlineTexture;
        final SharedTextureDrawOptions options;
        wallObject.wallTexture = combined.wallSection;
        wallObject.outlineTexture = combined.outlineSection;
        try {
            options = new SharedTextureDrawOptions(combined.texture).addObjectDamageOverlay(wallObject, level, tileX, tileY);
            wallObject.addWallDrawOptions(options, level, tileX, tileY, null, tickManager, camera, perspective);
        } finally {
            wallObject.wallTexture = originalWallTexture;
            wallObject.outlineTexture = originalOutlineTexture;
        }
        list.add(new LevelSortedDrawable(wallObject, tileX, tileY) {
            @Override
            public int getSortY() {
                return 21;
            }

            @Override
            public void draw(TickManager tickManager) {
                Performance.record((PerformanceTimerManager) tickManager, "wallDraw", () -> options.draw());
            }
        });
    }

    public static GameTexture getRecoloredWallComponent(WallObject wallObject, Color[] regionColors, Level level, int tileX, int tileY) {
        String baseKey = wallObject.getStringID();
        ensureOriginal(baseKey, () -> loadIndependentWallTexture(wallObject.textureName));
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(baseKey, worldKey, levelStringID, tileX, tileY);
        return RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
    }

    public static GameTexture getRecoloredOutlineComponent(WallObject wallObject, Color[] regionColors, Level level, int tileX, int tileY) {
        if (wallObject.outlineTextureName == null) {
            return null;
        }
        String baseKey = wallObject.outlineTextureName + "#outline";
        ensureOriginal(baseKey, () -> loadIndependentOutlineTexture(wallObject.outlineTextureName));
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(baseKey, worldKey, levelStringID, tileX, tileY);
        return RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
    }

    public static GameTexture getVanillaWallTexture(WallObject wallObject) {
        return ensureOriginal(wallObject.getStringID(), () -> loadIndependentWallTexture(wallObject.textureName));
    }

    public static GameTexture getVanillaOutlineTexture(WallObject wallObject) {
        if (wallObject.outlineTextureName == null) {
            return null;
        }
        return ensureOriginal(wallObject.outlineTextureName + "#outline", () -> loadIndependentOutlineTexture(wallObject.outlineTextureName));
    }

    private static CombinedWallTexture buildCombinedTexture(WallObject wallObject, Color[] regionColors, Level level, int tileX, int tileY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;

        String baseWallKey = wallObject.getStringID();
        ensureOriginal(baseWallKey, () -> loadIndependentWallTexture(wallObject.textureName));
        String resolvedWallKey = RegionOverrideResolver.resolveSourceKey(baseWallKey, worldKey, levelStringID, tileX, tileY);
        GameTexture recoloredWall = RecoloredTextureCache.getRecolored(resolvedWallKey, level.getIdentifierHashCode(), regionColors);
        if (recoloredWall == null) {
            return null;
        }

        String resolvedOutlineKey = null;
        GameTexture recoloredOutline = null;
        if (wallObject.outlineTexture != null && wallObject.outlineTextureName != null) {
            String baseOutlineKey = wallObject.outlineTextureName + "#outline";
            ensureOriginal(baseOutlineKey, () -> loadIndependentOutlineTexture(wallObject.outlineTextureName));
            resolvedOutlineKey = RegionOverrideResolver.resolveSourceKey(baseOutlineKey, worldKey, levelStringID, tileX, tileY);
            recoloredOutline = RecoloredTextureCache.getRecolored(resolvedOutlineKey, level.getIdentifierHashCode(), regionColors);
        }

        int wallGeneration = RecoloredTextureCache.getRegionGeneration(resolvedWallKey);
        int outlineGeneration = resolvedOutlineKey == null ? 0 : RecoloredTextureCache.getRegionGeneration(resolvedOutlineKey);
        String combinedKey = resolvedWallKey + "#combined" + colorSignature(regionColors) + "#outline=" + (resolvedOutlineKey == null ? "none" : resolvedOutlineKey)
                + "#gen=" + wallGeneration + "-" + outlineGeneration + "." + level.getIdentifierHashCode();
        GameTexture combined = combinedTextureCache.get(combinedKey);
        if (combined == null) {
            int outlineWidth = recoloredOutline == null ? 0 : recoloredOutline.getWidth();
            int outlineHeight = recoloredOutline == null ? 0 : recoloredOutline.getHeight();
            int width = recoloredWall.getWidth() + outlineWidth;
            int height = Math.max(recoloredWall.getHeight(), outlineHeight);
            combined = new GameTexture(combinedKey, width, height);
            combined.copy(recoloredWall, 0, 0, 0, 0, recoloredWall.getWidth(), recoloredWall.getHeight());
            if (recoloredOutline != null) {
                combined.copy(recoloredOutline, recoloredWall.getWidth(), 0, 0, 0, recoloredOutline.getWidth(), recoloredOutline.getHeight());
            }
            combinedTextureCache.put(combinedKey, combined);
        }
        GameTextureSection wallSection = new GameTextureSection(combined, 0, recoloredWall.getWidth(), 0, recoloredWall.getHeight());
        GameTextureSection outlineSection = recoloredOutline == null ? null : new GameTextureSection(combined, recoloredWall.getWidth(), recoloredWall.getWidth() + recoloredOutline.getWidth(), 0, recoloredOutline.getHeight());
        return new CombinedWallTexture(combined, wallSection, outlineSection);
    }

    private static GameTexture ensureOriginal(String cacheKey, Supplier<GameTexture> originalLoader) {
        GameTexture original = RecoloredTextureCache.getOriginal(cacheKey);
        if (original == null) {
            original = originalLoader.get();
            if (original == null) {
                return null;
            }
            RecoloredTextureCache.registerOriginal(cacheKey, original);
            RecoloredTextureCache.registerSnapshot(cacheKey, TextureSnapshot.captureFromIndependent(original));
        }
        return original;
    }

    private static String colorSignature(Color[] regionColors) {
        StringBuilder builder = new StringBuilder();
        for (Color color : regionColors) {
            builder.append('.');
            builder.append(color == null ? "n" : Integer.toString(color.getRGB()));
        }
        return builder.toString();
    }

    private static Color[] resolveColors(WallObject wallObject, Level level, int layerID, int tileX, int tileY) {
        int rotation = level.getObjectRotation(layerID, tileX, tileY);
        MultiTile multiTile = wallObject.getMultiTile(rotation);
        Optional<Point> masterPos = multiTile.getMasterTilePos(tileX, tileY);
        int masterTileX = masterPos.isPresent() ? masterPos.get().x : tileX;
        int masterTileY = masterPos.isPresent() ? masterPos.get().y : tileY;
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        return TileColorStore.get(worldKey, levelStringID, wallObject.getStringID(), layerID, masterTileX, masterTileY);
    }

    private static GameTexture loadIndependentWallTexture(String textureName) {
        GameTexture shortVariant = TextureSnapshot.loadIndependentCopy("objects/" + textureName + "_short.png");
        if (shortVariant != null) {
            return shortVariant;
        }
        return TextureSnapshot.loadIndependentCopy("objects/" + textureName + ".png");
    }

    private static GameTexture loadIndependentOutlineTexture(String outlineTextureName) {
        GameTexture shortVariant = TextureSnapshot.loadIndependentCopy("objects/" + outlineTextureName + "_short.png");
        if (shortVariant != null) {
            return shortVariant;
        }
        return TextureSnapshot.loadIndependentCopy("objects/" + outlineTextureName + ".png");
    }

    private static class CombinedWallTexture {
        private final GameTexture texture;
        private final GameTextureSection wallSection;
        private final GameTextureSection outlineSection;

        private CombinedWallTexture(GameTexture texture, GameTextureSection wallSection, GameTextureSection outlineSection) {
            this.texture = texture;
            this.wallSection = wallSection;
            this.outlineSection = outlineSection;
        }
    }
}
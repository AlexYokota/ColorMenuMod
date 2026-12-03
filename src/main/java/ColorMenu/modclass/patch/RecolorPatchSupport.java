package ColorMenu.modclass.patch;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.ObjectColorAliases;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.recolor.TextureRegionMatcher;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.engine.registries.ObjectRegistry;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;

public class RecolorPatchSupport {

    private static final Set<Class<?>> registeredClasses = new LinkedHashSet<>();
    private static final Map<String, Integer> frameRegionGeneration = new ConcurrentHashMap<>();

    public static void registerClass(Class<?> objectClass) {
        registeredClasses.add(objectClass);
    }

    public static void registerClassByName(String className) {
        try {
            registeredClasses.add(Class.forName(className));
        } catch (ClassNotFoundException e) {
            System.out.println("ColorMenu debug: registerClassByName failed for " + className + ": " + e);
            System.out.flush();
        }
    }

    public static boolean isRegistered(GameObject object) {
        for (Class<?> registeredClass : registeredClasses) {
            if (registeredClass.isAssignableFrom(object.getClass())) {
                return true;
            }
        }
        return false;
    }

    public static GameObject resolveTextureOwner(GameObject object) {
        if (object == null || object.getID() == 0) {
            return null;
        }
        if (isRegistered(object)) {
            return object;
        }
        String ownStringID = object.getStringID();
        String canonicalStringID = ObjectColorAliases.canonical(ownStringID);
        if (canonicalStringID == null || canonicalStringID.equals(ownStringID)) {
            return null;
        }
        if (!GenericRecolorSupport.getAllTextureFields(object.getClass()).isEmpty()) {
            return null;
        }
        GameObject master = ObjectRegistry.getObject(canonicalStringID);
        return master != null && master.getID() != 0 && isRegistered(master) ? master : null;
    }

    public static boolean isRecolorable(GameObject object) {
        return isRegistered(object) || resolveTextureOwner(object) != null || WallRecolorSupport.isWallObject(object) || DoorRecolorSupport.isWallDoor(object) || CarpetRecolorSupport.isModularCarpet(object) || FruitBushRecolorSupport.isFruitBush(object) || PlantRecolorSupport.isPlant(object);
    }

    public static void captureSnapshot(String sourceKey, GameTexture texture) {
        if (texture == null) {
            return;
        }
        RecoloredTextureCache.registerSnapshot(sourceKey, TextureSnapshot.captureSafely(texture));
    }

    public static void warmCroppedSnapshots() {
        long startTime = System.nanoTime();
        int captured = 0;
        int scanned = 0;
        for (GameObject object : ObjectRegistry.getObjects()) {
            if (!isRegistered(object)) {
                continue;
            }
            for (Field field : GenericRecolorSupport.getAllTextureFields(object.getClass())) {
                GameTexture texture = GenericRecolorSupport.readTextureField(object, field);
                if (texture == null) {
                    continue;
                }
                ++scanned;
                String key = GenericRecolorSupport.sourceKeyForField(object, field);
                if (RecoloredTextureCache.getOriginal(key) == null) {
                    RecoloredTextureCache.registerOriginal(key, texture);
                    RecoloredTextureCache.registerSnapshot(key, TextureSnapshot.captureSafely(texture));
                    ++captured;
                }
                if (!GenericRecolorSupport.isWrapperField(field)) {
                    continue;
                }
                GameTexture[] frames = GenericRecolorSupport.getFrames(object, field);
                if (frames == null) {
                    continue;
                }
                for (int i = 1; i < frames.length; ++i) {
                    if (frames[i] == null) {
                        continue;
                    }
                    String frameKey = key + "#f" + i;
                    if (RecoloredTextureCache.getOriginal(frameKey) != null) {
                        continue;
                    }
                    RecoloredTextureCache.registerOriginal(frameKey, frames[i]);
                    RecoloredTextureCache.registerSnapshot(frameKey, TextureSnapshot.captureSafely(frames[i]));
                    ++captured;
                }
            }
        }
        long elapsedMs = (System.nanoTime() - startTime) / 1_000_000L;
        System.out.println("ColorMenu debug: eagerly captured " + captured + "/" + scanned
                + " registered object texture snapshots in " + elapsedMs + "ms");
        System.out.flush();
    }

    public static GameTexture getDrawTexture(GameObject object, String sourceKey, GameTexture baseTexture, Level level, int layerID, int tileX, int tileY) {
        if (baseTexture == null || !RecolorPatchSupport.isRegistered(object)) {
            return baseTexture;
        }
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        Color[] regionColors = TileColorStore.get(worldKey, levelStringID, object.getStringID(), layerID, tileX, tileY);
        if (regionColors == null) {
            return baseTexture;
        }
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(sourceKey, worldKey, levelStringID, tileX, tileY);
        GameTexture recolored = RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
        return recolored != null ? recolored : baseTexture;
    }

    public static GameTexture getDrawTextureForFrame(GameObject object, String fieldKey, int frameIndex, GameTexture frameTexture, Level level, int layerID, int tileX, int tileY) {
        if (frameTexture == null || !RecolorPatchSupport.isRegistered(object)) {
            return frameTexture;
        }
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        Color[] regionColors = TileColorStore.get(worldKey, levelStringID, object.getStringID(), layerID, tileX, tileY);
        if (regionColors == null) {
            return frameTexture;
        }
        String plainFrameKey = fieldKey + "#f" + frameIndex;
        ensureFrameCaptured(plainFrameKey, frameTexture);
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(fieldKey, worldKey, levelStringID, tileX, tileY);
        String frameKey = resolvedKey + "#f" + frameIndex;
        if (!frameKey.equals(plainFrameKey)) {
            adoptCapturedFrame(frameKey, plainFrameKey, frameTexture);
        }
        syncFrameRegions(resolvedKey, frameKey);
        GameTexture recolored = RecoloredTextureCache.getRecolored(frameKey, level.getIdentifierHashCode(), regionColors);
        return recolored != null ? recolored : frameTexture;
    }

    private static void ensureFrameCaptured(String plainFrameKey, GameTexture frameTexture) {
        if (RecoloredTextureCache.getOriginal(plainFrameKey) == null) {
            RecoloredTextureCache.registerOriginal(plainFrameKey, frameTexture);
            RecoloredTextureCache.registerSnapshot(plainFrameKey, TextureSnapshot.captureSafely(frameTexture));
        }
    }

    private static void adoptCapturedFrame(String frameKey, String plainFrameKey, GameTexture frameTexture) {
        if (RecoloredTextureCache.getSnapshot(frameKey) != null) {
            return;
        }
        RecoloredTextureCache.registerOriginal(frameKey, frameTexture);
        RecoloredTextureCache.registerSnapshot(frameKey, RecoloredTextureCache.getSnapshot(plainFrameKey));
    }

    private static void syncFrameRegions(String resolvedKey, String frameKey) {
        int currentGeneration = RecoloredTextureCache.getRegionGeneration(resolvedKey);
        Integer synced = frameRegionGeneration.get(frameKey);
        if (synced != null && synced == currentGeneration) {
            return;
        }
        TextureColorRegions baseRegions = RecoloredTextureCache.getRegions(resolvedKey);
        TextureSnapshot baseSnapshot = RecoloredTextureCache.getSnapshot(resolvedKey);
        TextureSnapshot frameSnapshot = RecoloredTextureCache.getSnapshot(frameKey);
        if (baseRegions == null || baseSnapshot == null || frameSnapshot == null) {
            frameRegionGeneration.put(frameKey, currentGeneration);
            return;
        }
        if (baseRegions.getWidth() == frameSnapshot.getWidth() && baseRegions.getHeight() == frameSnapshot.getHeight()) {
            RecoloredTextureCache.overrideRegions(frameKey, baseRegions);
        } else {
            RecoloredTextureCache.overrideRegions(frameKey, TextureRegionMatcher.match(frameSnapshot, baseSnapshot, baseRegions));
        }
        frameRegionGeneration.put(frameKey, currentGeneration);
    }
}
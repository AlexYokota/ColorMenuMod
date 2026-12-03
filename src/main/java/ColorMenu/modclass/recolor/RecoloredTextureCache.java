package ColorMenu.modclass.recolor;

import java.awt.Color;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import necesse.gfx.gameTexture.GameTexture;

public class RecoloredTextureCache {
    private static final Map<String, GameTexture> cache = new ConcurrentHashMap<>();
    private static final Map<String, TextureSnapshot> snapshots = new ConcurrentHashMap<>();
    private static final Map<String, TextureColorRegions> regionCache = new ConcurrentHashMap<>();
    private static final Map<String, GameTexture> originals = new ConcurrentHashMap<>();
    private static final Map<String, Integer> regionGeneration = new ConcurrentHashMap<>();

    public static void registerOriginal(String sourceKey, GameTexture original) {
        originals.putIfAbsent(sourceKey, original);
    }

    public static GameTexture getOriginal(String sourceKey) {
        return originals.get(sourceKey);
    }

    public static void registerSnapshot(String sourceKey, TextureSnapshot snapshot) {
        snapshots.putIfAbsent(sourceKey, snapshot);
    }

    public static TextureSnapshot getSnapshot(String sourceKey) {
        return snapshots.get(sourceKey);
    }

    public static TextureColorRegions getRegions(String sourceKey) {
        return RecoloredTextureCache.resolveRegions(sourceKey);
    }

    public static int getRegionGeneration(String sourceKey) {
        return regionGeneration.getOrDefault(sourceKey, 0);
    }

    public static void overrideRegions(String sourceKey, TextureColorRegions regions) {
        regionCache.put(sourceKey, regions);
        bumpGeneration(sourceKey);
        purgeRecoloredCache(sourceKey);
    }

    public static boolean resetToDefaultRegions(String sourceKey) {
        TextureSnapshot snapshot = snapshots.get(sourceKey);
        if (snapshot == null) {
            return false;
        }
        regionCache.put(sourceKey, TextureColorRegions.analyze(snapshot));
        bumpGeneration(sourceKey);
        purgeRecoloredCache(sourceKey);
        return true;
    }

    public static void forgetInstance(String sourceKey) {
        snapshots.remove(sourceKey);
        regionCache.remove(sourceKey);
        originals.remove(sourceKey);
        regionGeneration.remove(sourceKey);
        purgeRecoloredCache(sourceKey);
    }

    private static void bumpGeneration(String sourceKey) {
        regionGeneration.merge(sourceKey, 1, Integer::sum);
    }

    private static void purgeRecoloredCache(String sourceKey) {
        String prefix = sourceKey + ".";
        cache.keySet().removeIf(key -> key.startsWith(prefix));
    }

    private static TextureColorRegions resolveRegions(String sourceKey) {
        return regionCache.computeIfAbsent(sourceKey, key -> {
            TextureSnapshot snapshot = snapshots.get(key);
            return snapshot == null ? null : TextureColorRegions.analyze(snapshot);
        });
    }

    public static GameTexture getRecolored(String sourceKey, int worldKey, Color[] regionColors) {
        TextureSnapshot snapshot = snapshots.get(sourceKey);
        if (snapshot == null) {
            return null;
        }
        String key = RecoloredTextureCache.buildKey(sourceKey, regionColors) + "." + worldKey;
        GameTexture cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        TextureColorRegions regions = RecoloredTextureCache.resolveRegions(sourceKey);
        GameTexture recolored = TextureRecolorer.recolor(snapshot, regions, regionColors, sourceKey + " " + key);
        cache.put(key, recolored);
        return recolored;
    }

    private static String buildKey(String sourceKey, Color[] regionColors) {
        StringBuilder builder = new StringBuilder();
        builder.append(sourceKey);
        for (Color color : regionColors) {
            builder.append(".");
            builder.append(color == null ? "n" : Integer.toString(color.getRGB()));
        }
        return builder.toString();
    }
}
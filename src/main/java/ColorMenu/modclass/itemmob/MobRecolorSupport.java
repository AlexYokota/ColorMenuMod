package ColorMenu.modclass.itemmob;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.RegionVariantStore;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionMapCodec;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.recolor.TextureRegionMatcher;
import ColorMenu.modclass.recolor.TextureSnapshot;
import ColorMenu.modclass.sync.MobRecolorClientCache;
import necesse.engine.registries.MobRegistry;
import necesse.entity.mobs.Mob;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.maps.Level;

public class MobRecolorSupport {

    private static final Map<String, Field> mobFieldCache = new ConcurrentHashMap<>();
    private static final Map<String, List<Field>> companionFieldCache = new ConcurrentHashMap<>();

    public static Object[] swapIn(Mob mob, Level level, MobRecolorClientCache.Assignment assignment) {
        String mobStringID = MobRegistry.getMobStringID(mob.getID());
        if (mobStringID == null) {
            return null;
        }
        Field primaryField = resolveTexturesField(mobStringID, level);
        if (primaryField == null) {
            return null;
        }
        List<Field> companionFields = resolveCompanionFields(mobStringID, level);
        GameTexture primaryRecolored = resolveDisplayTexture(mobStringID, level, assignment.colors, assignment.variantName);
        if (primaryRecolored == null) {
            return null;
        }
        List<Field> swappedFields = new ArrayList<>();
        List<GameTexture> originals = new ArrayList<>();
        try {
            GameTexture primaryOriginal = (GameTexture) primaryField.get(null);
            List<GameTexture> companionOriginals = new ArrayList<>();
            List<GameTexture> companionRecolored = new ArrayList<>();
            for (Field companionField : companionFields) {
                GameTexture companionOriginal = (GameTexture) companionField.get(null);
                GameTexture recolored = resolveCompanionDisplayTexture(mobStringID, level, companionField.getName(), companionOriginal, assignment.colors, assignment.variantName);
                companionOriginals.add(companionOriginal);
                companionRecolored.add(recolored);
            }
            primaryField.set(null, primaryRecolored);
            swappedFields.add(primaryField);
            originals.add(primaryOriginal);
            for (int i = 0; i < companionFields.size(); ++i) {
                GameTexture recolored = companionRecolored.get(i);
                if (recolored == null) {
                    continue;
                }
                Field companionField = companionFields.get(i);
                companionField.set(null, recolored);
                swappedFields.add(companionField);
                originals.add(companionOriginals.get(i));
            }
        } catch (IllegalAccessException e) {
            restoreLists(swappedFields, originals);
            return null;
        }
        return new Object[]{swappedFields, originals};
    }

    @SuppressWarnings("unchecked")
    public static void restore(Object[] swapState) {
        if (swapState == null) {
            return;
        }
        restoreLists((List<Field>) swapState[0], (List<GameTexture>) swapState[1]);
    }

    private static void restoreLists(List<Field> fields, List<GameTexture> originals) {
        for (int i = fields.size() - 1; i >= 0; --i) {
            try {
                fields.get(i).set(null, originals.get(i));
            } catch (IllegalAccessException e) {
            }
        }
    }

    public static GameTexture resolveDisplayTexture(String mobStringID, Level level, Color[] colors, String variantName) {
        GameTexture vanillaTexture = MobTextureAccess.resolveCachedPrimaryTexture(mobStringID, level);
        if (vanillaTexture == null) {
            return null;
        }
        String sourceKey = buildSourceKey(mobStringID, variantName);
        ensureSnapshotRegistered(sourceKey, vanillaTexture, variantName);
        return RecoloredTextureCache.getRecolored(sourceKey, 0, colors);
    }

    public static GameTexture resolveCompanionDisplayTexture(String mobStringID, Level level, String companionName, GameTexture companionVanilla, Color[] colors, String variantName) {
        if (companionVanilla == null) {
            return null;
        }
        GameTexture primaryVanilla = MobTextureAccess.resolveCachedPrimaryTexture(mobStringID, level);
        if (primaryVanilla == null) {
            return null;
        }
        String primaryKey = buildSourceKey(mobStringID, variantName);
        ensureSnapshotRegistered(primaryKey, primaryVanilla, variantName);
        String companionKey = primaryKey + "#companion#" + companionName;
        ensureCompanionRegistered(companionKey, primaryKey, companionVanilla);
        return RecoloredTextureCache.getRecolored(companionKey, 0, colors);
    }

    public static Field resolveTexturesField(String mobStringID, Level level) {
        Field cached = mobFieldCache.get(mobStringID);
        if (cached != null) {
            return cached;
        }
        GameTexture vanillaTexture = MobTextureAccess.resolveCachedPrimaryTexture(mobStringID, level);
        if (vanillaTexture == null) {
            return null;
        }
        Field field = MobTextureAccess.findTexturesField(vanillaTexture);
        if (field != null) {
            mobFieldCache.put(mobStringID, field);
        }
        return field;
    }

    public static List<Field> resolveCompanionFields(String mobStringID, Level level) {
        List<Field> cached = companionFieldCache.get(mobStringID);
        if (cached != null) {
            return cached;
        }
        List<GameTexture> companions = MobTextureAccess.resolveCachedCompanionTextures(mobStringID, level);
        List<Field> fields = new ArrayList<>();
        for (GameTexture companion : companions) {
            Field field = MobTextureAccess.findTexturesField(companion);
            if (field != null) {
                fields.add(field);
            }
        }
        if (!companions.isEmpty() || mobFieldCache.containsKey(mobStringID)) {
            companionFieldCache.put(mobStringID, fields);
        }
        return fields;
    }

    private static String buildSourceKey(String mobStringID, String variantName) {
        if (variantName != null && RegionVariantStore.exists(variantName)) {
            return mobStringID + "#mobbody#variant=" + variantName;
        }
        return mobStringID + "#mobbody#default";
    }

    private static void ensureSnapshotRegistered(String sourceKey, GameTexture vanillaTexture, String variantName) {
        if (RecoloredTextureCache.getSnapshot(sourceKey) != null) {
            return;
        }
        RecoloredTextureCache.registerOriginal(sourceKey, vanillaTexture);
        TextureSnapshot snapshot = TextureSnapshot.captureSafely(vanillaTexture);
        RecoloredTextureCache.registerSnapshot(sourceKey, snapshot);
        if (variantName != null) {
            GameTexture encoded = RegionVariantStore.get(variantName);
            if (encoded != null) {
                TextureColorRegions decoded = RegionMapCodec.decode(encoded);
                if (decoded.getWidth() == snapshot.getWidth() && decoded.getHeight() == snapshot.getHeight()) {
                    RecoloredTextureCache.overrideRegions(sourceKey, decoded);
                }
            }
        }
    }

    private static void ensureCompanionRegistered(String companionKey, String primaryKey, GameTexture companionVanilla) {
        if (RecoloredTextureCache.getSnapshot(companionKey) != null) {
            return;
        }
        TextureSnapshot primarySnapshot = RecoloredTextureCache.getSnapshot(primaryKey);
        TextureColorRegions primaryRegions = RecoloredTextureCache.getRegions(primaryKey);
        if (primarySnapshot == null || primaryRegions == null) {
            return;
        }
        TextureSnapshot companionSnapshot = TextureSnapshot.captureSafely(companionVanilla);
        if (companionSnapshot == null) {
            return;
        }
        RecoloredTextureCache.registerOriginal(companionKey, companionVanilla);
        RecoloredTextureCache.registerSnapshot(companionKey, companionSnapshot);
        RecoloredTextureCache.overrideRegions(companionKey, TextureRegionMatcher.match(companionSnapshot, primarySnapshot, primaryRegions));
    }
}
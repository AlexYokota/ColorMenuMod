package ColorMenu.modclass.patch;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.recolor.TextureRegionMatcher;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.engine.registries.ObjectRegistry;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.gameObject.CaveWaterPlantObject;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.GrassObject;
import necesse.level.gameObject.WaterPlantObject;
import necesse.level.maps.Level;

public class WaterPlantRecolorSupport {

    private static final Map<String, Boolean> linkedUnderground = new ConcurrentHashMap<>();
    private static volatile Field texturesField;
    private static volatile Field undergroundField;

    public static boolean isWaterPlant(Object object) {
        return object instanceof WaterPlantObject || object instanceof CaveWaterPlantObject;
    }

    public static String sourceKey(GrassObject plant, String slotId) {
        return plant.getStringID() + "#waterplant" + slotId;
    }

    public static GameTexture getSlotTexture(GrassObject plant, String slotId) {
        if (slotId == null || slotId.length() < 2) {
            return null;
        }
        int index;
        try {
            index = Integer.parseInt(slotId.substring(1));
        } catch (NumberFormatException e) {
            return null;
        }
        GameTexture[] array = getArray(plant, slotId.charAt(0) == 'u');
        if (array == null || index < 0 || index >= array.length) {
            return null;
        }
        return array[index];
    }

    public static String getObservedSlotOrDefault(Level level, GrassObject plant, int tileX, int tileY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        String observed = ObservedTextureFieldRegistry.getObservedFieldName(worldKey, levelStringID, tileX, tileY, plant.getStringID());
        if (observed != null && getSlotTexture(plant, observed) != null) {
            return observed;
        }
        GameTexture[] ground = getArray(plant, false);
        if (ground == null) {
            return null;
        }
        for (int i = 0; i < ground.length; ++i) {
            if (ground[i] != null) {
                return "g" + i;
            }
        }
        return null;
    }

    public static String resolveSourceKey(Level level, GrassObject plant, int tileX, int tileY) {
        String slotId = getObservedSlotOrDefault(level, plant, tileX, tileY);
        return slotId == null ? null : sourceKey(plant, slotId);
    }

    public static void warmSnapshots() {
        int captured = 0;
        for (GameObject object : ObjectRegistry.getObjects()) {
            if (!isWaterPlant(object)) {
                continue;
            }
            GrassObject plant = (GrassObject) object;
            for (int pass = 0; pass < 2; ++pass) {
                boolean underground = pass == 1;
                GameTexture[] array = getArray(plant, underground);
                if (array == null) {
                    continue;
                }
                for (int i = 0; i < array.length; ++i) {
                    if (array[i] == null) {
                        continue;
                    }
                    String key = sourceKey(plant, (underground ? "u" : "g") + i);
                    if (RecoloredTextureCache.getOriginal(key) != null) {
                        continue;
                    }
                    RecoloredTextureCache.registerOriginal(key, array[i]);
                    RecoloredTextureCache.registerSnapshot(key, TextureSnapshot.captureSafely(array[i]));
                    ++captured;
                }
            }
        }
        System.out.println("ColorMenu debug: eagerly captured " + captured + " water plant texture slot snapshots");
        System.out.flush();
    }

    public static GameTexture resolveDrawTexture(GrassObject plant, GameTexture baseTexture, Level level, int layerID, int tileX, int tileY) {
        if (baseTexture == null) {
            return baseTexture;
        }
        String slotId = null;
        int index = indexOf(getArray(plant, false), baseTexture);
        if (index >= 0) {
            slotId = "g" + index;
        } else {
            index = indexOf(getArray(plant, true), baseTexture);
            if (index >= 0) {
                slotId = "u" + index;
            }
        }
        if (slotId == null) {
            return baseTexture;
        }
        String key = sourceKey(plant, slotId);
        if (RecoloredTextureCache.getOriginal(key) == null) {
            RecoloredTextureCache.registerOriginal(key, baseTexture);
            RecoloredTextureCache.registerSnapshot(key, TextureSnapshot.captureSafely(baseTexture));
        }
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        boolean underground = slotId.charAt(0) == 'u';
        if (!underground) {
            ObservedTextureFieldRegistry.record(worldKey, levelStringID, tileX, tileY, plant.getStringID(), slotId);
        }
        Color[] regionColors = TileColorStore.get(worldKey, levelStringID, plant.getStringID(), layerID, tileX, tileY);
        if (regionColors == null) {
            return baseTexture;
        }
        if (underground) {
            linkUnderground(plant, index, key);
        }
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(key, worldKey, levelStringID, tileX, tileY);
        GameTexture recolored = RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
        return recolored != null ? recolored : baseTexture;
    }

    private static synchronized void linkUnderground(GrassObject plant, int index, String undergroundKey) {
        if (linkedUnderground.containsKey(undergroundKey)) {
            return;
        }
        String groundKey = sourceKey(plant, "g" + index);
        TextureSnapshot undergroundSnapshot = RecoloredTextureCache.getSnapshot(undergroundKey);
        TextureSnapshot groundSnapshot = RecoloredTextureCache.getSnapshot(groundKey);
        if (undergroundSnapshot == null || groundSnapshot == null) {
            return;
        }
        TextureColorRegions groundRegions = RecoloredTextureCache.getRegions(groundKey);
        if (groundRegions == null) {
            return;
        }
        RecoloredTextureCache.overrideRegions(undergroundKey, TextureRegionMatcher.match(undergroundSnapshot, groundSnapshot, groundRegions));
        linkedUnderground.put(undergroundKey, Boolean.TRUE);
    }

    private static int indexOf(GameTexture[] array, GameTexture texture) {
        if (array == null) {
            return -1;
        }
        for (int i = 0; i < array.length; ++i) {
            if (array[i] == texture) {
                return i;
            }
        }
        return -1;
    }

    private static GameTexture[] getArray(GrassObject plant, boolean underground) {
        try {
            Field field = underground ? undergroundField : texturesField;
            if (field == null) {
                field = GrassObject.class.getDeclaredField(underground ? "underGroundTextures" : "textures");
                field.setAccessible(true);
                if (underground) {
                    undergroundField = field;
                } else {
                    texturesField = field;
                }
            }
            return (GameTexture[]) field.get(plant);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: WaterPlantRecolorSupport failed to read texture array: " + e);
            System.out.flush();
            return null;
        }
    }
}
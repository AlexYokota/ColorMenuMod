package ColorMenu.modclass.patch;

import java.awt.Color;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.engine.registries.ObjectRegistry;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.GrassObject;
import necesse.level.maps.Level;

public class PlantRecolorSupport {

    private static final Map<String, PlantInfo> infos = new ConcurrentHashMap<>();
    private static final Map<Integer, List<PlantSet>> setsBySheetHash = new ConcurrentHashMap<>();
    private static final Object buildLock = new Object();
    private static Field textureNameField;
    private static Field extraWeaveSpaceField;
    private static Field undergroundPixelsField;
    private static Field texturesField;
    private static Field undergroundTexturesField;
    private static Field blendQualityField;
    private static boolean fieldsResolved;
    private static boolean fieldsFailed;

    private static final class PlantInfo {
        final String stringID;
        final String textureName;
        final int extraWeaveSpace;
        final int undergroundPixels;
        final GameTexture[] ground;
        final GameTexture[] underground;
        boolean sheetReady;
        boolean sheetFailed;

        PlantInfo(String stringID, String textureName, int extraWeaveSpace, int undergroundPixels, GameTexture[] ground, GameTexture[] underground) {
            this.stringID = stringID;
            this.textureName = textureName;
            this.extraWeaveSpace = extraWeaveSpace;
            this.undergroundPixels = undergroundPixels;
            this.ground = ground;
            this.underground = underground;
        }

        String sheetKey() {
            return this.stringID + "#plantsheet";
        }
    }

    private static final class PlantSet {
        final PlantInfo info;
        final GameTexture sheet;
        final GameTexture[] ground;
        final GameTexture[] underground;

        PlantSet(PlantInfo info, GameTexture sheet, GameTexture[] ground, GameTexture[] underground) {
            this.info = info;
            this.sheet = sheet;
            this.ground = ground;
            this.underground = underground;
        }
    }

    public static boolean isPlant(Object object) {
        return object instanceof GrassObject;
    }

    public static String resolveSourceKey(GrassObject plant) {
        PlantInfo info = getInfo(plant);
        return info == null ? null : info.sheetKey();
    }

    public static GameTexture getEditableSheet(GrassObject plant) {
        PlantInfo info = getInfo(plant);
        if (info == null || !ensureSheet(info)) {
            return null;
        }
        return RecoloredTextureCache.getOriginal(info.sheetKey());
    }

    public static void warmSheets() {
        int ready = 0;
        for (GameObject object : ObjectRegistry.getObjects()) {
            if (!isPlant(object)) {
                continue;
            }
            PlantInfo info = getInfo((GrassObject) object);
            if (info != null && ensureSheet(info)) {
                ++ready;
            }
        }
        System.out.println("ColorMenu debug: prepared " + ready + " plant sprite sheets");
        System.out.flush();
    }

    public static GameTexture resolveDrawTexture(GrassObject plant, GameTexture baseTexture, Level level, int layerID, int tileX, int tileY) {
        if (baseTexture == null || !TileColorStore.hasAnyForObject(plant.getStringID())) {
            return baseTexture;
        }
        PlantInfo info = getInfo(plant);
        if (info == null) {
            return baseTexture;
        }
        boolean underground = false;
        int slot = indexOf(info.ground, baseTexture);
        if (slot < 0) {
            slot = indexOf(info.underground, baseTexture);
            underground = true;
        }
        if (slot < 0) {
            return baseTexture;
        }
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        Color[] regionColors = TileColorStore.get(worldKey, levelStringID, plant.getStringID(), layerID, tileX, tileY);
        if (regionColors == null || !ensureSheet(info)) {
            return baseTexture;
        }
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(info.sheetKey(), worldKey, levelStringID, tileX, tileY);
        GameTexture recoloredSheet = RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
        if (recoloredSheet == null) {
            return baseTexture;
        }
        PlantSet set = getSet(info, recoloredSheet);
        GameTexture result = underground ? set.underground[slot] : set.ground[slot];
        return result != null ? result : baseTexture;
    }

    private static PlantSet getSet(PlantInfo info, GameTexture recoloredSheet) {
        int hash = System.identityHashCode(recoloredSheet);
        List<PlantSet> bucket = setsBySheetHash.get(hash);
        if (bucket != null) {
            for (PlantSet set : bucket) {
                if (set.sheet == recoloredSheet && set.info == info) {
                    return set;
                }
            }
        }
        synchronized (buildLock) {
            bucket = setsBySheetHash.computeIfAbsent(hash, k -> new CopyOnWriteArrayList<>());
            for (PlantSet set : bucket) {
                if (set.sheet == recoloredSheet && set.info == info) {
                    return set;
                }
            }
            int sprites = info.ground.length;
            int width = 32 + info.extraWeaveSpace;
            int half = info.extraWeaveSpace / 2;
            int groundHeight = recoloredSheet.getHeight() - info.undergroundPixels;
            GameTexture[] ground = new GameTexture[sprites];
            GameTexture[] underground = new GameTexture[sprites];
            for (int i = 0; i < sprites; ++i) {
                ground[i] = new GameTexture(info.stringID + " recolored weave" + i, width, groundHeight);
                ground[i].copy(recoloredSheet, half, 0, i * 32, 0, 32, groundHeight);
                copyBlendQuality(info.ground[i], ground[i]);
                if (info.undergroundPixels > 0 && info.underground[i] != null) {
                    underground[i] = new GameTexture(info.stringID + " recolored underground weave" + i, width, info.undergroundPixels);
                    underground[i].copy(recoloredSheet, half, 0, i * 32, groundHeight, 32, info.undergroundPixels);
                    copyBlendQuality(info.underground[i], underground[i]);
                }
            }
            PlantSet built = new PlantSet(info, recoloredSheet, ground, underground);
            bucket.add(built);
            return built;
        }
    }

    private static void copyBlendQuality(GameTexture from, GameTexture to) {
        if (blendQualityField == null || from == null) {
            return;
        }
        try {
            blendQualityField.set(to, blendQualityField.get(from));
        } catch (IllegalAccessException e) {
        }
    }

    private static boolean ensureSheet(PlantInfo info) {
        if (info.sheetReady) {
            return true;
        }
        if (info.sheetFailed) {
            return false;
        }
        synchronized (buildLock) {
            if (info.sheetReady) {
                return true;
            }
            if (info.sheetFailed) {
                return false;
            }
            GameTexture raw = TextureSnapshot.loadIndependentCopy("objects/" + info.textureName + ".png");
            if (raw == null || raw.getWidth() / 32 != info.ground.length) {
                System.out.println("ColorMenu debug: plant sheet objects/" + info.textureName + ".png could not be prepared for " + info.stringID);
                System.out.flush();
                info.sheetFailed = true;
                return false;
            }
            String key = info.sheetKey();
            RecoloredTextureCache.registerOriginal(key, raw);
            RecoloredTextureCache.registerSnapshot(key, TextureSnapshot.captureFromIndependent(raw));
            info.sheetReady = true;
            return true;
        }
    }

    private static PlantInfo getInfo(GrassObject plant) {
        String stringID = plant.getStringID();
        PlantInfo cached = infos.get(stringID);
        if (cached != null) {
            return cached;
        }
        if (!resolveFields()) {
            return null;
        }
        try {
            GameTexture[] ground = (GameTexture[]) texturesField.get(plant);
            GameTexture[] underground = (GameTexture[]) undergroundTexturesField.get(plant);
            String textureName = (String) textureNameField.get(plant);
            if (ground == null || underground == null || textureName == null || ground.length == 0 || underground.length != ground.length) {
                return null;
            }
            PlantInfo built = new PlantInfo(stringID, textureName, extraWeaveSpaceField.getInt(plant), undergroundPixelsField.getInt(plant), ground, underground);
            infos.put(stringID, built);
            return built;
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static synchronized boolean resolveFields() {
        if (fieldsResolved) {
            return true;
        }
        if (fieldsFailed) {
            return false;
        }
        try {
            textureNameField = GrassObject.class.getDeclaredField("textureName");
            extraWeaveSpaceField = GrassObject.class.getDeclaredField("extraWeaveSpace");
            undergroundPixelsField = GrassObject.class.getDeclaredField("undergroundPixels");
            texturesField = GrassObject.class.getDeclaredField("textures");
            undergroundTexturesField = GrassObject.class.getDeclaredField("underGroundTextures");
            textureNameField.setAccessible(true);
            extraWeaveSpaceField.setAccessible(true);
            undergroundPixelsField.setAccessible(true);
            texturesField.setAccessible(true);
            undergroundTexturesField.setAccessible(true);
            try {
                blendQualityField = GameTexture.class.getDeclaredField("blendQuality");
                blendQualityField.setAccessible(true);
            } catch (NoSuchFieldException e) {
                blendQualityField = null;
            }
            fieldsResolved = true;
            return true;
        } catch (NoSuchFieldException e) {
            System.out.println("ColorMenu debug: PlantRecolorSupport could not resolve GrassObject fields: " + e);
            System.out.flush();
            fieldsFailed = true;
            return false;
        }
    }

    private static int indexOf(GameTexture[] array, GameTexture texture) {
        for (int i = 0; i < array.length; ++i) {
            if (array[i] == texture) {
                return i;
            }
        }
        return -1;
    }
}
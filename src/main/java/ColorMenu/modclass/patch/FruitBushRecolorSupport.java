package ColorMenu.modclass.patch;

import java.awt.Color;
import java.awt.Point;
import java.lang.reflect.Field;
import java.util.Optional;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.engine.registries.ObjectRegistry;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.gameObject.FruitBushObject;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;
import necesse.level.maps.multiTile.MultiTile;

public class FruitBushRecolorSupport {

    private static volatile Field texturesField;

    public static boolean isFruitBush(Object object) {
        return object instanceof FruitBushObject;
    }

    public static void warmSnapshots() {
        int captured = 0;
        for (GameObject object : ObjectRegistry.getObjects()) {
            if (!(object instanceof FruitBushObject)) {
                continue;
            }
            FruitBushObject bush = (FruitBushObject) object;
            GameTexture[][] textures = getTextures(bush);
            if (textures == null) {
                continue;
            }
            for (int i = 0; i < textures.length; ++i) {
                for (int j = 0; j < textures[i].length; ++j) {
                    GameTexture texture = textures[i][j];
                    if (texture == null) {
                        continue;
                    }
                    String key = sourceKey(bush, i, j);
                    if (RecoloredTextureCache.getOriginal(key) != null) {
                        continue;
                    }
                    RecoloredTextureCache.registerOriginal(key, texture);
                    RecoloredTextureCache.registerSnapshot(key, TextureSnapshot.captureSafely(texture));
                    ++captured;
                }
            }
        }
        System.out.println("ColorMenu debug: eagerly captured " + captured + " fruit bush texture slot snapshots");
        System.out.flush();
    }

    public static GameTexture resolveDrawTexture(FruitBushObject bush, GameTexture baseTexture, Level level, int layerID, int tileX, int tileY) {
        if (baseTexture == null) {
            return baseTexture;
        }
        GameTexture[][] textures = getTextures(bush);
        if (textures == null) {
            return baseTexture;
        }
        int matchedX = -1;
        int matchedY = -1;
        outer:
        for (int i = 0; i < textures.length; ++i) {
            for (int j = 0; j < textures[i].length; ++j) {
                if (textures[i][j] == baseTexture) {
                    matchedX = i;
                    matchedY = j;
                    break outer;
                }
            }
        }
        if (matchedX < 0) {
            return baseTexture;
        }
        String key = sourceKey(bush, matchedX, matchedY);
        GameTexture original = RecoloredTextureCache.getOriginal(key);
        if (original == null) {
            RecoloredTextureCache.registerOriginal(key, baseTexture);
            RecoloredTextureCache.registerSnapshot(key, TextureSnapshot.captureSafely(baseTexture));
            original = baseTexture;
        }
        int rotation = level.getObjectRotation(layerID, tileX, tileY);
        MultiTile multiTile = bush.getMultiTile(rotation);
        Optional<Point> masterPos = multiTile.getMasterTilePos(tileX, tileY);
        int masterTileX = masterPos.isPresent() ? masterPos.get().x : tileX;
        int masterTileY = masterPos.isPresent() ? masterPos.get().y : tileY;
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        Color[] regionColors = TileColorStore.get(worldKey, levelStringID, bush.getStringID(), layerID, masterTileX, masterTileY);
        if (regionColors == null) {
            return baseTexture;
        }
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(key, worldKey, levelStringID, masterTileX, masterTileY);
        GameTexture recolored = RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
        return recolored != null ? recolored : baseTexture;
    }

    private static String sourceKey(FruitBushObject bush, int spriteX, int spriteY) {
        return bush.getStringID() + "#fruitbush" + spriteX + "," + spriteY;
    }

    private static GameTexture[][] getTextures(FruitBushObject bush) {
        try {
            Field field = texturesField;
            if (field == null) {
                field = FruitBushObject.class.getDeclaredField("textures");
                field.setAccessible(true);
                texturesField = field;
            }
            return (GameTexture[][]) field.get(bush);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: FruitBushRecolorSupport failed to read textures field: " + e);
            System.out.flush();
            return null;
        }
    }
}
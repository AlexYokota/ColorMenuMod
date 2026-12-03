package ColorMenu.modclass.patch;

import java.awt.Color;
import java.awt.Point;
import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawOptions.texture.TextureDrawOptionsEnd;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;
import necesse.gfx.gameTexture.MergeFunction;
import necesse.level.gameObject.ModularCarpetObject;
import necesse.level.maps.Level;
import necesse.level.maps.light.GameLight;

public class CarpetRecolorSupport {

    public static final int DRAW_ORDER = -9999;

    private static volatile Field textureNameField;
    private static volatile Field textureTileWidthField;
    private static volatile Field textureTileHeightField;

    public static boolean isModularCarpet(Object object) {
        return object instanceof ModularCarpetObject;
    }

    public static boolean hasPendingColor(ModularCarpetObject carpet, Level level, int layerID, int tileX, int tileY) {
        return resolveColors(carpet, level, layerID, tileX, tileY) != null;
    }

    public static void addColoredOverlay(ModularCarpetObject carpet, Level level, int layerID, int tileX, int tileY, GameCamera camera, OrderableDrawables tileList) {
        Color[] regionColors = resolveColors(carpet, level, layerID, tileX, tileY);
        if (regionColors == null) {
            return;
        }
        GameTexture original = getVanillaVariant(carpet, tileX, tileY);
        if (original == null) {
            return;
        }
        String variantKey = getVariantSourceKey(carpet, tileX, tileY);
        if (variantKey == null) {
            return;
        }
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        String resolvedKey = RegionOverrideResolver.resolveSourceKey(variantKey, worldKey, levelStringID, tileX, tileY);
        GameTexture recolored = RecoloredTextureCache.getRecolored(resolvedKey, level.getIdentifierHashCode(), regionColors);
        if (recolored == null) {
            return;
        }
        GameTextureSection mask = new GameTextureSection(recolored);

        boolean[] isSame = computeAdjacency(carpet, level, tileX, tileY);
        boolean allIsSame = true;
        for (boolean same : isSame) {
            if (!same) {
                allIsSame = false;
                break;
            }
        }

        GameLight light = level.getLightLevel(tileX, tileY);
        int drawX = camera.getTileDrawX(tileX);
        int drawY = camera.getTileDrawY(tileY);

        if (allIsSame) {
            GameTextureSection piece = mask.sprite(2, 0, 32);
            final TextureDrawOptionsEnd preparedDraw = piece.initDraw().light(light).pos(drawX, drawY);
            tileList.add(DRAW_ORDER, tm -> preparedDraw.draw());
            return;
        }

        GameTextureSection topLeft = carpet.getTopLeft(mask, isSame);
        GameTextureSection topRight = carpet.getTopRight(mask, isSame);
        GameTextureSection botLeft = carpet.getBotLeft(mask, isSame);
        GameTextureSection botRight = carpet.getBotRight(mask, isSame);
        final TextureDrawOptionsEnd preparedTopLeft = topLeft.initDraw().light(light).pos(drawX, drawY);
        final TextureDrawOptionsEnd preparedTopRight = topRight.initDraw().light(light).pos(drawX + 16, drawY);
        final TextureDrawOptionsEnd preparedBotLeft = botLeft.initDraw().light(light).pos(drawX, drawY + 16);
        final TextureDrawOptionsEnd preparedBotRight = botRight.initDraw().light(light).pos(drawX + 16, drawY + 16);
        tileList.add(DRAW_ORDER, tm -> {
            preparedTopLeft.draw();
            preparedTopRight.draw();
            preparedBotLeft.draw();
            preparedBotRight.draw();
        });
    }

    public static GameTexture getVanillaVariant(ModularCarpetObject carpet, int tileX, int tileY) {
        String variantKey = getVariantSourceKey(carpet, tileX, tileY);
        if (variantKey == null) {
            return null;
        }
        int spriteX = Math.floorMod(tileX, getTextureTileWidth(carpet));
        int spriteY = Math.floorMod(tileY, getTextureTileHeight(carpet));
        GameTexture original = RecoloredTextureCache.getOriginal(variantKey);
        if (original == null) {
            original = buildRawVariant(carpet, spriteX, spriteY, variantKey);
        }
        return original;
    }

    public static String getVariantSourceKey(ModularCarpetObject carpet, int tileX, int tileY) {
        Integer textureTileWidth = getTextureTileWidth(carpet);
        Integer textureTileHeight = getTextureTileHeight(carpet);
        if (textureTileWidth == null || textureTileHeight == null || textureTileWidth == 0 || textureTileHeight == 0) {
            return null;
        }
        int spriteX = Math.floorMod(tileX, textureTileWidth);
        int spriteY = Math.floorMod(tileY, textureTileHeight);
        return variantCacheKey(carpet, spriteX, spriteY);
    }

    private static GameTexture buildRawVariant(ModularCarpetObject carpet, int spriteX, int spriteY, String variantKey) {
        String textureName = getTextureName(carpet);
        if (textureName == null) {
            return null;
        }
        GameTexture rawTexture = getOrLoadRawCarpetFile(carpet.getStringID() + "#rawtexture", "objects/carpets/" + textureName + ".png");
        GameTexture rawMask = getOrLoadRawCarpetFile(carpet.getStringID() + "#rawmask", "objects/carpets/" + textureName + "mask.png");
        if (rawTexture == null || rawMask == null) {
            return null;
        }
        int maskWidth = rawMask.getWidth() / 32 + 1;
        int maskHeight = rawMask.getHeight() / 32;
        GameTexture part = new GameTexture(variantKey, maskWidth * 32, maskHeight * 32);
        for (int mX = 0; mX < maskWidth; ++mX) {
            for (int mY = 0; mY < maskHeight; ++mY) {
                part.mergeSprite(rawTexture, spriteX, spriteY, 32, mX * 32, mY * 32);
            }
        }
        part.merge(rawMask, 0, 0, MergeFunction.MULTIPLY);
        RecoloredTextureCache.registerOriginal(variantKey, part);
        RecoloredTextureCache.registerSnapshot(variantKey, TextureSnapshot.captureFromIndependent(part));
        return part;
    }

    private static GameTexture getOrLoadRawCarpetFile(String cacheKey, String path) {
        GameTexture cached = RecoloredTextureCache.getOriginal(cacheKey);
        if (cached != null) {
            return cached;
        }
        GameTexture loaded = TextureSnapshot.loadIndependentCopy(path);
        if (loaded == null) {
            return null;
        }
        RecoloredTextureCache.registerOriginal(cacheKey, loaded);
        return loaded;
    }

    private static boolean[] computeAdjacency(ModularCarpetObject carpet, Level level, int tileX, int tileY) {
        boolean[] isSame = new boolean[Level.adjacentGetters.length];
        LinkedHashSet<Integer> layers = carpet.getValidObjectLayers();
        for (int i = 0; i < Level.adjacentGetters.length; ++i) {
            Point p = Level.adjacentGetters[i];
            boolean same = false;
            for (int layer : layers) {
                int adjID = level.getObjectID(layer, tileX + p.x, tileY + p.y);
                if (adjID == carpet.getID()) {
                    same = true;
                    break;
                }
            }
            isSame[i] = same;
        }
        return isSame;
    }

    private static String variantCacheKey(ModularCarpetObject carpet, int spriteX, int spriteY) {
        return carpet.getStringID() + "#carpet" + spriteX + "," + spriteY;
    }

    private static String getTextureName(ModularCarpetObject carpet) {
        try {
            Field field = textureNameField;
            if (field == null) {
                field = ModularCarpetObject.class.getDeclaredField("textureName");
                field.setAccessible(true);
                textureNameField = field;
            }
            return (String) field.get(carpet);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: CarpetRecolorSupport failed to read textureName: " + e);
            System.out.flush();
            return null;
        }
    }

    private static Integer getTextureTileWidth(ModularCarpetObject carpet) {
        try {
            Field field = textureTileWidthField;
            if (field == null) {
                field = ModularCarpetObject.class.getDeclaredField("textureTileWidth");
                field.setAccessible(true);
                textureTileWidthField = field;
            }
            return (Integer) field.get(carpet);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: CarpetRecolorSupport failed to read textureTileWidth: " + e);
            System.out.flush();
            return null;
        }
    }

    private static Integer getTextureTileHeight(ModularCarpetObject carpet) {
        try {
            Field field = textureTileHeightField;
            if (field == null) {
                field = ModularCarpetObject.class.getDeclaredField("textureTileHeight");
                field.setAccessible(true);
                textureTileHeightField = field;
            }
            return (Integer) field.get(carpet);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: CarpetRecolorSupport failed to read textureTileHeight: " + e);
            System.out.flush();
            return null;
        }
    }

    private static Color[] resolveColors(ModularCarpetObject carpet, Level level, int layerID, int tileX, int tileY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        return TileColorStore.get(worldKey, levelStringID, carpet.getStringID(), layerID, tileX, tileY);
    }
}
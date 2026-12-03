package ColorMenu.modclass.recolor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.ObjectColorAliases;
import ColorMenu.modclass.color.PieceVariantAssignmentStore;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.RegionVariantStore;
import necesse.gfx.gameTexture.GameTexture;

public class RegionOverrideResolver {

    private static final Map<String, String> appliedVariantByKey = new ConcurrentHashMap<>();

    public static String resolveSourceKey(String baseSourceKey, String worldKey, String levelStringID, int tileX, int tileY) {
        String pieceKeyID = ObjectColorAliases.canonicalSourceKey(baseSourceKey);
        PixelPieceKey instanceKey = PixelPieceKey.thisInstance(pieceKeyID, "", worldKey, levelStringID, tileX, tileY);
        String instanceVariant = PieceVariantAssignmentStore.get(instanceKey);
        if (instanceVariant != null) {
            String instanceSourceKey = instanceSourceKey(baseSourceKey, worldKey, levelStringID, tileX, tileY);
            applyVariantIfNeeded(instanceSourceKey, baseSourceKey, instanceVariant);
            return instanceSourceKey;
        }

        PixelPieceKey allKey = instanceKey.asAllInstances();
        String allVariant = PieceVariantAssignmentStore.get(allKey);
        if (allVariant != null) {
            applyVariantIfNeeded(baseSourceKey, baseSourceKey, allVariant);
        } else {
            clearVariantIfNeeded(baseSourceKey);
        }
        return baseSourceKey;
    }

    public static void forgetInstance(String baseSourceKey, String worldKey, String levelStringID, int tileX, int tileY) {
        String instanceSourceKey = instanceSourceKey(baseSourceKey, worldKey, levelStringID, tileX, tileY);
        appliedVariantByKey.remove(instanceSourceKey);
        RecoloredTextureCache.forgetInstance(instanceSourceKey);
    }

    private static String instanceSourceKey(String baseSourceKey, String worldKey, String levelStringID, int tileX, int tileY) {
        return baseSourceKey + "#instance@" + worldKey + "," + levelStringID + "," + tileX + "," + tileY;
    }

    private static void applyVariantIfNeeded(String targetSourceKey, String baseSourceKey, String variantName) {
        String currentlyApplied = appliedVariantByKey.get(targetSourceKey);
        if (variantName.equals(currentlyApplied)) {
            return;
        }
        if (RecoloredTextureCache.getSnapshot(targetSourceKey) == null) {
            TextureSnapshot baseSnapshot = RecoloredTextureCache.getSnapshot(baseSourceKey);
            if (baseSnapshot == null) {
                return;
            }
            RecoloredTextureCache.registerSnapshot(targetSourceKey, baseSnapshot);
        }
        GameTexture encoded = RegionVariantStore.get(variantName);
        if (encoded == null) {
            return;
        }
        TextureColorRegions regions = RegionMapCodec.decode(encoded);
        TextureSnapshot targetSnapshot = RecoloredTextureCache.getSnapshot(targetSourceKey);
        if (targetSnapshot == null || regions.getWidth() != targetSnapshot.getWidth() || regions.getHeight() != targetSnapshot.getHeight()) {
            System.out.println("ColorMenu debug: skipped applying region variant " + variantName + " to " + targetSourceKey + " because its dimensions do not match the target texture");
            System.out.flush();
            return;
        }
        RecoloredTextureCache.overrideRegions(targetSourceKey, regions);
        appliedVariantByKey.put(targetSourceKey, variantName);
    }

    private static void clearVariantIfNeeded(String sourceKey) {
        String currentlyApplied = appliedVariantByKey.remove(sourceKey);
        if (currentlyApplied != null) {
            RecoloredTextureCache.resetToDefaultRegions(sourceKey);
        }
    }
}
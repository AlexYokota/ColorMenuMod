package ColorMenu.modclass.itemmob;

import java.awt.Color;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.RegionVariantStore;
import ColorMenu.modclass.editor.RegionMapRenderer;
import ColorMenu.modclass.recolor.RecoloredTextureCache;
import ColorMenu.modclass.recolor.RegionMapCodec;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.engine.network.gameNetworkData.GNDItemMap;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.armorItem.ArmorItem;

public class ItemInstanceRecolorSupport {

    private static final String COLORS_KEY_PREFIX = "colormenu_colors_";
    private static final String VARIANT_KEY_PREFIX = "colormenu_variant_";
    private static final String EMPTY = "";

    public static int getSlotCount() {
        return RegionMapRenderer.REGION_COLORS.length;
    }

    public static Color[] getStoredColors(InventoryItem item, String role) {
        int slotCount = getSlotCount();
        Color[] result = new Color[slotCount];
        if (item == null) {
            return result;
        }
        GNDItemMap gnd = item.getGndData();
        String raw = gnd.getString(COLORS_KEY_PREFIX + role, EMPTY);
        if (raw.isEmpty()) {
            return result;
        }
        String[] parts = raw.split(",", -1);
        for (int i = 0; i < parts.length && i < slotCount; ++i) {
            if (!parts[i].isEmpty()) {
                try {
                    result[i] = new Color(Integer.parseUnsignedInt(parts[i], 16), true);
                } catch (NumberFormatException e) {
                    System.out.println("ColorMenu debug: skipped invalid stored item color for role " + role + ": " + parts[i]);
                    System.out.flush();
                }
            }
        }
        return result;
    }

    public static String getStoredVariant(InventoryItem item, String role) {
        if (item == null) {
            return null;
        }
        String value = item.getGndData().getString(VARIANT_KEY_PREFIX + role, EMPTY);
        return value.isEmpty() ? null : value;
    }

    public static void setStoredColors(InventoryItem item, String role, Color[] colors) {
        if (item == null) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < colors.length; ++i) {
            if (i > 0) {
                builder.append(",");
            }
            if (colors[i] != null) {
                builder.append(Integer.toHexString(colors[i].getRGB()));
            }
        }
        item.getGndData().setString(COLORS_KEY_PREFIX + role, builder.toString());
    }

    public static void setStoredVariant(InventoryItem item, String role, String variantName) {
        if (item == null) {
            return;
        }
        item.getGndData().setString(VARIANT_KEY_PREFIX + role, variantName == null ? EMPTY : variantName);
    }

    public static void clearRole(InventoryItem item, String role) {
        if (item == null) {
            return;
        }
        item.getGndData().setString(COLORS_KEY_PREFIX + role, EMPTY);
        item.getGndData().setString(VARIANT_KEY_PREFIX + role, EMPTY);
    }

    public static boolean hasAnyColor(Color[] colors) {
        for (Color color : colors) {
            if (color != null) {
                return true;
            }
        }
        return false;
    }

    public static GameTexture resolveDisplayTexture(InventoryItem item, String role, GameTexture vanillaTexture) {
        if (item == null || vanillaTexture == null) {
            return null;
        }
        Color[] colors = getStoredColors(item, role);
        if (!hasAnyColor(colors)) {
            return null;
        }
        String variantName = getStoredVariant(item, role);
        String itemStringID = item.item.getStringID();
        String sourceKey = buildSourceKey(itemStringID, role, variantName);
        ensureSnapshotRegistered(sourceKey, vanillaTexture, variantName);
        return RecoloredTextureCache.getRecolored(sourceKey, 0, colors);
    }

    public static TextureSnapshot resolveSnapshotForEditing(InventoryItem item, String role, GameTexture vanillaTexture) {
        String variantName = getStoredVariant(item, role);
        String itemStringID = item.item.getStringID();
        String sourceKey = buildSourceKey(itemStringID, role, variantName);
        ensureSnapshotRegistered(sourceKey, vanillaTexture, variantName);
        return RecoloredTextureCache.getSnapshot(sourceKey);
    }

    public static int[] resolveRegionsForEditing(InventoryItem item, String role, GameTexture vanillaTexture) {
        TextureColorRegions regions = resolveRegionsObjectForEditing(item, role, vanillaTexture);
        return RegionMapRenderer.toRegionArray(regions);
    }

    private static TextureColorRegions resolveRegionsObjectForEditing(InventoryItem item, String role, GameTexture vanillaTexture) {
        TextureSnapshot snapshot = resolveSnapshotForEditing(item, role, vanillaTexture);
        String variantName = getStoredVariant(item, role);
        String itemStringID = item.item.getStringID();
        String sourceKey = buildSourceKey(itemStringID, role, variantName);
        TextureColorRegions regions = RecoloredTextureCache.getRegions(sourceKey);
        if (regions == null) {
            regions = TextureColorRegions.analyze(snapshot);
        }
        return regions;
    }

    public static Color[] previewRegionColors(InventoryItem item, String role, GameTexture vanillaTexture) {
        int slotCount = getSlotCount();
        Color[] stored = getStoredColors(item, role);
        if (hasAnyColor(stored)) {
            return stored;
        }
        TextureSnapshot snapshot = resolveSnapshotForEditing(item, role, vanillaTexture);
        TextureColorRegions regions = resolveRegionsObjectForEditing(item, role, vanillaTexture);
        return RegionMapRenderer.computeAverageRegionColors(snapshot, regions, slotCount);
    }

    public static void applyQuickColors(InventoryItem item, String role, Color[] colors) {
        setStoredColors(item, role, colors.clone());
        warmDisplayTextureCache(item, role);
        propagateArmorColorsToLinkedRoles(item, role, colors);
    }

    public static void propagateArmorColorsToLinkedRoles(InventoryItem item, String editedRole, Color[] colors) {
        if (item == null || item.item == null || !(item.item instanceof ArmorItem)) {
            return;
        }
        if (!editedRole.equals(ItemMobRecolorTarget.ROLE_ARMOR_MAIN)) {
            return;
        }
        ArmorItem armorItem = (ArmorItem) item.item;
        if (armorItem.frontArmorTexture != null) {
            setStoredColors(item, ItemInstanceRecolorTarget.ROLE_ARMOR_FRONT, colors);
            warmDisplayTextureCache(item, ItemInstanceRecolorTarget.ROLE_ARMOR_FRONT);
        }
        if (armorItem.backArmorTexture != null) {
            setStoredColors(item, ItemInstanceRecolorTarget.ROLE_ARMOR_BACK, colors);
            warmDisplayTextureCache(item, ItemInstanceRecolorTarget.ROLE_ARMOR_BACK);
        }
        for (String armsRole : ItemInstanceRecolorTarget.getLinkedArmorRoles(armorItem)) {
            setStoredColors(item, armsRole, colors);
            warmDisplayTextureCache(item, armsRole);
        }
    }

    public static void applyPaintedRegions(InventoryItem item, String role, Color[] colors, String variantName) {
        setStoredVariant(item, role, variantName);
        setStoredColors(item, role, colors.clone());
        warmDisplayTextureCache(item, role);
        propagateArmorColorsToLinkedRoles(item, role, colors);
    }

    public static String buildAndSaveVariant(InventoryItem item, String role, GameTexture vanillaTexture, int[] regionByPixel, String variantName) {
        String itemStringID = item.item.getStringID();
        TextureSnapshot baseSnapshot = resolveSnapshotForEditing(item, role, vanillaTexture);
        int maxRegion = -1;
        for (int region : regionByPixel) {
            if (region > maxRegion) {
                maxRegion = region;
            }
        }
        int regionCount = maxRegion >= 0 ? maxRegion + 1 : 0;
        TextureColorRegions regions = TextureColorRegions.fromRegionByPixel(baseSnapshot.getWidth(), baseSnapshot.getHeight(), regionByPixel, regionCount);
        GameTexture encoded = RegionMapCodec.encode(baseSnapshot, regions, variantName + " item " + System.nanoTime());
        String ownerAddress = PixelPieceKey.allInstances(itemStringID, role).toAddressString();
        RegionVariantStore.save(variantName, encoded, ownerAddress);
        return variantName;
    }

    public static void revertRoleToDefault(InventoryItem item, String role) {
        clearRole(item, role);
        if (item != null && item.item instanceof ArmorItem && role.equals(ItemMobRecolorTarget.ROLE_ARMOR_MAIN)) {
            ArmorItem armorItem = (ArmorItem) item.item;
            if (armorItem.frontArmorTexture != null) {
                clearRole(item, ItemInstanceRecolorTarget.ROLE_ARMOR_FRONT);
            }
            if (armorItem.backArmorTexture != null) {
                clearRole(item, ItemInstanceRecolorTarget.ROLE_ARMOR_BACK);
            }
            for (String armsRole : ItemInstanceRecolorTarget.getLinkedArmorRoles(armorItem)) {
                clearRole(item, armsRole);
            }
        }
    }

    private static void warmDisplayTextureCache(InventoryItem item, String role) {
        if (item == null || item.item == null) {
            return;
        }
        GameTexture vanillaTexture = ItemInstanceRecolorTarget.resolveVanillaTexture(item.item, role);
        if (vanillaTexture == null) {
            return;
        }
        resolveDisplayTexture(item, role, vanillaTexture);
    }

    private static String buildSourceKey(String itemStringID, String role, String variantName) {
        if (variantName != null && RegionVariantStore.exists(variantName)) {
            return itemStringID + "#" + role + "#variant=" + variantName;
        }
        return itemStringID + "#" + role + "#default";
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
                } else {
                    System.out.println("ColorMenu debug: skipped applying item variant " + variantName + " to " + sourceKey + " because its dimensions do not match the target texture");
                    System.out.flush();
                }
            }
        }
    }
}
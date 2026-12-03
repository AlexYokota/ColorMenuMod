package ColorMenu.modclass.itemmob;

import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import necesse.inventory.item.armorItem.ArmorItem;
import necesse.inventory.item.armorItem.ChestArmorItem;

public class ItemInstanceRecolorTarget {

    public static final String ROLE_ARMOR_FRONT = "item:armor_front";
    public static final String ROLE_ARMOR_BACK = "item:armor_back";

    public final InventoryItem inventoryItem;
    public final String roleTag;
    public final GameTexture texture;

    private ItemInstanceRecolorTarget(InventoryItem inventoryItem, String roleTag, GameTexture texture) {
        this.inventoryItem = inventoryItem;
        this.roleTag = roleTag;
        this.texture = texture;
    }

    public static ItemInstanceRecolorTarget resolve(InventoryItem inventoryItem) {
        if (inventoryItem == null || inventoryItem.item == null) {
            return null;
        }
        String role = pickRole(inventoryItem.item);
        return forRole(inventoryItem, role);
    }

    public static ItemInstanceRecolorTarget forRole(InventoryItem inventoryItem, String roleTag) {
        if (inventoryItem == null || inventoryItem.item == null || roleTag == null) {
            return null;
        }
        GameTexture texture = resolveVanillaTexture(inventoryItem.item, roleTag);
        return texture == null ? null : new ItemInstanceRecolorTarget(inventoryItem, roleTag, texture);
    }

    public static GameTexture resolveVanillaTexture(Item item, String roleTag) {
        if (item == null || roleTag == null) {
            return null;
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ARMOR_MAIN) && item instanceof ArmorItem) {
            return ItemTextureAccess.getArmorTexture((ArmorItem) item);
        }
        if (roleTag.equals(ROLE_ARMOR_FRONT) && item instanceof ArmorItem) {
            return ((ArmorItem) item).frontArmorTexture;
        }
        if (roleTag.equals(ROLE_ARMOR_BACK) && item instanceof ArmorItem) {
            return ((ArmorItem) item).backArmorTexture;
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ARMOR_LEFT_ARMS) && item instanceof ChestArmorItem) {
            return ItemTextureAccess.getArmorLeftArmsTexture((ChestArmorItem) item);
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ARMOR_RIGHT_ARMS) && item instanceof ChestArmorItem) {
            return ItemTextureAccess.getArmorRightArmsTexture((ChestArmorItem) item);
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ARMOR_FRONT_LEFT_ARMS) && item instanceof ChestArmorItem) {
            return ItemTextureAccess.getArmorFrontLeftArmsTexture((ChestArmorItem) item);
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ARMOR_FRONT_RIGHT_ARMS) && item instanceof ChestArmorItem) {
            return ItemTextureAccess.getArmorFrontRightArmsTexture((ChestArmorItem) item);
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ITEM_ATTACK)) {
            return ItemTextureAccess.getAttackTexture(item);
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ITEM_HOLD)) {
            return ItemTextureAccess.getHoldTexture(item);
        }
        if (roleTag.equals(ItemMobRecolorTarget.ROLE_ITEM_ICON)) {
            return ItemTextureAccess.getItemTexture(item);
        }
        return null;
    }

    public static java.util.List<String> getLinkedArmorRoles(Item item) {
        return ItemMobRecolorTarget.getLinkedArmorRoles(item);
    }

    private static String pickRole(Item item) {
        if (item instanceof ArmorItem && ItemTextureAccess.getArmorTexture((ArmorItem) item) != null) {
            return ItemMobRecolorTarget.ROLE_ARMOR_MAIN;
        }
        if (ItemTextureAccess.getAttackTexture(item) != null) {
            return ItemMobRecolorTarget.ROLE_ITEM_ATTACK;
        }
        if (ItemTextureAccess.getHoldTexture(item) != null) {
            return ItemMobRecolorTarget.ROLE_ITEM_HOLD;
        }
        if (ItemTextureAccess.getItemTexture(item) != null) {
            return ItemMobRecolorTarget.ROLE_ITEM_ICON;
        }
        return null;
    }
}
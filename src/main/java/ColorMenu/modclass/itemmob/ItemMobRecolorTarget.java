package ColorMenu.modclass.itemmob;

import java.util.ArrayList;
import java.util.List;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.item.Item;
import necesse.inventory.item.armorItem.ArmorItem;
import necesse.inventory.item.armorItem.ChestArmorItem;
import necesse.level.maps.Level;

public class ItemMobRecolorTarget {

    public static final String ROLE_ITEM_ICON = "item:icon";
    public static final String ROLE_ITEM_HOLD = "item:hold";
    public static final String ROLE_ITEM_ATTACK = "item:attack";
    public static final String ROLE_ARMOR_MAIN = "item:armor";
    public static final String ROLE_ARMOR_LEFT_ARMS = "item:armor_left_arms";
    public static final String ROLE_ARMOR_RIGHT_ARMS = "item:armor_right_arms";
    public static final String ROLE_ARMOR_FRONT_LEFT_ARMS = "item:armor_front_left_arms";
    public static final String ROLE_ARMOR_FRONT_RIGHT_ARMS = "item:armor_front_right_arms";
    public static final String ROLE_MOB_BODY = "mob:body";

    public final String ownerKey;
    public final String roleTag;
    public final GameTexture texture;

    private ItemMobRecolorTarget(String ownerKey, String roleTag, GameTexture texture) {
        this.ownerKey = ownerKey;
        this.roleTag = roleTag;
        this.texture = texture;
    }

    public boolean isMob() {
        return this.roleTag.equals(ROLE_MOB_BODY);
    }

    public static ItemMobRecolorTarget resolve(Item item, Level level) {
        if (item == null) {
            return null;
        }
        String mobStringID = PetMountResolver.resolveMobStringID(item);
        if (mobStringID != null) {
            GameTexture texture = MobTextureAccess.resolveCachedPrimaryTexture(mobStringID, level);
            return texture == null ? null : new ItemMobRecolorTarget(mobStringID, ROLE_MOB_BODY, texture);
        }
        return forRole(item, pickRole(item));
    }

    public static ItemMobRecolorTarget forMob(String mobStringID, GameTexture texture) {
        return new ItemMobRecolorTarget(mobStringID, ROLE_MOB_BODY, texture);
    }

    public static ItemMobRecolorTarget forRole(Item item, String roleTag) {
        if (item == null || roleTag == null) {
            return null;
        }
        GameTexture texture;
        if (roleTag.equals(ROLE_ARMOR_MAIN) && item instanceof ArmorItem) {
            texture = ItemTextureAccess.getArmorTexture((ArmorItem) item);
        } else if (roleTag.equals(ROLE_ARMOR_LEFT_ARMS) && item instanceof ChestArmorItem) {
            texture = ItemTextureAccess.getArmorLeftArmsTexture((ChestArmorItem) item);
        } else if (roleTag.equals(ROLE_ARMOR_RIGHT_ARMS) && item instanceof ChestArmorItem) {
            texture = ItemTextureAccess.getArmorRightArmsTexture((ChestArmorItem) item);
        } else if (roleTag.equals(ROLE_ARMOR_FRONT_LEFT_ARMS) && item instanceof ChestArmorItem) {
            texture = ItemTextureAccess.getArmorFrontLeftArmsTexture((ChestArmorItem) item);
        } else if (roleTag.equals(ROLE_ARMOR_FRONT_RIGHT_ARMS) && item instanceof ChestArmorItem) {
            texture = ItemTextureAccess.getArmorFrontRightArmsTexture((ChestArmorItem) item);
        } else if (roleTag.equals(ROLE_ITEM_ATTACK)) {
            texture = ItemTextureAccess.getAttackTexture(item);
        } else if (roleTag.equals(ROLE_ITEM_HOLD)) {
            texture = ItemTextureAccess.getHoldTexture(item);
        } else if (roleTag.equals(ROLE_ITEM_ICON)) {
            texture = ItemTextureAccess.getItemTexture(item);
        } else {
            return null;
        }
        return texture == null ? null : new ItemMobRecolorTarget(item.getStringID(), roleTag, texture);
    }

    public static List<String> getLinkedArmorRoles(Item item) {
        List<String> roles = new ArrayList<>();
        if (!(item instanceof ChestArmorItem)) {
            return roles;
        }
        ChestArmorItem chestItem = (ChestArmorItem) item;
        if (chestItem.leftArmsTexture != null) {
            roles.add(ROLE_ARMOR_LEFT_ARMS);
        }
        if (chestItem.rightArmsTexture != null) {
            roles.add(ROLE_ARMOR_RIGHT_ARMS);
        }
        if (chestItem.frontLeftArmsTexture != null) {
            roles.add(ROLE_ARMOR_FRONT_LEFT_ARMS);
        }
        if (chestItem.frontRightArmsTexture != null) {
            roles.add(ROLE_ARMOR_FRONT_RIGHT_ARMS);
        }
        return roles;
    }

    private static String pickRole(Item item) {
        if (item instanceof ArmorItem && ItemTextureAccess.getArmorTexture((ArmorItem) item) != null) {
            return ROLE_ARMOR_MAIN;
        }
        if (ItemTextureAccess.getAttackTexture(item) != null) {
            return ROLE_ITEM_ATTACK;
        }
        if (ItemTextureAccess.getHoldTexture(item) != null) {
            return ROLE_ITEM_HOLD;
        }
        if (ItemTextureAccess.getItemTexture(item) != null) {
            return ROLE_ITEM_ICON;
        }
        return null;
    }
}
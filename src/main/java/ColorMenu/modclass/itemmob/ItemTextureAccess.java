package ColorMenu.modclass.itemmob;

import java.lang.reflect.Field;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.item.Item;
import necesse.inventory.item.armorItem.ArmorItem;
import necesse.inventory.item.armorItem.ChestArmorItem;

public class ItemTextureAccess {

    private static final Field ITEM_TEXTURE_FIELD = field(Item.class, "itemTexture");
    private static final Field HOLD_TEXTURE_FIELD = field(Item.class, "holdTexture");
    private static final Field ATTACK_TEXTURE_FIELD = field(Item.class, "attackTexture");
    private static final Field ARMOR_TEXTURE_FIELD = field(ArmorItem.class, "armorTexture");

    public static GameTexture getItemTexture(Item item) {
        return get(item, ITEM_TEXTURE_FIELD);
    }

    public static GameTexture getHoldTexture(Item item) {
        return get(item, HOLD_TEXTURE_FIELD);
    }

    public static GameTexture getAttackTexture(Item item) {
        return get(item, ATTACK_TEXTURE_FIELD);
    }

    public static GameTexture getArmorTexture(ArmorItem item) {
        return get(item, ARMOR_TEXTURE_FIELD);
    }

    public static GameTexture getArmorLeftArmsTexture(ChestArmorItem item) {
        return item == null ? null : item.leftArmsTexture;
    }

    public static GameTexture getArmorRightArmsTexture(ChestArmorItem item) {
        return item == null ? null : item.rightArmsTexture;
    }

    public static GameTexture getArmorFrontLeftArmsTexture(ChestArmorItem item) {
        return item == null ? null : item.frontLeftArmsTexture;
    }

    public static GameTexture getArmorFrontRightArmsTexture(ChestArmorItem item) {
        return item == null ? null : item.frontRightArmsTexture;
    }

    public static void setItemTexture(Item item, GameTexture texture) {
        set(item, ITEM_TEXTURE_FIELD, texture);
    }

    public static void setHoldTexture(Item item, GameTexture texture) {
        set(item, HOLD_TEXTURE_FIELD, texture);
    }

    public static void setAttackTexture(Item item, GameTexture texture) {
        set(item, ATTACK_TEXTURE_FIELD, texture);
    }

    public static void setArmorTexture(ArmorItem item, GameTexture texture) {
        set(item, ARMOR_TEXTURE_FIELD, texture);
    }

    public static void setArmorLeftArmsTexture(ChestArmorItem item, GameTexture texture) {
        if (item != null) {
            item.leftArmsTexture = texture;
        }
    }

    public static void setArmorRightArmsTexture(ChestArmorItem item, GameTexture texture) {
        if (item != null) {
            item.rightArmsTexture = texture;
        }
    }

    public static void setArmorFrontLeftArmsTexture(ChestArmorItem item, GameTexture texture) {
        if (item != null) {
            item.frontLeftArmsTexture = texture;
        }
    }

    public static void setArmorFrontRightArmsTexture(ChestArmorItem item, GameTexture texture) {
        if (item != null) {
            item.frontRightArmsTexture = texture;
        }
    }

    private static Field field(Class<?> declaringClass, String name) {
        try {
            Field f = declaringClass.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            System.out.println("ColorMenu debug: ItemTextureAccess missing field " + name + " on " + declaringClass.getName());
            System.out.flush();
            return null;
        }
    }

    private static GameTexture get(Object target, Field field) {
        if (field == null || target == null) {
            return null;
        }
        try {
            return (GameTexture) field.get(target);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static void set(Object target, Field field, GameTexture value) {
        if (field == null || target == null) {
            return;
        }
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            System.out.println("ColorMenu debug: ItemTextureAccess failed to set field: " + e);
            System.out.flush();
        }
    }
}
package ColorMenu.modclass.itemmob;

import java.lang.reflect.Field;
import necesse.inventory.item.Item;
import necesse.inventory.item.mountItem.MountItem;
import necesse.inventory.item.placeableItem.followerSummonItem.FollowerSummonPlaceableItem;

public class PetMountResolver {

    private static final Field MOB_TYPE_FIELD = field(FollowerSummonPlaceableItem.class, "mobType");

    public static String resolveMobStringID(Item item) {
        if (item instanceof MountItem) {
            return ((MountItem) item).mobStringID;
        }
        if (item instanceof FollowerSummonPlaceableItem) {
            return get(item);
        }
        return null;
    }

    private static String get(Item item) {
        if (MOB_TYPE_FIELD == null) {
            return null;
        }
        try {
            return (String) MOB_TYPE_FIELD.get(item);
        } catch (IllegalAccessException e) {
            return null;
        }
    }

    private static Field field(Class<?> declaringClass, String name) {
        try {
            Field f = declaringClass.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException e) {
            System.out.println("ColorMenu debug: PetMountResolver missing field " + name + " on " + declaringClass.getName());
            System.out.flush();
            return null;
        }
    }
}
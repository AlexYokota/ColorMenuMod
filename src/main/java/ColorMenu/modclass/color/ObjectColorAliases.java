package ColorMenu.modclass.color;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import necesse.engine.registries.ObjectRegistry;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.multiTile.MultiTile;

public class ObjectColorAliases {

    private static volatile Map<String, String> aliases = Collections.emptyMap();

    public static String canonical(String objectStringID) {
        if (objectStringID == null) {
            return null;
        }
        String canonical = aliases.get(objectStringID);
        return canonical == null ? objectStringID : canonical;
    }

    public static String canonicalSourceKey(String sourceKey) {
        if (sourceKey == null) {
            return null;
        }
        int suffixIndex = sourceKey.indexOf('#');
        if (suffixIndex < 0) {
            return canonical(sourceKey);
        }
        String objectPart = sourceKey.substring(0, suffixIndex);
        String suffix = sourceKey.substring(suffixIndex);
        return canonical(objectPart) + suffix;
    }

    public static void rebuild() {
        Map<String, String> built = new HashMap<>();
        int objectCount = ObjectRegistry.getObjectsCount();
        for (GameObject object : ObjectRegistry.getObjects()) {
            if (object == null || object.getID() == 0) {
                continue;
            }
            if (!object.isMultiTileMaster()) {
                continue;
            }
            MultiTile multiTile = object.getMultiTile(0);
            for (int memberID : multiTile.ids) {
                if (memberID < 0 || memberID >= objectCount || memberID == object.getID()) {
                    continue;
                }
                GameObject member = ObjectRegistry.getObject(memberID);
                if (member == null || member.getID() == 0) {
                    continue;
                }
                built.put(member.getStringID(), object.getStringID());
            }
        }
        aliases = Collections.unmodifiableMap(built);
        System.out.println("ColorMenu debug: built " + built.size() + " object color aliases for multi-part objects");
        System.out.flush();
    }
}
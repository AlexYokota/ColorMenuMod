package ColorMenu.modclass.patch;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ObservedTextureFieldRegistry {

    private static final Map<String, String> observedFieldByInstance = new ConcurrentHashMap<>();

    public static void record(String worldKey, String levelStringID, int tileX, int tileY, String objectStringID, String fieldName) {
        observedFieldByInstance.put(instanceKey(worldKey, levelStringID, tileX, tileY, objectStringID), fieldName);
    }

    public static String getObservedFieldName(String worldKey, String levelStringID, int tileX, int tileY, String objectStringID) {
        return observedFieldByInstance.get(instanceKey(worldKey, levelStringID, tileX, tileY, objectStringID));
    }

    public static void clear(String worldKey, String levelStringID, int tileX, int tileY, String objectStringID) {
        observedFieldByInstance.remove(instanceKey(worldKey, levelStringID, tileX, tileY, objectStringID));
    }

    private static String instanceKey(String worldKey, String levelStringID, int tileX, int tileY, String objectStringID) {
        return worldKey + "|" + levelStringID + "|" + tileX + "|" + tileY + "|" + objectStringID;
    }
}
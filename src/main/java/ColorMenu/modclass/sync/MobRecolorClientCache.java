package ColorMenu.modclass.sync;

import java.awt.Color;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class MobRecolorClientCache {

    public static class Assignment {
        public final Color[] colors;
        public final String variantName;

        public Assignment(Color[] colors, String variantName) {
            this.colors = colors;
            this.variantName = variantName;
        }
    }

    private static final Map<Integer, Assignment> resolved = new ConcurrentHashMap<>();
    private static final Set<Integer> requested = ConcurrentHashMap.newKeySet();

    public static Assignment getAssignment(int uniqueID) {
        return resolved.get(uniqueID);
    }

    public static void applyPush(int uniqueID, Color[] colors, String variantName) {
        if (colors.length == 0) {
            resolved.remove(uniqueID);
        } else {
            resolved.put(uniqueID, new Assignment(colors, variantName.isEmpty() ? null : variantName));
        }
    }

    public static boolean hasRequested(int uniqueID) {
        return requested.contains(uniqueID);
    }

    public static void markRequested(int uniqueID) {
        requested.add(uniqueID);
    }

    public static void clearAll() {
        resolved.clear();
        requested.clear();
    }
}
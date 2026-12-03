package ColorMenu.modclass.tool;

import necesse.engine.registries.ObjectLayerRegistry;

public class ObjectLayerScan {

    public static int count() {
        return ObjectLayerRegistry.getTotalLayers();
    }

    public static String label(int layerID) {
        try {
            String stringID = ObjectLayerRegistry.getLayerStringID(layerID);
            if (stringID != null) {
                return stringID + " (" + layerID + ")";
            }
        } catch (RuntimeException e) {
        }
        return String.valueOf(layerID);
    }
}
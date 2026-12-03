package ColorMenu.modclass.editor;

import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;

public class PieceShapeSignature {

    public static String forObject(GameObject object, Level level, int tileX, int tileY) {
        StringBuilder builder = new StringBuilder();
        builder.append(object.getStringID());
        builder.append('|');
        builder.append(level.getObjectRotation(tileX, tileY));
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dy = -1; dy <= 1; ++dy) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                builder.append('|');
                builder.append(level.getObjectID(tileX + dx, tileY + dy));
            }
        }
        return builder.toString();
    }
}
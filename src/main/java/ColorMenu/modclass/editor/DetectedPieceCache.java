package ColorMenu.modclass.editor;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;

public class DetectedPieceCache {

    private static final Map<String, List<SpritePieceRecorder.RecordedPiece>> cache = new ConcurrentHashMap<>();

    public static List<SpritePieceRecorder.RecordedPiece> resolve(GameObject object, Level level, int tileX, int tileY) {
        String signature = PieceShapeSignature.forObject(object, level, tileX, tileY);
        return cache.computeIfAbsent(signature, key -> SpritePieceDetector.detect(object, level, tileX, tileY));
    }

    public static void clear() {
        cache.clear();
    }
}
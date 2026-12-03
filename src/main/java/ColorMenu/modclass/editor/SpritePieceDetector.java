package ColorMenu.modclass.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;

public class SpritePieceDetector {

    public static List<SpritePieceRecorder.RecordedPiece> detect(GameObject object, Level level, int tileX, int tileY) {
        List<LevelSortedDrawable> discardedList = new ArrayList<>();
        OrderableDrawables discardedTileList = new OrderableDrawables(new TreeMap<>());
        GameCamera dummyCamera = new GameCamera(0, 0);
        SpritePieceRecorder.startRecording();
        try {
            object.addDrawables(discardedList, discardedTileList, level, tileX, tileY, null, dummyCamera, null);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: SpritePieceDetector failed to run addDrawables for " + object.getStringID() + ": " + e);
            System.out.flush();
        }
        return SpritePieceRecorder.stopRecording();
    }
}
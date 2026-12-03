package ColorMenu.modclass.editor;

import java.util.ArrayList;
import java.util.List;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;

public class SpritePieceRecorder {

    public static final class RecordedPiece {
        public final GameTexture texture;
        public final int startX;
        public final int startY;
        public final int width;
        public final int height;

        public RecordedPiece(GameTexture texture, int startX, int startY, int width, int height) {
            this.texture = texture;
            this.startX = startX;
            this.startY = startY;
            this.width = width;
            this.height = height;
        }
    }

    private static volatile boolean active = false;
    private static final List<RecordedPiece> recorded = new ArrayList<>();

    public static void recordIfActive(GameTextureSection section) {
        if (!active || section == null) {
            return;
        }
        recorded.add(new RecordedPiece(section.getTexture(), section.getStartX(), section.getStartY(), section.getWidth(), section.getHeight()));
    }

    public static void recordRawIfActive(GameTexture texture, int startX, int startY, int width, int height) {
        if (!active || texture == null) {
            return;
        }
        recorded.add(new RecordedPiece(texture, startX, startY, width, height));
    }

    public static void startRecording() {
        recorded.clear();
        active = true;
    }

    public static List<RecordedPiece> stopRecording() {
        active = false;
        List<RecordedPiece> result = new ArrayList<>(recorded);
        recorded.clear();
        return result;
    }

    public static boolean isActive() {
        return active;
    }
}
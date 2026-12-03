package ColorMenu.modclass.tool;

import java.awt.Color;
import java.util.function.Consumer;
import necesse.engine.gameTool.GameTool;
import necesse.engine.gameTool.GameToolManager;
import necesse.engine.input.InputEvent;

public class EyedropperToolUtil {

    private static EyedropperGameTool activeTool;
    private static volatile long consumedFrame = -1L;

    public static void startEyedropper(Consumer<Color> onPicked, Runnable onCancelled) {
        ColorMenuToolUtil.endTools();
        PixelEditorToolUtil.endTools();
        VariantApplyToolUtil.endTools();
        EyedropperToolUtil.endTools();
        activeTool = new EyedropperGameTool(onPicked, onCancelled);
        GameToolManager.setGameTool((GameTool) activeTool);
    }

    public static void endTools() {
        if (activeTool != null) {
            GameToolManager.clearGameTool((GameTool) activeTool);
            activeTool = null;
        }
    }

    public static boolean isActive() {
        return activeTool != null;
    }

    public static void markConsumed(InputEvent event) {
        consumedFrame = event.frame;
    }

    public static boolean wasConsumed(InputEvent event) {
        return consumedFrame == event.frame;
    }
}

package ColorMenu.modclass.tool;

import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.gameTool.GameTool;
import necesse.engine.gameTool.GameToolManager;

public class PixelEditorToolUtil {

    private static PixelEditorGameTool editorTool;

    public static void startPixelEditorTool(ColorMenuForm menuForm) {
        ColorMenuToolUtil.endTools();
        PixelEditorToolUtil.endTools();
        EyedropperToolUtil.endTools();
        editorTool = new PixelEditorGameTool(menuForm);
        GameToolManager.setGameTool((GameTool) editorTool);
    }

    public static void endTools() {
        if (editorTool != null) {
            GameToolManager.clearGameTool((GameTool) editorTool);
            editorTool = null;
        }
    }
}
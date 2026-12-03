package ColorMenu.modclass.tool;

import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.gameTool.GameTool;
import necesse.engine.gameTool.GameToolManager;

public class ColorMenuRemoveToolUtil {

    private static ColorMenuRemoveGameTool removeTool;

    public static void startRemoveTool(ColorMenuForm menuForm) {
        ColorMenuToolUtil.endTools();
        PixelEditorToolUtil.endTools();
        VariantApplyToolUtil.endTools();
        ColorMenuRemoveToolUtil.endTools();
        ColorMenuCopyToolUtil.endTools();
        menuForm.setHidden(true);
        removeTool = new ColorMenuRemoveGameTool(menuForm);
        GameToolManager.setGameTool((GameTool) removeTool);
    }

    public static void endTools() {
        if (removeTool != null) {
            GameToolManager.clearGameTool((GameTool) removeTool);
            removeTool = null;
        }
    }
}
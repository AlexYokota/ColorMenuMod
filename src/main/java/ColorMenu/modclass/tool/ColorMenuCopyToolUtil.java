
package ColorMenu.modclass.tool;

import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.gameTool.GameTool;
import necesse.engine.gameTool.GameToolManager;

public class ColorMenuCopyToolUtil {

    private static ColorMenuCopyGameTool copyTool;

    public static void startCopyTool(ColorMenuForm menuForm) {
        ColorMenuToolUtil.endTools();
        PixelEditorToolUtil.endTools();
        VariantApplyToolUtil.endTools();
        ColorMenuRemoveToolUtil.endTools();
        ColorMenuCopyToolUtil.endTools();
        menuForm.setHidden(true);
        copyTool = new ColorMenuCopyGameTool(menuForm);
        GameToolManager.setGameTool((GameTool) copyTool);
    }

    public static void endTools() {
        if (copyTool != null) {
            GameToolManager.clearGameTool((GameTool) copyTool);
            copyTool = null;
        }
    }
}
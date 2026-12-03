package ColorMenu.modclass.tool;

import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.gameTool.GameTool;
import necesse.engine.gameTool.GameToolManager;

public class VariantApplyToolUtil {

    private static VariantApplyGameTool applyTool;

    public static void startApplyTool(ColorMenuForm menuForm, String variantName) {
        ColorMenuToolUtil.endTools();
        PixelEditorToolUtil.endTools();
        VariantApplyToolUtil.endTools();
        EyedropperToolUtil.endTools();
        menuForm.setHidden(true);
        applyTool = new VariantApplyGameTool(menuForm, variantName);
        GameToolManager.setGameTool((GameTool) applyTool);
    }

    public static void endTools() {
        if (applyTool != null) {
            GameToolManager.clearGameTool((GameTool) applyTool);
            applyTool = null;
        }
    }
}
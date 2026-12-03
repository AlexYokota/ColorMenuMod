package ColorMenu.modclass.tool;

import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.gameTool.GameTool;
import necesse.engine.gameTool.GameToolManager;

public class ColorMenuToolUtil {

    private static ColorMenuApplyGameTool applyTool;

    public static void startApplyTool(ColorMenuForm menuForm) {
        ColorMenuToolUtil.endTools();
        EyedropperToolUtil.endTools();
        menuForm.setHidden(true);
        applyTool = new ColorMenuApplyGameTool(menuForm);
        GameToolManager.setGameTool((GameTool) applyTool);
    }

    public static void endTools() {
        if (applyTool != null) {
            GameToolManager.clearGameTool((GameTool) applyTool);
            applyTool = null;
        }
    }

    public static int[] clampDragBounds(int startTileX, int startTileY, int endTileX, int endTileY, int maxSide) {
        int deltaX = endTileX - startTileX;
        if (deltaX > maxSide - 1) {
            deltaX = maxSide - 1;
        } else if (deltaX < -(maxSide - 1)) {
            deltaX = -(maxSide - 1);
        }
        int deltaY = endTileY - startTileY;
        if (deltaY > maxSide - 1) {
            deltaY = maxSide - 1;
        } else if (deltaY < -(maxSide - 1)) {
            deltaY = -(maxSide - 1);
        }
        int clampedEndX = startTileX + deltaX;
        int clampedEndY = startTileY + deltaY;
        return new int[]{
                Math.min(startTileX, clampedEndX),
                Math.min(startTileY, clampedEndY),
                Math.max(startTileX, clampedEndX),
                Math.max(startTileY, clampedEndY)
        };
    }
}
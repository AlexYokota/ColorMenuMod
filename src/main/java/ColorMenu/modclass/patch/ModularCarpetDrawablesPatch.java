package ColorMenu.modclass.patch;

import java.util.List;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.level.gameObject.ModularCarpetObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = ModularCarpetObject.class, name = "addLayerDrawables", arguments = {List.class, OrderableDrawables.class, Level.class, int.class, int.class, int.class, TickManager.class, GameCamera.class, PlayerMob.class})
public class ModularCarpetDrawablesPatch {

    @Advice.OnMethodExit
    public static void onExit(@Advice.This ModularCarpetObject carpet, @Advice.Argument(1) OrderableDrawables tileList, @Advice.Argument(2) Level level, @Advice.Argument(3) int layerID, @Advice.Argument(4) int tileX, @Advice.Argument(5) int tileY, @Advice.Argument(7) GameCamera camera) {
        CarpetRecolorSupport.addColoredOverlay(carpet, level, layerID, tileX, tileY, camera, tileList);
    }
}
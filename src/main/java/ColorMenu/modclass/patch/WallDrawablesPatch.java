package ColorMenu.modclass.patch;

import java.util.List;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.level.gameObject.WallObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = WallObject.class, name = "addDrawables", arguments = {List.class, OrderableDrawables.class, Level.class, int.class, int.class, TickManager.class, GameCamera.class, PlayerMob.class})
public class WallDrawablesPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This WallObject wallObject) {
        WallRecolorSupport.lockWall(wallObject);
    }

    @Advice.OnMethodExit
    public static void onExit(@Advice.This WallObject wallObject, @Advice.Argument(0) List<LevelSortedDrawable> list, @Advice.Argument(2) Level level, @Advice.Argument(3) int tileX, @Advice.Argument(4) int tileY, @Advice.Argument(5) TickManager tickManager, @Advice.Argument(6) GameCamera camera, @Advice.Argument(7) PlayerMob perspective) {
        try {
            WallRecolorSupport.addColoredOverlay(wallObject, level, tileX, tileY, tickManager, camera, perspective, list);
        } finally {
            WallRecolorSupport.unlockWall(wallObject);
        }
    }
}
package ColorMenu.modclass.patch;

import java.util.Collections;
import java.util.List;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = GameObject.class, name = "addLayerDrawables", arguments = {List.class, OrderableDrawables.class, Level.class, int.class, int.class, int.class, TickManager.class, GameCamera.class, PlayerMob.class})
public class ObjectLayerDrawablesContextPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This GameObject object, @Advice.Argument(2) Level level, @Advice.Argument(3) int layerID, @Advice.Argument(4) int tileX, @Advice.Argument(5) int tileY) {
        TileDrawContext.push(new TileDrawContext.Frame(level, tileX, tileY, Collections.singletonList(new TileDrawContext.Entry(object, layerID))));
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    public static void onExit() {
        TileDrawContext.pop();
    }
}
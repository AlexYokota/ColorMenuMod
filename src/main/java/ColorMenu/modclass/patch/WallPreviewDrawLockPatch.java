package ColorMenu.modclass.patch;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.level.gameObject.WallObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = WallObject.class, name = "drawPreview", arguments = {Level.class, int.class, int.class, int.class, float.class, PlayerMob.class, GameCamera.class})
public class WallPreviewDrawLockPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This WallObject wallObject) {
        WallRecolorSupport.lockWall(wallObject);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    public static void onExit(@Advice.This WallObject wallObject) {
        WallRecolorSupport.unlockWall(wallObject);
    }
}

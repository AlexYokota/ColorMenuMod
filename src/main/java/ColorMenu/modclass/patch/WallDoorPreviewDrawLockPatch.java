package ColorMenu.modclass.patch;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.level.gameObject.WallDoorObject;
import necesse.level.gameObject.WallObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = WallDoorObject.class, name = "drawPreview", arguments = {Level.class, int.class, int.class, int.class, float.class, PlayerMob.class, GameCamera.class})
public class WallDoorPreviewDrawLockPatch {

    @Advice.OnMethodEnter
    public static WallObject onEnter(@Advice.This WallDoorObject door) {
        WallObject wallObject = DoorRecolorSupport.getWallObject(door);
        if (wallObject != null) {
            WallRecolorSupport.lockWall(wallObject);
        }
        return wallObject;
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    public static void onExit(@Advice.Enter WallObject wallObject) {
        if (wallObject != null) {
            WallRecolorSupport.unlockWall(wallObject);
        }
    }
}

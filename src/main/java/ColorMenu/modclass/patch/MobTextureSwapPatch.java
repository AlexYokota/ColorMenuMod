package ColorMenu.modclass.patch;

import java.util.List;
import ColorMenu.modclass.itemmob.MobRecolorSupport;
import ColorMenu.modclass.itemmob.MobTextureAccess;
import ColorMenu.modclass.packet.PacketColorMenuMobRecolorRequest;
import ColorMenu.modclass.sync.MobRecolorClientCache;
import necesse.engine.GlobalData;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.state.MainGame;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = Mob.class, name = "addDrawables", arguments = {List.class, OrderableDrawables.class, OrderableDrawables.class, OrderableDrawables.class, Level.class, TickManager.class, GameCamera.class, PlayerMob.class})
public class MobTextureSwapPatch {

    @Advice.OnMethodEnter
    public static Object[] onEnter(@Advice.This Mob mob, @Advice.Argument(4) Level level) {
        if (level == null || level.isServer()) {
            return null;
        }
        if (MobTextureAccess.isDetecting()) {
            return null;
        }
        int uniqueID = mob.getUniqueID();
        if (!MobRecolorClientCache.hasRequested(uniqueID)) {
            MobRecolorClientCache.markRequested(uniqueID);
            if (GlobalData.getCurrentState() instanceof MainGame) {
                ((MainGame) GlobalData.getCurrentState()).getClient().network.sendPacket(new PacketColorMenuMobRecolorRequest(uniqueID));
            }
        }
        MobRecolorClientCache.Assignment assignment = MobRecolorClientCache.getAssignment(uniqueID);
        if (assignment == null) {
            return null;
        }
        return MobRecolorSupport.swapIn(mob, level, assignment);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    public static void onExit(@Advice.Enter Object[] swapState) {
        MobRecolorSupport.restore(swapState);
    }
}
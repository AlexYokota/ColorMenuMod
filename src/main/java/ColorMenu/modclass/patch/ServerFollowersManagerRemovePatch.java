package ColorMenu.modclass.patch;

import ColorMenu.modclass.sync.FollowerItemRegistry;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.itemAttacker.ServerFollowersManager;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = ServerFollowersManager.class, name = "removeFollower", arguments = {Mob.class, boolean.class, boolean.class})
public class ServerFollowersManagerRemovePatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.Argument(0) Mob mob) {
        FollowerItemRegistry.remove(mob);
    }
}
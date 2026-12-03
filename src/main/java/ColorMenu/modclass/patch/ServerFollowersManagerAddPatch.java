package ColorMenu.modclass.patch;

import java.util.function.BiConsumer;
import java.util.function.Function;
import ColorMenu.modclass.sync.FollowerItemRegistry;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.itemAttacker.FollowPosition;
import necesse.entity.mobs.itemAttacker.ItemAttackerMob;
import necesse.entity.mobs.itemAttacker.ServerFollowersManager;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = ServerFollowersManager.class, name = "addFollower", arguments = {String.class, Mob.class, FollowPosition.class, String.class, Function.class, Function.class, BiConsumer.class, boolean.class})
public class ServerFollowersManagerAddPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.Argument(1) Mob mob) {
        FollowerItemRegistry.registerIfPending(mob);
    }
}
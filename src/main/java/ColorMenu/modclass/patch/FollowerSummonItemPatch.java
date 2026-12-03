package ColorMenu.modclass.patch;

import ColorMenu.modclass.sync.FollowerItemRegistry;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.network.gameNetworkData.GNDItemMap;
import necesse.entity.mobs.PlayerMob;
import necesse.entity.mobs.itemAttacker.ItemAttackerMob;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.placeableItem.followerSummonItem.FollowerSummonPlaceableItem;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = FollowerSummonPlaceableItem.class, name = "summonServerMob", arguments = {Level.class, ItemAttackerMob.class, InventoryItem.class, GNDItemMap.class})
public class FollowerSummonItemPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.Argument(1) ItemAttackerMob attackerMob, @Advice.Argument(2) InventoryItem item) {
        FollowerItemRegistry.beginPendingSummon(attackerMob instanceof PlayerMob ? (PlayerMob) attackerMob : null, item);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    public static void onExit() {
        FollowerItemRegistry.clearPendingSummonAddress();
    }
}
package ColorMenu.modclass.patch;

import ColorMenu.modclass.itemmob.ItemHoldTextureSwapSupport;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = Item.class, name = "holdsItem", arguments = {InventoryItem.class, PlayerMob.class})
public class ItemHoldsItemSwapPatch {

    @Advice.OnMethodEnter
    public static Object[] onEnter(@Advice.This Item item, @Advice.Argument(0) InventoryItem inventoryItem) {
        return ItemHoldTextureSwapSupport.swapIn(item, inventoryItem);
    }

    @Advice.OnMethodExit
    public static void onExit(@Advice.Enter Object[] swapState) {
        ItemHoldTextureSwapSupport.restore(swapState);
    }
}
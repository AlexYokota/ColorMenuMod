package ColorMenu.modclass.patch;

import ColorMenu.modclass.itemmob.ItemHoldTextureSwapSupport;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.MaskShaderOptions;
import necesse.entity.mobs.PlayerMob;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import necesse.level.maps.Level;
import necesse.level.maps.light.GameLight;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = Item.class, name = "getHoldItemDrawOptions", arguments = {InventoryItem.class, Level.class, PlayerMob.class, int.class, int.class, int.class, int.class, int.class, int.class, boolean.class, boolean.class, GameLight.class, boolean.class, int.class, float.class, MaskShaderOptions.class})
public class ItemHoldDrawOptionsSwapPatch {

    @Advice.OnMethodEnter
    public static Object[] onEnter(@Advice.This Item item, @Advice.Argument(0) InventoryItem inventoryItem) {
        return ItemHoldTextureSwapSupport.swapIn(item, inventoryItem);
    }

    @Advice.OnMethodExit
    public static void onExit(@Advice.Enter Object[] swapState) {
        ItemHoldTextureSwapSupport.restore(swapState);
    }
}
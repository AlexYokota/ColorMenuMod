package ColorMenu.modclass.patch;

import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import ColorMenu.modclass.itemmob.ItemMobRecolorTarget;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.armorItem.ChestArmorItem;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = ChestArmorItem.class, name = "getArmorRightArmsTexture", arguments = {InventoryItem.class, Level.class, PlayerMob.class, InventoryItem.class, InventoryItem.class, InventoryItem.class})
public class ChestArmorRightArmsTexturePatch {

    @Advice.OnMethodExit
    public static void onExit(@Advice.Argument(0) InventoryItem item, @Advice.Return(readOnly = false) GameTexture returnValue) {
        if (returnValue == null) {
            return;
        }
        GameTexture recolored = ItemInstanceRecolorSupport.resolveDisplayTexture(item, ItemMobRecolorTarget.ROLE_ARMOR_RIGHT_ARMS, returnValue);
        if (recolored != null) {
            returnValue = recolored;
        }
    }
}
package ColorMenu.modclass.patch;

import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import ColorMenu.modclass.itemmob.ItemMobRecolorTarget;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.armorItem.ChestArmorItem;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = ChestArmorItem.class, name = "getFrontArmorRightArmsTexture", arguments = {InventoryItem.class, PlayerMob.class})
public class ChestArmorFrontRightArmsTexturePatch {

    @Advice.OnMethodExit
    public static void onExit(@Advice.Argument(0) InventoryItem item, @Advice.Return(readOnly = false) GameTexture returnValue) {
        if (returnValue == null) {
            return;
        }
        GameTexture recolored = ItemInstanceRecolorSupport.resolveDisplayTexture(item, ItemMobRecolorTarget.ROLE_ARMOR_FRONT_RIGHT_ARMS, returnValue);
        if (recolored != null) {
            returnValue = recolored;
        }
    }
}
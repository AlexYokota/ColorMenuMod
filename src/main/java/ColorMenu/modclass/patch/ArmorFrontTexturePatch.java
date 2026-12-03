package ColorMenu.modclass.patch;

import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import ColorMenu.modclass.itemmob.ItemInstanceRecolorTarget;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.armorItem.ArmorItem;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = ArmorItem.class, name = "getFrontArmorTexture", arguments = {InventoryItem.class, PlayerMob.class})
public class ArmorFrontTexturePatch {

    @Advice.OnMethodExit
    public static void onExit(@Advice.Argument(0) InventoryItem item, @Advice.Return(readOnly = false) GameTexture returnValue) {
        if (returnValue == null) {
            return;
        }
        GameTexture recolored = ItemInstanceRecolorSupport.resolveDisplayTexture(item, ItemInstanceRecolorTarget.ROLE_ARMOR_FRONT, returnValue);
        if (recolored != null) {
            returnValue = recolored;
        }
    }
}
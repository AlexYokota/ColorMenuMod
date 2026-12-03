package ColorMenu.modclass.patch;

import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import ColorMenu.modclass.itemmob.ItemMobRecolorTarget;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTexture.GameSprite;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = Item.class, name = "getAttackSprite", arguments = {InventoryItem.class, PlayerMob.class})
public class ItemAttackSpritePatch {

    @Advice.OnMethodExit
    public static void onExit(@Advice.Argument(0) InventoryItem item, @Advice.Return(readOnly = false) GameSprite returnValue) {
        if (returnValue == null) {
            return;
        }
        GameTexture recolored = ItemInstanceRecolorSupport.resolveDisplayTexture(item, ItemMobRecolorTarget.ROLE_ITEM_ATTACK, returnValue.texture);
        if (recolored != null) {
            returnValue = new GameSprite(recolored, returnValue.spriteX, returnValue.spriteY, returnValue.spriteWidth, returnValue.spriteHeight, returnValue.width, returnValue.height, returnValue.mirrorX, returnValue.mirrorY);
        }
    }
}
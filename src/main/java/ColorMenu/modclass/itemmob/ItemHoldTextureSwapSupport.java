package ColorMenu.modclass.itemmob;

import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;

public class ItemHoldTextureSwapSupport {

    public static Object[] swapIn(Item item, InventoryItem inventoryItem) {
        if (item == null || inventoryItem == null) {
            return null;
        }
        GameTexture original = ItemTextureAccess.getHoldTexture(item);
        if (original == null) {
            return null;
        }
        GameTexture recolored = ItemInstanceRecolorSupport.resolveDisplayTexture(inventoryItem, ItemMobRecolorTarget.ROLE_ITEM_HOLD, original);
        if (recolored == null) {
            return null;
        }
        ItemTextureAccess.setHoldTexture(item, recolored);
        return new Object[]{item, original};
    }

    public static void restore(Object[] swapState) {
        if (swapState == null) {
            return;
        }
        Item item = (Item) swapState[0];
        GameTexture original = (GameTexture) swapState[1];
        ItemTextureAccess.setHoldTexture(item, original);
    }
}
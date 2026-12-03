package ColorMenu.modclass.itemmob;

import necesse.inventory.InventorySlot;
import necesse.inventory.PlayerInventory;

public class ItemInventorySlotAddress {

    public final int inventoryID;
    public final int slot;

    private ItemInventorySlotAddress(int inventoryID, int slot) {
        this.inventoryID = inventoryID;
        this.slot = slot;
    }

    public static ItemInventorySlotAddress resolve(InventorySlot slot) {
        if (slot == null || !(slot.inventory instanceof PlayerInventory)) {
            return null;
        }
        PlayerInventory playerInventory = (PlayerInventory) slot.inventory;
        return new ItemInventorySlotAddress(playerInventory.getInventoryID(), slot.slot);
    }
}
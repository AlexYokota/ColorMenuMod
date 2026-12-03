package ColorMenu.modclass.sync;

import java.awt.Color;
import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import necesse.engine.network.server.ServerClient;
import necesse.inventory.InventoryItem;
import necesse.inventory.PlayerInventory;

public class ColorMenuItemSyncManager {

    public static void onQuickColorSet(ServerClient client, int inventoryID, int slot, String role, Color[] colors) {
        InventoryItem item = resolveItem(client, inventoryID, slot);
        if (item == null) {
            return;
        }
        ItemInstanceRecolorSupport.applyQuickColors(item, role, colors);
        ColorMenuMobSyncManager.pushIfMobBodyRole(client, item, inventoryID, slot, role);
        markDirty(client, inventoryID, slot);
    }

    public static void onVariantApply(ServerClient client, int inventoryID, int slot, String role, Color[] colors, String variantName) {
        InventoryItem item = resolveItem(client, inventoryID, slot);
        if (item == null) {
            return;
        }
        ItemInstanceRecolorSupport.applyPaintedRegions(item, role, colors, variantName);
        ColorMenuMobSyncManager.pushIfMobBodyRole(client, item, inventoryID, slot, role);
        markDirty(client, inventoryID, slot);
    }

    public static void onRevert(ServerClient client, int inventoryID, int slot, String role) {
        InventoryItem item = resolveItem(client, inventoryID, slot);
        if (item == null) {
            return;
        }
        ItemInstanceRecolorSupport.revertRoleToDefault(item, role);
        ColorMenuMobSyncManager.pushIfMobBodyRole(client, item, inventoryID, slot, role);
        markDirty(client, inventoryID, slot);
    }

    private static InventoryItem resolveItem(ServerClient client, int inventoryID, int slot) {
        PlayerInventory inventory = resolveInventory(client, inventoryID);
        if (inventory == null) {
            return null;
        }
        return inventory.getItem(slot);
    }

    private static void markDirty(ServerClient client, int inventoryID, int slot) {
        PlayerInventory inventory = resolveInventory(client, inventoryID);
        if (inventory == null) {
            return;
        }
        inventory.markDirty(slot);
    }

    private static PlayerInventory resolveInventory(ServerClient client, int inventoryID) {
        if (client.playerMob == null) {
            return null;
        }
        return client.playerMob.getInv().getInventoryByID(inventoryID);
    }
}
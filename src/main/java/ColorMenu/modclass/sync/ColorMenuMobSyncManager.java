package ColorMenu.modclass.sync;

import java.awt.Color;
import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import ColorMenu.modclass.itemmob.ItemInventorySlotAddress;
import ColorMenu.modclass.itemmob.ItemMobRecolorTarget;
import necesse.engine.network.NetworkClient;
import necesse.engine.network.server.ServerClient;
import necesse.engine.util.GameUtils;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.PlayerMob;
import necesse.inventory.InventoryItem;
import necesse.inventory.PlayerInventory;
import necesse.inventory.PlayerInventoryManager;
import necesse.level.maps.Level;

public class ColorMenuMobSyncManager {

    private static final Color[] EMPTY_COLORS = new Color[0];

    public static void onRecolorRequest(ServerClient client, int uniqueID) {
        if (client.playerMob == null) {
            return;
        }
        Level level = client.playerMob.getLevel();
        if (level == null) {
            return;
        }
        Mob mob = GameUtils.getLevelMob(uniqueID, level);
        if (mob == null) {
            return;
        }
        ServerClient owner = resolveOwner(mob);
        if (owner == null || owner.playerMob == null) {
            ColorMenuReliableDeliveryManager.sendMobRecolorPush(client, uniqueID, EMPTY_COLORS, "");
            return;
        }
        InventoryItem sourceItem = resolveSourceItem(owner.playerMob, mob);
        if (sourceItem == null) {
            ColorMenuReliableDeliveryManager.sendMobRecolorPush(client, uniqueID, EMPTY_COLORS, "");
            return;
        }
        Color[] colors = ItemInstanceRecolorSupport.getStoredColors(sourceItem, ItemMobRecolorTarget.ROLE_MOB_BODY);
        if (!ItemInstanceRecolorSupport.hasAnyColor(colors)) {
            ColorMenuReliableDeliveryManager.sendMobRecolorPush(client, uniqueID, EMPTY_COLORS, "");
            return;
        }
        String variantName = ItemInstanceRecolorSupport.getStoredVariant(sourceItem, ItemMobRecolorTarget.ROLE_MOB_BODY);
        ColorMenuReliableDeliveryManager.sendMobRecolorPush(client, uniqueID, colors, variantName == null ? "" : variantName);
    }

    public static void pushIfMobBodyRole(ServerClient client, InventoryItem item, int inventoryID, int slot, String role) {
        if (!ItemMobRecolorTarget.ROLE_MOB_BODY.equals(role) || client.playerMob == null || item == null) {
            return;
        }
        Mob mount = client.playerMob.getMount();
        if (mount != null && client.playerMob.getInv().equipment.getSelectedEquipmentSlot(PlayerInventoryManager.EQUIPMENT_MOUNT_SLOT).getItem() == item) {
            pushColorsFor(client, mount, item);
            return;
        }
        Mob followerMob = FollowerItemRegistry.findMobForAddress(inventoryID, slot);
        if (followerMob != null && resolveOwner(followerMob) == client) {
            pushColorsFor(client, followerMob, item);
        }
    }

    private static void pushColorsFor(ServerClient client, Mob mob, InventoryItem item) {
        Color[] colors = ItemInstanceRecolorSupport.getStoredColors(item, ItemMobRecolorTarget.ROLE_MOB_BODY);
        if (!ItemInstanceRecolorSupport.hasAnyColor(colors)) {
            ColorMenuReliableDeliveryManager.sendMobRecolorPush(client, mob.getUniqueID(), EMPTY_COLORS, "");
            return;
        }
        String variantName = ItemInstanceRecolorSupport.getStoredVariant(item, ItemMobRecolorTarget.ROLE_MOB_BODY);
        ColorMenuReliableDeliveryManager.sendMobRecolorPush(client, mob.getUniqueID(), colors, variantName == null ? "" : variantName);
    }

    private static InventoryItem resolveSourceItem(PlayerMob owner, Mob mob) {
        if (owner.getMount() == mob) {
            return owner.getInv().equipment.getSelectedEquipmentSlot(PlayerInventoryManager.EQUIPMENT_MOUNT_SLOT).getItem();
        }
        ItemInventorySlotAddress address = FollowerItemRegistry.get(mob);
        if (address == null) {
            return null;
        }
        PlayerInventory inventory = owner.getInv().getInventoryByID(address.inventoryID);
        return inventory == null ? null : inventory.getItem(address.slot);
    }

    private static ServerClient resolveOwner(Mob mob) {
        Mob rider = mob.getRider();
        if (rider != null && rider.isPlayer) {
            NetworkClient riderClient = ((PlayerMob) rider).getNetworkClient();
            if (riderClient != null && riderClient.isServer()) {
                return riderClient.getServerClient();
            }
        }
        NetworkClient followingClient = mob.getFollowingClient();
        if (followingClient != null && followingClient.isServer()) {
            return followingClient.getServerClient();
        }
        return null;
    }
}
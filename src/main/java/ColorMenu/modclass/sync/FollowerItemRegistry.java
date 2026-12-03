package ColorMenu.modclass.sync;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import ColorMenu.modclass.itemmob.ItemInventorySlotAddress;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.PlayerMob;
import necesse.inventory.InventoryItem;
import necesse.inventory.InventorySlot;

public class FollowerItemRegistry {

    private static final Map<Mob, ItemInventorySlotAddress> addressByMob = Collections.synchronizedMap(new IdentityHashMap<>());
    private static final ThreadLocal<ItemInventorySlotAddress> pendingSummonAddress = new ThreadLocal<>();

    public static void beginPendingSummon(PlayerMob attackerMob, InventoryItem item) {
        if (attackerMob == null || item == null) {
            pendingSummonAddress.remove();
            return;
        }
        InventorySlot foundSlot = null;
        Iterator<InventorySlot> iterator = attackerMob.getInv().streamInventorySlots(false, false, false, false).iterator();
        while (iterator.hasNext()) {
            InventorySlot slot = iterator.next();
            if (slot.getItem() == item) {
                foundSlot = slot;
                break;
            }
        }
        pendingSummonAddress.set(ItemInventorySlotAddress.resolve(foundSlot));
    }

    public static void clearPendingSummonAddress() {
        pendingSummonAddress.remove();
    }

    public static void registerIfPending(Mob mob) {
        ItemInventorySlotAddress address = pendingSummonAddress.get();
        if (address != null && mob != null) {
            addressByMob.put(mob, address);
        }
    }

    public static ItemInventorySlotAddress get(Mob mob) {
        return mob == null ? null : addressByMob.get(mob);
    }

    public static Mob findMobForAddress(int inventoryID, int slot) {
        synchronized (addressByMob) {
            for (Map.Entry<Mob, ItemInventorySlotAddress> entry : addressByMob.entrySet()) {
                ItemInventorySlotAddress address = entry.getValue();
                if (address != null && address.inventoryID == inventoryID && address.slot == slot) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }

    public static void remove(Mob mob) {
        if (mob != null) {
            addressByMob.remove(mob);
        }
    }
}
package ColorMenu.modclass.sync;

import java.awt.Color;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import ColorMenu.modclass.color.TileColorKey;
import ColorMenu.modclass.packet.PacketColorMenuMobRecolorPush;
import ColorMenu.modclass.packet.PacketColorMenuTileColorPush;
import ColorMenu.modclass.packet.PacketColorMenuTileColorSyncChunk;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignPush;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignSyncChunk;
import ColorMenu.modclass.packet.PacketColorMenuVariantContentPush;
import ColorMenu.modclass.packet.PacketColorMenuWorldContext;
import necesse.engine.network.Packet;
import necesse.engine.network.server.ServerClient;

public class ColorMenuReliableDeliveryManager {

    private static final long RESEND_INTERVAL_MS = 1200L;
    private static final int MAX_ATTEMPTS = 5;
    private static final long TICK_INTERVAL_MS = 500L;

    private static final AtomicLong deliveryIDCounter = new AtomicLong();
    private static final Map<ServerClient, Map<String, PendingDelivery>> pending = new HashMap<>();
    private static volatile boolean tickingStarted = false;

    private static class PendingDelivery {
        final long deliveryID;
        final Packet packet;
        long lastSentTime;
        int attempts;

        PendingDelivery(long deliveryID, Packet packet, long lastSentTime) {
            this.deliveryID = deliveryID;
            this.packet = packet;
            this.lastSentTime = lastSentTime;
            this.attempts = 1;
        }
    }

    public static void sendTileColorPush(ServerClient client, TileColorKey key, Color[] colors) {
        long deliveryID = deliveryIDCounter.incrementAndGet();
        Packet packet = new PacketColorMenuTileColorPush(deliveryID, key, colors);
        send(client, "tile:" + key.toSaveLine(), deliveryID, packet);
    }

    public static void sendVariantAssignPush(ServerClient client, String pieceAddress, String variantName) {
        long deliveryID = deliveryIDCounter.incrementAndGet();
        Packet packet = new PacketColorMenuVariantAssignPush(deliveryID, pieceAddress, variantName);
        send(client, "variant:" + pieceAddress, deliveryID, packet);
    }

    public static void sendTileColorSyncChunk(ServerClient client, int chunkIndex, List<TileColorKey> keys, List<Color[]> colors) {
        long deliveryID = deliveryIDCounter.incrementAndGet();
        Packet packet = new PacketColorMenuTileColorSyncChunk(deliveryID, keys, colors);
        send(client, "tilechunk:" + chunkIndex, deliveryID, packet);
    }

    public static void sendVariantAssignSyncChunk(ServerClient client, int chunkIndex, List<String> addresses, List<String> variants) {
        long deliveryID = deliveryIDCounter.incrementAndGet();
        Packet packet = new PacketColorMenuVariantAssignSyncChunk(deliveryID, addresses, variants);
        send(client, "variantchunk:" + chunkIndex, deliveryID, packet);
    }

    public static void sendMobRecolorPush(ServerClient client, int uniqueID, Color[] colors, String variantName) {
        long deliveryID = deliveryIDCounter.incrementAndGet();
        Packet packet = new PacketColorMenuMobRecolorPush(deliveryID, uniqueID, colors, variantName);
        send(client, "mob:" + uniqueID, deliveryID, packet);
    }

    public static void sendWorldContext(ServerClient client, String worldKey) {
        long deliveryID = deliveryIDCounter.incrementAndGet();
        Packet packet = new PacketColorMenuWorldContext(deliveryID, worldKey);
        send(client, "worldcontext", deliveryID, packet);
    }

    public static void sendVariantContentPush(ServerClient client, String variantName, String ownerAddress, byte[] pngBytes) {
        long deliveryID = deliveryIDCounter.incrementAndGet();
        Packet packet = new PacketColorMenuVariantContentPush(deliveryID, variantName, ownerAddress, pngBytes);
        send(client, "variantcontent:" + variantName, deliveryID, packet);
    }

    private static void send(ServerClient client, String slot, long deliveryID, Packet packet) {
        Map<String, PendingDelivery> clientPending = pending.computeIfAbsent(client, c -> new HashMap<>());
        clientPending.put(slot, new PendingDelivery(deliveryID, packet, System.currentTimeMillis()));
        client.sendPacket(packet);
    }

    public static void onAck(ServerClient client, long deliveryID) {
        Map<String, PendingDelivery> clientPending = pending.get(client);
        if (clientPending == null) {
            return;
        }
        Iterator<Map.Entry<String, PendingDelivery>> iterator = clientPending.entrySet().iterator();
        while (iterator.hasNext()) {
            PendingDelivery delivery = iterator.next().getValue();
            if (delivery.deliveryID == deliveryID) {
                iterator.remove();
                break;
            }
        }
    }

    public static void clear(ServerClient client) {
        pending.remove(client);
    }

    private static void tick() {
        if (pending.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<ServerClient, Map<String, PendingDelivery>> clientEntry : pending.entrySet()) {
            ServerClient client = clientEntry.getKey();
            Iterator<Map.Entry<String, PendingDelivery>> iterator = clientEntry.getValue().entrySet().iterator();
            while (iterator.hasNext()) {
                PendingDelivery delivery = iterator.next().getValue();
                if (now - delivery.lastSentTime < RESEND_INTERVAL_MS) {
                    continue;
                }
                if (delivery.attempts >= MAX_ATTEMPTS) {
                    iterator.remove();
                    System.out.println("ColorMenu debug: giving up on delivering a sync update to " + client.getName() + " after " + MAX_ATTEMPTS + " attempts");
                    System.out.flush();
                    continue;
                }
                delivery.lastSentTime = now;
                ++delivery.attempts;
                client.sendPacket(delivery.packet);
            }
        }
    }

    public static synchronized void startTicking() {
        if (tickingStarted) {
            return;
        }
        tickingStarted = true;
        Thread tickThread = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(TICK_INTERVAL_MS);
                } catch (InterruptedException e) {
                    return;
                }
                tick();
            }
        }, "ColorMenu-DeliveryRetry");
        tickThread.setDaemon(true);
        tickThread.start();
    }
}
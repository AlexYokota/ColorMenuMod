package ColorMenu.modclass.sync;

import ColorMenu.modclass.color.RegionVariantStore;
import ColorMenu.modclass.packet.PacketColorMenuVariantContentRemove;
import ColorMenu.modclass.packet.PacketColorMenuVariantContentUpload;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;
import necesse.gfx.gameTexture.GameTexture;

public class RegionVariantSyncManager {

    public static void upload(Client client, String variantName, String ownerAddress) {
        if (client == null) {
            return;
        }
        GameTexture encoded = RegionVariantStore.get(variantName);
        if (encoded == null) {
            return;
        }
        byte[] pngBytes = encoded.encodeTextureToPNGBytes();
        client.network.sendPacket(new PacketColorMenuVariantContentUpload(variantName, ownerAddress == null ? "" : ownerAddress, pngBytes));
    }

    public static void requestRemoval(Client client, String variantName) {
        if (client == null) {
            return;
        }
        client.network.sendPacket(new PacketColorMenuVariantContentRemove(variantName));
    }

    public static void onUpload(Server server, ServerClient client, String variantName, String ownerAddress, byte[] pngBytes) {
        if (!decodeAndSave(variantName, ownerAddress, pngBytes)) {
            return;
        }
        for (ServerClient other : server.getClients()) {
            if (other == client) {
                continue;
            }
            pushTo(other, variantName, ownerAddress, pngBytes);
        }
    }

    public static void onRemove(Server server, ServerClient client, String variantName) {
        RegionVariantStore.remove(variantName);
    }

    public static void onContentReceived(String variantName, String ownerAddress, byte[] pngBytes) {
        decodeAndSave(variantName, ownerAddress, pngBytes);
    }

    public static void pushTo(ServerClient target, String variantName, String ownerAddress, byte[] pngBytes) {
        ColorMenuReliableDeliveryManager.sendVariantContentPush(target, variantName, ownerAddress, pngBytes);
    }

    public static void sendInitialVariantContentSync(Server server, ServerClient client) {
        for (String variantName : RegionVariantStore.list()) {
            GameTexture encoded = RegionVariantStore.get(variantName);
            if (encoded == null) {
                continue;
            }
            String ownerAddress = RegionVariantStore.getOwner(variantName);
            pushTo(client, variantName, ownerAddress == null ? "" : ownerAddress, encoded.encodeTextureToPNGBytes());
        }
    }

    private static boolean decodeAndSave(String variantName, String ownerAddress, byte[] pngBytes) {
        try {
            GameTexture encoded = new GameTexture(variantName + " regionvariant", pngBytes).flippedY();
            RegionVariantStore.save(variantName, encoded, ownerAddress.isEmpty() ? null : ownerAddress);
            return true;
        } catch (Exception e) {
            System.out.println("ColorMenu debug: failed to decode incoming region variant " + variantName + ": " + e);
            System.out.flush();
            return false;
        }
    }
}
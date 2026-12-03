package ColorMenu.modclass.sync;

import java.awt.Color;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ColorMenu.modclass.color.ColorMenuServerConfig;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.TileColorKey;
import ColorMenu.modclass.color.TileColorWorldContext;
import necesse.engine.commands.PermissionLevel;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class ColorMenuSyncManager {

    private static final int TILE_COLOR_CHUNK_SIZE = 40;
    private static final int VARIANT_ASSIGN_CHUNK_SIZE = 100;
    private static final Color[] EMPTY_COLORS = new Color[0];
    private static final PermissionLevel ALL_INSTANCES_MIN_PERMISSION = PermissionLevel.MODERATOR;

    public static void onTileColorSet(Server server, ServerClient client, TileColorKey key, Color[] colors) {
        ColorMenuWorldData.ensure(server);
        key = TileColorWorldContext.restampKey(key, TileColorWorldContext.canonicalFor(server));
        int characterID = client.getCharacterUniqueID();
        boolean fallbackChanged = TileColorOwnershipRegistry.set(key, characterID, colors);
        pushTileColorResolution(server, key, client, fallbackChanged);
    }

    public static void onTileColorRemove(Server server, ServerClient client, TileColorKey key) {
        ColorMenuWorldData.ensure(server);
        key = TileColorWorldContext.restampKey(key, TileColorWorldContext.canonicalFor(server));
        int characterID = client.getCharacterUniqueID();
        boolean fallbackChanged = TileColorOwnershipRegistry.remove(key, characterID);
        pushTileColorResolution(server, key, client, fallbackChanged);
    }

    private static void pushTileColorResolution(Server server, TileColorKey key, ServerClient actingClient, boolean fallbackChanged) {
        pushTileColorTo(key, actingClient);
        if (!fallbackChanged) {
            return;
        }
        boolean override = ColorMenuServerConfig.multiplayerColorOverride;
        for (ServerClient other : server.getClients()) {
            if (other == actingClient) {
                continue;
            }
            if (!override && TileColorOwnershipRegistry.hasOwnEntry(key, other.getCharacterUniqueID())) {
                continue;
            }
            pushTileColorTo(key, other);
        }
    }

    private static void pushTileColorTo(TileColorKey key, ServerClient target) {
        Color[] resolved = TileColorOwnershipRegistry.resolveFor(key, target.getCharacterUniqueID());
        ColorMenuReliableDeliveryManager.sendTileColorPush(target, key, resolved == null ? EMPTY_COLORS : resolved);
    }

    public static void onVariantAssignSet(Server server, ServerClient client, String pieceAddress, String variantName) {
        ColorMenuWorldData.ensure(server);
        pieceAddress = TileColorWorldContext.restampAddress(pieceAddress, TileColorWorldContext.canonicalFor(server));
        if (!hasAllInstancesPermission(client, pieceAddress)) {
            return;
        }
        int characterID = client.getCharacterUniqueID();
        boolean fallbackChanged = PieceVariantOwnershipRegistry.set(pieceAddress, characterID, variantName);
        pushVariantAssignResolution(server, pieceAddress, client, fallbackChanged);
    }

    public static void onVariantAssignRemove(Server server, ServerClient client, String pieceAddress) {
        ColorMenuWorldData.ensure(server);
        pieceAddress = TileColorWorldContext.restampAddress(pieceAddress, TileColorWorldContext.canonicalFor(server));
        if (!hasAllInstancesPermission(client, pieceAddress)) {
            return;
        }
        int characterID = client.getCharacterUniqueID();
        boolean fallbackChanged = PieceVariantOwnershipRegistry.remove(pieceAddress, characterID);
        pushVariantAssignResolution(server, pieceAddress, client, fallbackChanged);
    }

    private static boolean hasAllInstancesPermission(ServerClient client, String pieceAddress) {
        PixelPieceKey key = PixelPieceKey.fromAddressString(pieceAddress);
        if (key == null || key.scope != PixelPieceKey.Scope.ALL_INSTANCES) {
            return true;
        }
        return client.getPermissionLevel().getLevel() >= ALL_INSTANCES_MIN_PERMISSION.getLevel();
    }

    private static void pushVariantAssignResolution(Server server, String pieceAddress, ServerClient actingClient, boolean fallbackChanged) {
        pushVariantAssignTo(pieceAddress, actingClient);
        if (!fallbackChanged) {
            return;
        }
        for (ServerClient other : server.getClients()) {
            if (other == actingClient) {
                continue;
            }
            pushVariantAssignTo(pieceAddress, other);
        }
    }

    private static void pushVariantAssignTo(String pieceAddress, ServerClient target) {
        String resolved = PieceVariantOwnershipRegistry.resolveFor(pieceAddress, target.getCharacterUniqueID());
        ColorMenuReliableDeliveryManager.sendVariantAssignPush(target, pieceAddress, resolved == null ? "" : resolved);
    }

    public static void sendInitialSync(Server server, ServerClient client) {
        ColorMenuWorldData.ensure(server);
        String canonicalWorldKey = TileColorWorldContext.canonicalFor(server);
        ColorMenuReliableDeliveryManager.sendWorldContext(client, canonicalWorldKey);
        RegionVariantSyncManager.sendInitialVariantContentSync(server, client);
        int characterID = client.getCharacterUniqueID();
        sendInitialTileColorSync(client, characterID);
        sendInitialVariantAssignSync(client, characterID);
    }

    private static void sendInitialTileColorSync(ServerClient client, int characterID) {
        List<TileColorKey> keys = new ArrayList<>();
        List<Color[]> values = new ArrayList<>();
        int chunkIndex = 0;
        for (Map.Entry<TileColorKey, LinkedHashMap<Integer, Color[]>> entry : TileColorOwnershipRegistry.getAllEntries().entrySet()) {
            Color[] resolved = TileColorOwnershipRegistry.resolveFor(entry.getKey(), characterID);
            if (resolved == null) {
                continue;
            }
            keys.add(entry.getKey());
            values.add(resolved);
            if (keys.size() >= TILE_COLOR_CHUNK_SIZE) {
                ColorMenuReliableDeliveryManager.sendTileColorSyncChunk(client, chunkIndex++, new ArrayList<>(keys), new ArrayList<>(values));
                keys.clear();
                values.clear();
            }
        }
        if (!keys.isEmpty()) {
            ColorMenuReliableDeliveryManager.sendTileColorSyncChunk(client, chunkIndex, keys, values);
        }
    }

    private static void sendInitialVariantAssignSync(ServerClient client, int characterID) {
        List<String> addresses = new ArrayList<>();
        List<String> variants = new ArrayList<>();
        int chunkIndex = 0;
        for (Map.Entry<String, LinkedHashMap<Integer, String>> entry : PieceVariantOwnershipRegistry.getAllEntries().entrySet()) {
            String resolved = PieceVariantOwnershipRegistry.resolveFor(entry.getKey(), characterID);
            if (resolved == null) {
                continue;
            }
            addresses.add(entry.getKey());
            variants.add(resolved);
            if (addresses.size() >= VARIANT_ASSIGN_CHUNK_SIZE) {
                ColorMenuReliableDeliveryManager.sendVariantAssignSyncChunk(client, chunkIndex++, new ArrayList<>(addresses), new ArrayList<>(variants));
                addresses.clear();
                variants.clear();
            }
        }
        if (!addresses.isEmpty()) {
            ColorMenuReliableDeliveryManager.sendVariantAssignSyncChunk(client, chunkIndex, addresses, variants);
        }
    }
}
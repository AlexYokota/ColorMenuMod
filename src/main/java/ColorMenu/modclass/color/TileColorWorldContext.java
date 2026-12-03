package ColorMenu.modclass.color;

import necesse.engine.network.server.Server;
import necesse.level.maps.Level;

public class TileColorWorldContext {

    private static String overrideWorldKey;

    public static void setOverrideWorldKey(String worldKey) {
        overrideWorldKey = worldKey;
    }

    public static String getWorldKey(Level level) {
        if (overrideWorldKey != null) {
            return overrideWorldKey;
        }
        return "default";
    }

    public static String canonicalFor(Server server) {
        return "w" + Long.toHexString(server.world.worldEntity.getUniqueID());
    }

    public static TileColorKey restampKey(TileColorKey key, String canonicalWorldKey) {
        if (key.worldKey.equals(canonicalWorldKey)) {
            return key;
        }
        return new TileColorKey(canonicalWorldKey, key.levelStringID, key.objectStringID, key.layerID, key.tileX, key.tileY);
    }

    public static String restampAddress(String pieceAddress, String canonicalWorldKey) {
        PixelPieceKey key = PixelPieceKey.fromAddressString(pieceAddress);
        if (key == null || key.scope != PixelPieceKey.Scope.THIS_INSTANCE) {
            return pieceAddress;
        }
        if (canonicalWorldKey.equals(key.worldKey)) {
            return pieceAddress;
        }
        return PixelPieceKey.thisInstance(key.objectStringID, key.pieceAddress, canonicalWorldKey, key.levelStringID, key.tileX, key.tileY).toAddressString();
    }
}
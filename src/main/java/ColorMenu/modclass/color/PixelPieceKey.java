package ColorMenu.modclass.color;

import java.util.Objects;

public class PixelPieceKey {

    public enum Scope {
        ALL_INSTANCES,
        THIS_INSTANCE
    }

    public final String objectStringID;
    public final String pieceAddress;
    public final Scope scope;
    public final String worldKey;
    public final String levelStringID;
    public final int tileX;
    public final int tileY;

    private PixelPieceKey(String objectStringID, String pieceAddress, Scope scope, String worldKey, String levelStringID, int tileX, int tileY) {
        this.objectStringID = objectStringID;
        this.pieceAddress = pieceAddress;
        this.scope = scope;
        this.worldKey = worldKey;
        this.levelStringID = levelStringID;
        this.tileX = tileX;
        this.tileY = tileY;
    }

    public static PixelPieceKey allInstances(String objectStringID, String pieceAddress) {
        return new PixelPieceKey(objectStringID, pieceAddress, Scope.ALL_INSTANCES, null, null, 0, 0);
    }

    public static PixelPieceKey thisInstance(String objectStringID, String pieceAddress, String worldKey, String levelStringID, int tileX, int tileY) {
        return new PixelPieceKey(objectStringID, pieceAddress, Scope.THIS_INSTANCE, worldKey, levelStringID, tileX, tileY);
    }

    public static PixelPieceKey fromAddressString(String address) {
        if (address == null) {
            return null;
        }
        String[] parts = address.split("\t", -1);
        if (parts.length == 3 && "all".equals(parts[0])) {
            return PixelPieceKey.allInstances(parts[1], parts[2]);
        }
        if (parts.length == 7 && "instance".equals(parts[0])) {
            try {
                int tileX = Integer.parseInt(parts[3]);
                int tileY = Integer.parseInt(parts[4]);
                return PixelPieceKey.thisInstance(parts[5], parts[6], parts[1], parts[2], tileX, tileY);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    public PixelPieceKey asAllInstances() {
        return PixelPieceKey.allInstances(this.objectStringID, this.pieceAddress);
    }

    public String toAddressString() {
        if (this.scope == Scope.ALL_INSTANCES) {
            return "all\t" + this.objectStringID + "\t" + this.pieceAddress;
        }
        return "instance\t" + this.worldKey + "\t" + this.levelStringID + "\t" + this.tileX + "\t" + this.tileY + "\t" + this.objectStringID + "\t" + this.pieceAddress;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof PixelPieceKey)) {
            return false;
        }
        PixelPieceKey other = (PixelPieceKey) obj;
        if (this.scope != other.scope || !Objects.equals(this.objectStringID, other.objectStringID) || !Objects.equals(this.pieceAddress, other.pieceAddress)) {
            return false;
        }
        if (this.scope == Scope.ALL_INSTANCES) {
            return true;
        }
        return this.tileX == other.tileX && this.tileY == other.tileY
                && Objects.equals(this.worldKey, other.worldKey) && Objects.equals(this.levelStringID, other.levelStringID);
    }

    @Override
    public int hashCode() {
        if (this.scope == Scope.ALL_INSTANCES) {
            return Objects.hash(this.scope, this.objectStringID, this.pieceAddress);
        }
        return Objects.hash(this.scope, this.objectStringID, this.pieceAddress, this.worldKey, this.levelStringID, this.tileX, this.tileY);
    }
}
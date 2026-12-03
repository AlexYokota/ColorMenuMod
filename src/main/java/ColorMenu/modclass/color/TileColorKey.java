package ColorMenu.modclass.color;

import java.util.Objects;

public class TileColorKey {

    public final String worldKey;
    public final String levelStringID;
    public final String objectStringID;
    public final int layerID;
    public final int tileX;
    public final int tileY;

    public TileColorKey(String worldKey, String levelStringID, String objectStringID, int layerID, int tileX, int tileY) {
        this.worldKey = worldKey;
        this.levelStringID = levelStringID;
        this.objectStringID = ObjectColorAliases.canonical(objectStringID);
        this.layerID = layerID;
        this.tileX = tileX;
        this.tileY = tileY;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TileColorKey)) {
            return false;
        }
        TileColorKey other = (TileColorKey) obj;
        return this.layerID == other.layerID
                && this.tileX == other.tileX
                && this.tileY == other.tileY
                && Objects.equals(this.worldKey, other.worldKey)
                && Objects.equals(this.levelStringID, other.levelStringID)
                && Objects.equals(this.objectStringID, other.objectStringID);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.worldKey, this.levelStringID, this.objectStringID, this.layerID, this.tileX, this.tileY);
    }

    public String toSaveLine() {
        return escape(this.worldKey) + "\t" + escape(this.levelStringID) + "\t" + escape(this.objectStringID) + "\t" + this.layerID + "\t" + this.tileX + "\t" + this.tileY;
    }

    public static TileColorKey fromSaveLine(String line) {
        String[] parts = line.split("\t", -1);
        if (parts.length != 6) {
            return null;
        }
        try {
            return new TileColorKey(unescape(parts[0]), unescape(parts[1]), unescape(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4]), Integer.parseInt(parts[5]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n");
    }

    private static String unescape(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); ++i) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(i + 1);
                if (next == 't') {
                    result.append('\t');
                    ++i;
                    continue;
                }
                if (next == 'n') {
                    result.append('\n');
                    ++i;
                    continue;
                }
                if (next == '\\') {
                    result.append('\\');
                    ++i;
                    continue;
                }
            }
            result.append(c);
        }
        return result.toString();
    }
}
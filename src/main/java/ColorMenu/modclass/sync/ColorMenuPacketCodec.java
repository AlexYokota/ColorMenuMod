package ColorMenu.modclass.sync;

import java.awt.Color;
import ColorMenu.modclass.color.TileColorKey;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;

public class ColorMenuPacketCodec {

    public static void writeColors(PacketWriter writer, Color[] colors) {
        writer.putNextShortUnsigned(colors.length);
        for (Color color : colors) {
            writer.putNextBoolean(color != null);
            if (color != null) {
                writer.putNextInt(color.getRGB());
            }
        }
    }

    public static Color[] readColors(PacketReader reader) {
        int length = reader.getNextShortUnsigned();
        Color[] colors = new Color[length];
        for (int i = 0; i < length; ++i) {
            if (reader.getNextBoolean()) {
                colors[i] = new Color(reader.getNextInt(), true);
            }
        }
        return colors;
    }

    public static void writeTileColorKey(PacketWriter writer, TileColorKey key) {
        writer.putNextStringLong(key.worldKey);
        writer.putNextStringLong(key.levelStringID);
        writer.putNextStringLong(key.objectStringID);
        writer.putNextInt(key.layerID);
        writer.putNextInt(key.tileX);
        writer.putNextInt(key.tileY);
    }

    public static TileColorKey readTileColorKey(PacketReader reader) {
        String worldKey = reader.getNextStringLong();
        String levelStringID = reader.getNextStringLong();
        String objectStringID = reader.getNextStringLong();
        int layerID = reader.getNextInt();
        int tileX = reader.getNextInt();
        int tileY = reader.getNextInt();
        return new TileColorKey(worldKey, levelStringID, objectStringID, layerID, tileX, tileY);
    }
}
package ColorMenu.modclass.sync;

import java.awt.Color;
import java.util.LinkedHashMap;
import java.util.Map;
import ColorMenu.modclass.color.TileColorKey;
import necesse.engine.network.server.Server;
import necesse.engine.save.LoadData;
import necesse.engine.save.SaveData;
import necesse.engine.world.WorldEntity;
import necesse.engine.world.worldData.WorldData;

public class ColorMenuWorldData extends WorldData {

    public static final String KEY = "colormenu";

    private static final char FIELD_SEP = '\u0001';

    private String pendingTileColorBlob;
    private String pendingPieceVariantBlob;

    @Override
    public void addSaveData(SaveData save) {
        super.addSaveData(save);
        save.addUnsafeString("tileColors", encodeTileColors());
        save.addUnsafeString("pieceVariants", encodePieceVariants());
    }

    @Override
    public void applyLoadData(LoadData save) {
        super.applyLoadData(save);
        this.pendingTileColorBlob = save.getUnsafeString("tileColors", "", false);
        this.pendingPieceVariantBlob = save.getUnsafeString("pieceVariants", "", false);
    }

    @Override
    public void init() {
        super.init();
        if (this.pendingTileColorBlob != null) {
            decodeTileColors(this.pendingTileColorBlob);
            this.pendingTileColorBlob = null;
        }
        if (this.pendingPieceVariantBlob != null) {
            decodePieceVariants(this.pendingPieceVariantBlob);
            this.pendingPieceVariantBlob = null;
        }
    }

    public static ColorMenuWorldData ensure(Server server) {
        WorldEntity worldEntity = server.world.worldEntity;
        WorldData existing = worldEntity.getWorldData(KEY);
        if (existing instanceof ColorMenuWorldData) {
            return (ColorMenuWorldData) existing;
        }
        ColorMenuWorldData created = new ColorMenuWorldData();
        worldEntity.addWorldData(KEY, created);
        return created;
    }

    private static String encodeTileColors() {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<TileColorKey, LinkedHashMap<Integer, Color[]>> entry : TileColorOwnershipRegistry.getAllEntries().entrySet()) {
            String keyLine = entry.getKey().toSaveLine();
            for (Map.Entry<Integer, Color[]> byPlayer : entry.getValue().entrySet()) {
                builder.append(keyLine).append(FIELD_SEP).append(byPlayer.getKey()).append(FIELD_SEP).append(encodeColors(byPlayer.getValue())).append('\n');
            }
        }
        return builder.toString();
    }

    private static void decodeTileColors(String blob) {
        Map<TileColorKey, LinkedHashMap<Integer, Color[]>> entries = TileColorOwnershipRegistry.getAllEntries();
        entries.clear();
        if (blob.isEmpty()) {
            return;
        }
        for (String line : blob.split("\n", -1)) {
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = splitFields(line, 3);
            if (parts == null) {
                continue;
            }
            TileColorKey key = TileColorKey.fromSaveLine(parts[0]);
            if (key == null) {
                continue;
            }
            try {
                int characterID = Integer.parseInt(parts[1]);
                Color[] colors = decodeColors(parts[2]);
                entries.computeIfAbsent(key, k -> new LinkedHashMap<>()).put(characterID, colors);
            } catch (NumberFormatException e) {
            }
        }
    }

    private static String encodePieceVariants() {
        StringBuilder builder = new StringBuilder();
        for (Map.Entry<String, LinkedHashMap<Integer, String>> entry : PieceVariantOwnershipRegistry.getAllEntries().entrySet()) {
            for (Map.Entry<Integer, String> byPlayer : entry.getValue().entrySet()) {
                builder.append(escape(entry.getKey())).append(FIELD_SEP).append(byPlayer.getKey()).append(FIELD_SEP).append(escape(byPlayer.getValue())).append('\n');
            }
        }
        return builder.toString();
    }

    private static void decodePieceVariants(String blob) {
        Map<String, LinkedHashMap<Integer, String>> entries = PieceVariantOwnershipRegistry.getAllEntries();
        entries.clear();
        if (blob.isEmpty()) {
            return;
        }
        for (String line : blob.split("\n", -1)) {
            if (line.isEmpty()) {
                continue;
            }
            String[] parts = splitFields(line, 3);
            if (parts == null) {
                continue;
            }
            try {
                String pieceAddress = unescape(parts[0]);
                int characterID = Integer.parseInt(parts[1]);
                String variantName = unescape(parts[2]);
                entries.computeIfAbsent(pieceAddress, k -> new LinkedHashMap<>()).put(characterID, variantName);
            } catch (NumberFormatException e) {
            }
        }
    }

    private static String[] splitFields(String line, int expectedCount) {
        String[] parts = new String[expectedCount];
        int start = 0;
        for (int i = 0; i < expectedCount - 1; ++i) {
            int sepIndex = line.indexOf(FIELD_SEP, start);
            if (sepIndex < 0) {
                return null;
            }
            parts[i] = line.substring(start, sepIndex);
            start = sepIndex + 1;
        }
        parts[expectedCount - 1] = line.substring(start);
        return parts;
    }

    private static String encodeColors(Color[] colors) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < colors.length; ++i) {
            if (i > 0) {
                builder.append(',');
            }
            if (colors[i] != null) {
                builder.append(Integer.toHexString(colors[i].getRGB()));
            }
        }
        return builder.toString();
    }

    private static Color[] decodeColors(String encoded) {
        if (encoded.isEmpty()) {
            return new Color[0];
        }
        String[] parts = encoded.split(",", -1);
        Color[] colors = new Color[parts.length];
        for (int i = 0; i < parts.length; ++i) {
            if (!parts[i].isEmpty()) {
                colors[i] = new Color(Integer.parseUnsignedInt(parts[i], 16), true);
            }
        }
        return colors;
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\n", "\\n");
    }

    private static String unescape(String value) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length(); ++i) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                char next = value.charAt(i + 1);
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
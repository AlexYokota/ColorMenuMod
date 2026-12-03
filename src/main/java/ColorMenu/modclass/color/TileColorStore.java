package ColorMenu.modclass.color;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class TileColorStore {

    private static final char ENTRY_MARKER = '\u0001';
    private static final char TOMBSTONE_MARKER = '\u0002';
    private static final int COMPACT_MIN_LINES = 200;
    private static final int COMPACT_LINE_MULTIPLIER = 4;

    private static final Map<TileColorKey, Color[]> colors = new ConcurrentHashMap<>();
    private static final Map<String, AtomicInteger> objectCounts = new ConcurrentHashMap<>();
    private static final Object fileLock = new Object();
    private static final AtomicInteger writtenLineCount = new AtomicInteger(0);
    private static File saveFile;

    public static void setSaveFile(File file) {
        saveFile = file;
        load();
    }

    public static Color[] get(String worldKey, String levelStringID, String objectStringID, int layerID, int tileX, int tileY) {
        return colors.get(new TileColorKey(worldKey, levelStringID, objectStringID, layerID, tileX, tileY));
    }

    public static boolean hasAnyForObject(String objectStringID) {
        AtomicInteger count = objectCounts.get(ObjectColorAliases.canonical(objectStringID));
        return count != null && count.get() > 0;
    }

    private static void trackPut(TileColorKey key, Color[] previous) {
        if (previous == null) {
            objectCounts.computeIfAbsent(key.objectStringID, k -> new AtomicInteger()).incrementAndGet();
        }
    }

    private static void trackRemove(TileColorKey key, Color[] removed) {
        if (removed != null) {
            AtomicInteger count = objectCounts.get(key.objectStringID);
            if (count != null) {
                count.decrementAndGet();
            }
        }
    }

    public static void remove(String worldKey, String levelStringID, String objectStringID, int layerID, int tileX, int tileY) {
        TileColorKey key = new TileColorKey(worldKey, levelStringID, objectStringID, layerID, tileX, tileY);
        Color[] removed = colors.remove(key);
        trackRemove(key, removed);
        if (removed != null) {
            appendTombstone(key);
        }
    }

    public static void applyPartial(String worldKey, String levelStringID, String objectStringID, int layerID, int tileX, int tileY, Color[] newColors) {
        TileColorKey key = new TileColorKey(worldKey, levelStringID, objectStringID, layerID, tileX, tileY);
        Color[] existing = colors.get(key);
        int size = Math.max(existing == null ? 0 : existing.length, newColors.length);
        Color[] merged = new Color[size];
        if (existing != null) {
            System.arraycopy(existing, 0, merged, 0, existing.length);
        }
        for (int i = 0; i < newColors.length; ++i) {
            if (newColors[i] != null) {
                merged[i] = newColors[i];
            }
        }
        trackPut(key, colors.put(key, merged));
        appendEntry(key, merged);
    }

    public static void load() {
        colors.clear();
        objectCounts.clear();
        writtenLineCount.set(0);
        if (saveFile == null || !saveFile.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(saveFile))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                writtenLineCount.incrementAndGet();
                if (line.charAt(0) == TOMBSTONE_MARKER) {
                    TileColorKey key = TileColorKey.fromSaveLine(line.substring(1));
                    if (key != null) {
                        trackRemove(key, colors.remove(key));
                    }
                    continue;
                }
                int splitIndex = line.indexOf(ENTRY_MARKER);
                if (splitIndex < 0) {
                    continue;
                }
                String keyPart = line.substring(0, splitIndex);
                String colorPart = line.substring(splitIndex + 1);
                TileColorKey key = TileColorKey.fromSaveLine(keyPart);
                if (key == null) {
                    continue;
                }
                String[] colorParts = colorPart.isEmpty() ? new String[0] : colorPart.split(",", -1);
                Color[] regionColors = new Color[colorParts.length];
                for (int i = 0; i < colorParts.length; ++i) {
                    if (!colorParts[i].isEmpty()) {
                        regionColors[i] = new Color(Integer.parseUnsignedInt(colorParts[i], 16), true);
                    }
                }
                trackPut(key, colors.put(key, regionColors));
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to load tile colors: " + e);
            System.out.flush();
        }
        maybeCompact();
    }

    public static void compact() {
        if (saveFile == null) {
            return;
        }
        synchronized (fileLock) {
            File parent = saveFile.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(saveFile))) {
                for (Map.Entry<TileColorKey, Color[]> entry : colors.entrySet()) {
                    writer.write(formatEntryLine(entry.getKey(), entry.getValue()));
                    writer.newLine();
                }
            } catch (IOException e) {
                System.out.println("ColorMenu debug: failed to compact tile colors: " + e);
                System.out.flush();
                return;
            }
        }
        writtenLineCount.set(colors.size());
    }

    public static void save() {
        compact();
    }

    private static void appendEntry(TileColorKey key, Color[] regionColors) {
        if (saveFile == null) {
            return;
        }
        synchronized (fileLock) {
            File parent = saveFile.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(saveFile, true))) {
                writer.write(formatEntryLine(key, regionColors));
                writer.newLine();
            } catch (IOException e) {
                System.out.println("ColorMenu debug: failed to append tile color entry: " + e);
                System.out.flush();
            }
        }
        writtenLineCount.incrementAndGet();
        maybeCompact();
    }

    private static void appendTombstone(TileColorKey key) {
        if (saveFile == null) {
            return;
        }
        synchronized (fileLock) {
            File parent = saveFile.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(saveFile, true))) {
                writer.write(TOMBSTONE_MARKER);
                writer.write(key.toSaveLine());
                writer.newLine();
            } catch (IOException e) {
                System.out.println("ColorMenu debug: failed to append tile color tombstone: " + e);
                System.out.flush();
            }
        }
        writtenLineCount.incrementAndGet();
        maybeCompact();
    }

    private static String formatEntryLine(TileColorKey key, Color[] regionColors) {
        StringBuilder colorPart = new StringBuilder();
        for (int i = 0; i < regionColors.length; ++i) {
            if (i > 0) {
                colorPart.append(",");
            }
            if (regionColors[i] != null) {
                colorPart.append(Integer.toHexString(regionColors[i].getRGB()));
            }
        }
        return key.toSaveLine() + ENTRY_MARKER + colorPart;
    }

    private static void maybeCompact() {
        int lines = writtenLineCount.get();
        int distinct = colors.size();
        if (lines >= COMPACT_MIN_LINES && lines >= distinct * COMPACT_LINE_MULTIPLIER) {
            compact();
        }
    }
}
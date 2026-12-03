package ColorMenu.modclass.color;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class FavoriteColorStore {

    public static final int ROW_COUNT = 4;
    public static final int MAX_PER_ROW = 6;

    private static final Map<Integer, List<Color>> favoritesByRow = new ConcurrentHashMap<>();
    private static File saveFile;

    public static void setSaveFile(File file) {
        saveFile = file;
        load();
    }

    public static List<Color> getAll(int row) {
        List<Color> list = favoritesByRow.get(row);
        return list == null ? new ArrayList<>() : new ArrayList<>(list);
    }

    public static void add(int row, Color color) {
        if (color == null) {
            return;
        }
        List<Color> list = favoritesByRow.computeIfAbsent(row, key -> new ArrayList<>());
        list.removeIf(existing -> existing.getRGB() == color.getRGB());
        list.add(0, new Color(color.getRGB()));
        while (list.size() > MAX_PER_ROW) {
            list.remove(list.size() - 1);
        }
        save();
    }

    public static void remove(int row, Color color) {
        if (color == null) {
            return;
        }
        List<Color> list = favoritesByRow.get(row);
        if (list != null && list.removeIf(existing -> existing.getRGB() == color.getRGB())) {
            save();
        }
    }

    public static void load() {
        favoritesByRow.clear();
        if (saveFile == null || !saveFile.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(saveFile))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                int row = 0;
                String colorPart = line;
                int splitIndex = line.indexOf('\t');
                if (splitIndex >= 0) {
                    String rowPart = line.substring(0, splitIndex);
                    try {
                        row = Integer.parseInt(rowPart);
                        colorPart = line.substring(splitIndex + 1);
                    } catch (NumberFormatException e) {
                        row = 0;
                        colorPart = line;
                    }
                }
                try {
                    Color color = new Color(Integer.parseUnsignedInt(colorPart, 16));
                    List<Color> list = favoritesByRow.computeIfAbsent(row, key -> new ArrayList<>());
                    if (list.size() < MAX_PER_ROW) {
                        list.add(color);
                    }
                } catch (NumberFormatException e) {
                    System.out.println("ColorMenu debug: skipped invalid favorite color line: " + line);
                    System.out.flush();
                }
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to load favorite colors: " + e);
            System.out.flush();
        }
    }

    public static void save() {
        if (saveFile == null) {
            return;
        }
        File parent = saveFile.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(saveFile))) {
            for (Map.Entry<Integer, List<Color>> entry : favoritesByRow.entrySet()) {
                int row = entry.getKey();
                for (Color color : entry.getValue()) {
                    writer.write(row + "\t" + String.format("%06X", color.getRGB() & 0xFFFFFF));
                    writer.newLine();
                }
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to save favorite colors: " + e);
            System.out.flush();
        }
    }
}
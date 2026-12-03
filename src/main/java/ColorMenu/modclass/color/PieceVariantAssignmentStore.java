package ColorMenu.modclass.color;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PieceVariantAssignmentStore {

    private static final char SEPARATOR = '\u0001';

    private static final Map<String, String> assignments = new ConcurrentHashMap<>();
    private static File saveFile;

    public static void setSaveFile(File file) {
        saveFile = file;
        load();
    }

    public static String get(PixelPieceKey key) {
        return assignments.get(key.toAddressString());
    }

    public static void set(PixelPieceKey key, String variantName) {
        assignments.put(key.toAddressString(), variantName);
        save();
    }

    public static void remove(PixelPieceKey key) {
        if (assignments.remove(key.toAddressString()) != null) {
            save();
        }
    }

    public static List<PixelPieceKey> removeAllForVariant(String variantName) {
        List<String> matchingAddresses = new ArrayList<>();
        for (Map.Entry<String, String> entry : assignments.entrySet()) {
            if (entry.getValue().equals(variantName)) {
                matchingAddresses.add(entry.getKey());
            }
        }
        List<PixelPieceKey> removedKeys = new ArrayList<>();
        for (String address : matchingAddresses) {
            assignments.remove(address);
            PixelPieceKey key = PixelPieceKey.fromAddressString(address);
            if (key != null) {
                removedKeys.add(key);
            }
        }
        if (!matchingAddresses.isEmpty()) {
            save();
        }
        return removedKeys;
    }

    public static String findAnyObjectStringIDForVariant(String variantName) {
        for (Map.Entry<String, String> entry : assignments.entrySet()) {
            if (entry.getValue().equals(variantName)) {
                PixelPieceKey key = PixelPieceKey.fromAddressString(entry.getKey());
                if (key != null) {
                    return key.objectStringID;
                }
            }
        }
        return null;
    }

    public static Map<String, String> getAllAssignmentsRaw() {
        return new HashMap<>(assignments);
    }

    public static void load() {
        assignments.clear();
        if (saveFile == null || !saveFile.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(saveFile))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                int splitIndex = line.lastIndexOf(SEPARATOR);
                if (splitIndex < 0) {
                    continue;
                }
                String addressString = line.substring(0, splitIndex);
                String variantName = line.substring(splitIndex + 1);
                assignments.put(addressString, variantName);
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to load piece variant assignments: " + e);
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
            for (Map.Entry<String, String> entry : assignments.entrySet()) {
                writer.write(entry.getKey());
                writer.write(SEPARATOR);
                writer.write(entry.getValue());
                writer.newLine();
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to save piece variant assignments: " + e);
            System.out.flush();
        }
    }
}
package ColorMenu.modclass.color;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import necesse.gfx.gameTexture.GameTexture;

public class RegionVariantStore {

    private static final Map<String, GameTexture> cache = new ConcurrentHashMap<>();
    private static final Map<String, String> nameByHash = new ConcurrentHashMap<>();
    private static final Map<String, String> ownerByName = new ConcurrentHashMap<>();
    private static File saveDirectory;

    public static void setSaveDirectory(File directory) {
        saveDirectory = directory;
        cache.clear();
        nameByHash.clear();
        ownerByName.clear();
        if (saveDirectory != null) {
            saveDirectory.mkdirs();
            loadIndex();
        }
    }

    public static GameTexture get(String variantName) {
        GameTexture cached = cache.get(variantName);
        if (cached != null) {
            return cached;
        }
        if (saveDirectory == null) {
            return null;
        }
        File file = fileFor(variantName);
        if (!file.exists()) {
            return null;
        }
        try {
            byte[] data = Files.readAllBytes(file.toPath());
            GameTexture loaded = new GameTexture(variantName + " regionvariant", data);
            cache.put(variantName, loaded);
            return loaded;
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to load region variant " + variantName + ": " + e);
            System.out.flush();
            return null;
        }
    }

    public static String getOwner(String variantName) {
        return ownerByName.get(variantName);
    }

    public static void save(String variantName, GameTexture encoded, String ownerObjectStringID) {
        if (saveDirectory == null || encoded == null) {
            return;
        }
        saveDirectory.mkdirs();
        File file = fileFor(variantName);
        encoded.saveTextureImage(file.getAbsolutePath(), false);
        cache.put(variantName, encoded);
        if (ownerObjectStringID != null) {
            ownerByName.put(variantName, ownerObjectStringID);
        }
        registerIndexEntry(variantName);
    }

    public static void remove(String variantName) {
        cache.remove(variantName);
        ownerByName.remove(variantName);
        if (saveDirectory == null) {
            return;
        }
        File file = fileFor(variantName);
        if (file.exists() && !file.delete()) {
            System.out.println("ColorMenu debug: failed to delete region variant " + variantName);
            System.out.flush();
        }
        removeIndexEntry(variantName);
    }

    public static boolean exists(String variantName) {
        if (cache.containsKey(variantName)) {
            return true;
        }
        return saveDirectory != null && fileFor(variantName).exists();
    }

    public static List<String> list() {
        return new ArrayList<>(nameByHash.values());
    }

    private static File fileFor(String variantName) {
        return new File(saveDirectory, hash(variantName) + ".png");
    }

    private static File indexFile() {
        return new File(saveDirectory, "index.txt");
    }

    private static void loadIndex() {
        File file = indexFile();
        if (!file.exists()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                int firstSplit = line.indexOf('\t');
                if (firstSplit < 0) {
                    continue;
                }
                String hash = line.substring(0, firstSplit);
                String rest = line.substring(firstSplit + 1);
                int secondSplit = rest.indexOf('\t');
                String variantName;
                String owner = null;
                if (secondSplit < 0) {
                    variantName = rest;
                } else {
                    variantName = rest.substring(0, secondSplit);
                    owner = rest.substring(secondSplit + 1);
                }
                nameByHash.put(hash, variantName);
                if (owner != null && !owner.isEmpty()) {
                    ownerByName.put(variantName, owner);
                }
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to load region variant index: " + e);
            System.out.flush();
        }
    }

    private static void saveIndex() {
        if (saveDirectory == null) {
            return;
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(indexFile()))) {
            for (Map.Entry<String, String> entry : nameByHash.entrySet()) {
                String variantName = entry.getValue();
                String owner = ownerByName.get(variantName);
                writer.write(entry.getKey());
                writer.write('\t');
                writer.write(variantName);
                writer.write('\t');
                writer.write(owner == null ? "" : owner);
                writer.newLine();
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to save region variant index: " + e);
            System.out.flush();
        }
    }

    private static void registerIndexEntry(String variantName) {
        nameByHash.put(hash(variantName), variantName);
        saveIndex();
    }

    private static void removeIndexEntry(String variantName) {
        if (nameByHash.remove(hash(variantName)) != null) {
            saveIndex();
        }
    }

    private static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (byte b : bytes) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(value.hashCode());
        }
    }
}
package ColorMenu.modclass.color;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class ColorMenuServerConfig {

    public static boolean multiplayerColorOverride = false;

    public static void load(File file) {
        if (!file.exists()) {
            save(file);
            return;
        }
        Map<String, String> values = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int splitIndex = line.indexOf('=');
                if (splitIndex < 0) {
                    continue;
                }
                values.put(line.substring(0, splitIndex).trim(), line.substring(splitIndex + 1).trim());
            }
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to load server config: " + e);
            System.out.flush();
            return;
        }
        if (values.containsKey("multiplayerColorOverride")) {
            multiplayerColorOverride = Boolean.parseBoolean(values.get("multiplayerColorOverride"));
        }
        System.out.println("ColorMenu debug: loaded server config multiplayerColorOverride=" + multiplayerColorOverride);
        System.out.flush();
        if (!values.containsKey("multiplayerColorOverride")) {
            save(file);
        }
    }

    public static void save(File file) {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("multiplayerColorOverride=" + multiplayerColorOverride);
            writer.newLine();
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to save server config: " + e);
            System.out.flush();
        }
    }
}
package ColorMenu.modclass.recolor;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

public class TextureRegionConfig {

    public static int maxRegions = 5;
    public static int minRegionPixels = 4;
    public static int visualPixelBlockSize = 2;
    public static float hueThresholdDegrees = 13f;
    public static float fullConfidenceChroma = 13f;
    public static float maxLeniencyMultiplier = 2.5f;
    public static float adjacentHueLeniencyDegrees = 12f;
    public static float maxLeniencyDegrees = 8f;
    public static float baseLightnessThreshold = 8f;
    public static float maxLightnessLeniency = 50f;
    public static float adjacentLightnessLeniency = 30f;
    public static float minRegionCountBiasMultiplier = 0.4f;
    public static float maxRegionCountBiasMultiplier = 1.8f;
    public static float regionCountBiasCurve = 1.0f;

    public static float recolorBrightenStrength = 0.25f;
    public static float recolorDarkenStrength = 0.75f;
    public static float recolorMinValue = 0.08f;
    public static float recolorMaxValue = 0.75f;
    public static float recolorShadingContrast = 1.0f;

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
            System.out.println("ColorMenu debug: failed to load texture region config: " + e);
            System.out.flush();
            return;
        }
        try {
            if (values.containsKey("maxRegions")) {
                maxRegions = Integer.parseInt(values.get("maxRegions"));
            }
            if (values.containsKey("minRegionPixels")) {
                minRegionPixels = Integer.parseInt(values.get("minRegionPixels"));
            }
            if (values.containsKey("visualPixelBlockSize")) {
                visualPixelBlockSize = Integer.parseInt(values.get("visualPixelBlockSize"));
            }
            if (values.containsKey("hueThresholdDegrees")) {
                hueThresholdDegrees = Float.parseFloat(values.get("hueThresholdDegrees"));
            }
            if (values.containsKey("fullConfidenceChroma")) {
                fullConfidenceChroma = Float.parseFloat(values.get("fullConfidenceChroma"));
            }
            if (values.containsKey("maxLeniencyMultiplier")) {
                maxLeniencyMultiplier = Float.parseFloat(values.get("maxLeniencyMultiplier"));
            }
            if (values.containsKey("adjacentHueLeniencyDegrees")) {
                adjacentHueLeniencyDegrees = Float.parseFloat(values.get("adjacentHueLeniencyDegrees"));
            }
            if (values.containsKey("maxLeniencyDegrees")) {
                maxLeniencyDegrees = Float.parseFloat(values.get("maxLeniencyDegrees"));
            }
            if (values.containsKey("baseLightnessThreshold")) {
                baseLightnessThreshold = Float.parseFloat(values.get("baseLightnessThreshold"));
            }
            if (values.containsKey("maxLightnessLeniency")) {
                maxLightnessLeniency = Float.parseFloat(values.get("maxLightnessLeniency"));
            }
            if (values.containsKey("adjacentLightnessLeniency")) {
                adjacentLightnessLeniency = Float.parseFloat(values.get("adjacentLightnessLeniency"));
            }
            if (values.containsKey("minRegionCountBiasMultiplier")) {
                minRegionCountBiasMultiplier = Float.parseFloat(values.get("minRegionCountBiasMultiplier"));
            }
            if (values.containsKey("maxRegionCountBiasMultiplier")) {
                maxRegionCountBiasMultiplier = Float.parseFloat(values.get("maxRegionCountBiasMultiplier"));
            }
            if (values.containsKey("regionCountBiasCurve")) {
                regionCountBiasCurve = Float.parseFloat(values.get("regionCountBiasCurve"));
            }
            if (values.containsKey("recolorBrightenStrength")) {
                recolorBrightenStrength = Float.parseFloat(values.get("recolorBrightenStrength"));
            }
            if (values.containsKey("recolorDarkenStrength")) {
                recolorDarkenStrength = Float.parseFloat(values.get("recolorDarkenStrength"));
            }
            if (values.containsKey("recolorMinValue")) {
                recolorMinValue = Float.parseFloat(values.get("recolorMinValue"));
            }
            if (values.containsKey("recolorMaxValue")) {
                recolorMaxValue = Float.parseFloat(values.get("recolorMaxValue"));
            }
            if (values.containsKey("recolorShadingContrast")) {
                recolorShadingContrast = Float.parseFloat(values.get("recolorShadingContrast"));
            }
        } catch (NumberFormatException e) {
            System.out.println("ColorMenu debug: failed to parse texture region config value: " + e);
            System.out.flush();
        }
        System.out.println("ColorMenu debug: loaded texture region config maxRegions=" + maxRegions + " minRegionPixels=" + minRegionPixels + " visualPixelBlockSize=" + visualPixelBlockSize + " hueThresholdDegrees=" + hueThresholdDegrees + " fullConfidenceChroma=" + fullConfidenceChroma + " maxLeniencyMultiplier=" + maxLeniencyMultiplier + " adjacentHueLeniencyDegrees=" + adjacentHueLeniencyDegrees + " maxLeniencyDegrees=" + maxLeniencyDegrees + " baseLightnessThreshold=" + baseLightnessThreshold + " maxLightnessLeniency=" + maxLightnessLeniency + " adjacentLightnessLeniency=" + adjacentLightnessLeniency + " minRegionCountBiasMultiplier=" + minRegionCountBiasMultiplier + " maxRegionCountBiasMultiplier=" + maxRegionCountBiasMultiplier + " regionCountBiasCurve=" + regionCountBiasCurve + " recolorBrightenStrength=" + recolorBrightenStrength + " recolorDarkenStrength=" + recolorDarkenStrength + " recolorMinValue=" + recolorMinValue + " recolorMaxValue=" + recolorMaxValue + " recolorShadingContrast=" + recolorShadingContrast);
        System.out.flush();
        if (!values.containsKey("recolorShadingContrast") || !values.containsKey("recolorMaxValue")) {
            save(file);
        }
    }

    public static void save(File file) {
        File parent = file.getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file))) {
            writer.write("maxRegions=" + maxRegions);
            writer.newLine();
            writer.write("minRegionPixels=" + minRegionPixels);
            writer.newLine();
            writer.write("visualPixelBlockSize=" + visualPixelBlockSize);
            writer.newLine();
            writer.write("hueThresholdDegrees=" + hueThresholdDegrees);
            writer.newLine();
            writer.write("fullConfidenceChroma=" + fullConfidenceChroma);
            writer.newLine();
            writer.write("maxLeniencyMultiplier=" + maxLeniencyMultiplier);
            writer.newLine();
            writer.write("adjacentHueLeniencyDegrees=" + adjacentHueLeniencyDegrees);
            writer.newLine();
            writer.write("maxLeniencyDegrees=" + maxLeniencyDegrees);
            writer.newLine();
            writer.write("baseLightnessThreshold=" + baseLightnessThreshold);
            writer.newLine();
            writer.write("maxLightnessLeniency=" + maxLightnessLeniency);
            writer.newLine();
            writer.write("adjacentLightnessLeniency=" + adjacentLightnessLeniency);
            writer.newLine();
            writer.write("minRegionCountBiasMultiplier=" + minRegionCountBiasMultiplier);
            writer.newLine();
            writer.write("maxRegionCountBiasMultiplier=" + maxRegionCountBiasMultiplier);
            writer.newLine();
            writer.write("regionCountBiasCurve=" + regionCountBiasCurve);
            writer.newLine();
            writer.write("recolorBrightenStrength=" + recolorBrightenStrength);
            writer.newLine();
            writer.write("recolorDarkenStrength=" + recolorDarkenStrength);
            writer.newLine();
            writer.write("recolorMinValue=" + recolorMinValue);
            writer.newLine();
            writer.write("recolorMaxValue=" + recolorMaxValue);
            writer.newLine();
            writer.write("recolorShadingContrast=" + recolorShadingContrast);
            writer.newLine();
        } catch (IOException e) {
            System.out.println("ColorMenu debug: failed to save texture region config: " + e);
            System.out.flush();
        }
    }
}
package ColorMenu.modclass.recolor;

import java.awt.Color;
import necesse.gfx.gameTexture.GameTexture;

public class TextureRecolorer {
    public static GameTexture recolor(TextureSnapshot source, TextureColorRegions regions, Color[] regionColors, String debugName) {
        int width = source.getWidth();
        int height = source.getHeight();
        GameTexture out = new GameTexture(debugName, width, height);
        out.setBlendQuality(GameTexture.BlendQuality.NEAREST);
        float[] originalHsb = new float[3];
        float[] targetHsb = new float[3];
        float brightenStrength = TextureRegionConfig.recolorBrightenStrength;
        float darkenStrength = TextureRegionConfig.recolorDarkenStrength;
        float minValue = TextureRegionConfig.recolorMinValue;
        float maxValue = TextureRegionConfig.recolorMaxValue;
        float shadingContrast = TextureRegionConfig.recolorShadingContrast;
        boolean needsMeans = shadingContrast > 0f;
        float[] meanValue = new float[regionColors.length];
        if (needsMeans) {
            int[] counts = new int[regionColors.length];
            for (int x = 0; x < width; ++x) {
                for (int y = 0; y < height; ++y) {
                    if (source.getAlpha(x, y) <= 0) {
                        continue;
                    }
                    int region = regions.getRegion(x, y);
                    if (region < 0 || region >= regionColors.length || regionColors[region] == null) {
                        continue;
                    }
                    Color pixel = source.getColor(x, y);
                    Color.RGBtoHSB(pixel.getRed(), pixel.getGreen(), pixel.getBlue(), originalHsb);
                    meanValue[region] += originalHsb[2];
                    ++counts[region];
                }
            }
            for (int i = 0; i < counts.length; ++i) {
                if (counts[i] > 0) {
                    meanValue[i] /= counts[i];
                }
            }
        }
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                int alpha = source.getAlpha(x, y);
                if (alpha <= 0) {
                    continue;
                }
                Color original = source.getColor(x, y);
                int region = regions.getRegion(x, y);
                if (region < 0 || region >= regionColors.length || regionColors[region] == null) {
                    out.setPixel(x, y, original);
                    continue;
                }
                Color.RGBtoHSB(original.getRed(), original.getGreen(), original.getBlue(), originalHsb);
                Color target = regionColors[region];
                Color.RGBtoHSB(target.getRed(), target.getGreen(), target.getBlue(), targetHsb);
                float originalValue = originalHsb[2];
                float rawTargetValue = targetHsb[2];
                float targetSaturation = targetHsb[1];
                if (minValue > 0f && rawTargetValue < minValue) {
                    targetSaturation *= rawTargetValue / minValue;
                }
                float targetValue = rawTargetValue;
                if (targetValue < minValue) {
                    targetValue = minValue;
                }
                if (targetValue > maxValue) {
                    targetValue = maxValue;
                }
                float newValue;
                if (shadingContrast > 0f) {
                    newValue = targetValue + (originalValue - meanValue[region]) * shadingContrast;
                } else if (targetValue >= originalValue) {
                    newValue = originalValue + (targetValue - originalValue) * brightenStrength;
                } else {
                    newValue = originalValue - (originalValue - targetValue) * darkenStrength;
                }
                if (newValue < 0f) {
                    newValue = 0f;
                }
                if (newValue > 1f) {
                    newValue = 1f;
                }
                int newRgb = Color.HSBtoRGB(targetHsb[0], targetSaturation, newValue);
                int newRed = newRgb >> 16 & 0xFF;
                int newGreen = newRgb >> 8 & 0xFF;
                int newBlue = newRgb & 0xFF;
                out.setPixel(x, y, new Color(newRed, newGreen, newBlue, alpha));
            }
        }
        return out;
    }
}
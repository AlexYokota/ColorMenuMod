package ColorMenu.modclass.recolor;

import java.awt.Color;
import necesse.gfx.gameTexture.GameTexture;

public class LiquidSheetRecolorer {

    public static final class RegionStats {
        private final float[] meanSaturation;
        private final float[] meanValue;
        private final float[] meanHue;

        private RegionStats(float[] meanSaturation, float[] meanValue, float[] meanHue) {
            this.meanSaturation = meanSaturation;
            this.meanValue = meanValue;
            this.meanHue = meanHue;
        }

        public int getRegionCount() {
            return this.meanValue.length;
        }
    }

    public static RegionStats computeStats(TextureSnapshot reference, TextureColorRegions regions) {
        int count = regions.getRegionCount();
        double[] sumSaturation = new double[count];
        double[] sumValue = new double[count];
        double[] sumSin = new double[count];
        double[] sumCos = new double[count];
        int[] pixels = new int[count];
        float[] hsb = new float[3];
        for (int y = 0; y < reference.getHeight(); ++y) {
            for (int x = 0; x < reference.getWidth(); ++x) {
                if (reference.getAlpha(x, y) <= 0) {
                    continue;
                }
                int region = regions.getRegion(x, y);
                if (region < 0 || region >= count) {
                    continue;
                }
                Color color = reference.getColor(x, y);
                Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), hsb);
                ++pixels[region];
                sumSaturation[region] += hsb[1];
                sumValue[region] += hsb[2];
                double angle = hsb[0] * 2.0 * Math.PI;
                sumSin[region] += Math.sin(angle) * hsb[1];
                sumCos[region] += Math.cos(angle) * hsb[1];
            }
        }
        float[] meanSaturation = new float[count];
        float[] meanValue = new float[count];
        float[] meanHue = new float[count];
        for (int r = 0; r < count; ++r) {
            if (pixels[r] == 0) {
                continue;
            }
            meanSaturation[r] = (float) (sumSaturation[r] / pixels[r]);
            meanValue[r] = (float) (sumValue[r] / pixels[r]);
            double hue = Math.atan2(sumSin[r], sumCos[r]) / (2.0 * Math.PI);
            if (hue < 0.0) {
                hue += 1.0;
            }
            meanHue[r] = (float) hue;
        }
        return new RegionStats(meanSaturation, meanValue, meanHue);
    }

    public static GameTexture recolor(TextureSnapshot source, TextureColorRegions regions, RegionStats stats, Color[] regionColors, String debugName) {
        int width = source.getWidth();
        int height = source.getHeight();
        GameTexture out = new GameTexture(debugName, width, height);
        float[] originalHsb = new float[3];
        float[] targetHsb = new float[3];
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                int alpha = source.getAlpha(x, y);
                if (alpha <= 0) {
                    continue;
                }
                Color original = source.getColor(x, y);
                int region = regions.getRegion(x, y);
                if (region < 0 || region >= regionColors.length || region >= stats.getRegionCount() || regionColors[region] == null) {
                    out.setPixel(x, y, original);
                    continue;
                }
                Color.RGBtoHSB(original.getRed(), original.getGreen(), original.getBlue(), originalHsb);
                Color target = regionColors[region];
                Color.RGBtoHSB(target.getRed(), target.getGreen(), target.getBlue(), targetHsb);
                float meanSaturation = stats.meanSaturation[region];
                float meanValue = stats.meanValue[region];
                float meanHue = stats.meanHue[region];
                float hueDelta = originalHsb[0] - meanHue;
                hueDelta -= Math.round(hueDelta);
                float hueWeight = Math.min(1.0f, originalHsb[1] / 0.25f);
                float newHue = targetHsb[0] + hueDelta * hueWeight;
                newHue -= (float) Math.floor(newHue);
                float newSaturation;
                if (meanSaturation < 0.05f) {
                    newSaturation = targetHsb[1];
                } else {
                    newSaturation = targetHsb[1] * (originalHsb[1] / meanSaturation);
                }
                newSaturation = Math.max(0.0f, Math.min(1.0f, newSaturation));
                float ratio = targetHsb[2] / Math.max(meanValue, 0.05f);
                float newValue;
                if (ratio <= 1.0f) {
                    newValue = originalHsb[2] * ratio;
                } else {
                    newValue = originalHsb[2] + (targetHsb[2] - meanValue);
                }
                newValue = Math.max(0.0f, Math.min(1.0f, newValue));
                int newRgb = Color.HSBtoRGB(newHue, newSaturation, newValue);
                out.setPixel(x, y, new Color(newRgb >> 16 & 0xFF, newRgb >> 8 & 0xFF, newRgb & 0xFF, alpha));
            }
        }
        return out;
    }
}
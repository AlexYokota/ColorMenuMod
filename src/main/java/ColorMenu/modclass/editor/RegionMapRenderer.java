package ColorMenu.modclass.editor;

import java.awt.Color;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.recolor.TextureSnapshot;
import necesse.gfx.gameTexture.GameTexture;

public class RegionMapRenderer {

    public static final Color[] REGION_COLORS = new Color[]{
            new Color(255, 0, 0),
            new Color(0, 255, 0),
            new Color(0, 0, 255),
            new Color(255, 0, 255),
            new Color(0, 255, 255)
    };

    public static GameTexture render(GameTexture independentPiece) {
        TextureSnapshot snapshot = TextureSnapshot.captureFromIndependent(independentPiece);
        int[] regionByPixel = analyzeToRegionArray(snapshot);
        return renderFromRegionArray(snapshot, regionByPixel, "regionmap " + System.identityHashCode(independentPiece));
    }

    public static int[] analyzeToRegionArray(TextureSnapshot snapshot) {
        TextureColorRegions regions = TextureColorRegions.analyze(snapshot);
        return toRegionArray(regions);
    }

    public static int[] toRegionArray(TextureColorRegions regions) {
        int width = regions.getWidth();
        int height = regions.getHeight();
        int[] regionByPixel = new int[width * height];
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                regionByPixel[x + y * width] = regions.getRegion(x, y);
            }
        }
        return regionByPixel;
    }

    public static Color[] computeAverageRegionColors(TextureSnapshot snapshot, TextureColorRegions regions, int slotCount) {
        long[] redSums = new long[slotCount];
        long[] greenSums = new long[slotCount];
        long[] blueSums = new long[slotCount];
        long[] counts = new long[slotCount];
        int width = snapshot.getWidth();
        int height = snapshot.getHeight();
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                if (snapshot.getAlpha(x, y) <= 0) {
                    continue;
                }
                int region = regions.getRegion(x, y);
                if (region < 0 || region >= slotCount) {
                    continue;
                }
                Color color = snapshot.getColor(x, y);
                redSums[region] += color.getRed();
                greenSums[region] += color.getGreen();
                blueSums[region] += color.getBlue();
                ++counts[region];
            }
        }
        Color[] result = new Color[slotCount];
        for (int i = 0; i < slotCount; ++i) {
            if (counts[i] > 0) {
                result[i] = new Color((int) (redSums[i] / counts[i]), (int) (greenSums[i] / counts[i]), (int) (blueSums[i] / counts[i]));
            }
        }
        return result;
    }

    public static GameTexture renderFromRegionArray(TextureSnapshot snapshot, int[] regionByPixel, String debugName) {
        int width = snapshot.getWidth();
        int height = snapshot.getHeight();
        GameTexture out = new GameTexture(debugName, width, height);
        out.setBlendQuality(GameTexture.BlendQuality.NEAREST);
        float[] originalHsb = new float[3];
        float[] regionHsb = new float[3];
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                int alpha = snapshot.getAlpha(x, y);
                if (alpha <= 0) {
                    continue;
                }
                int region = regionByPixel[x + y * width];
                Color regionColor = region >= 0 && region < REGION_COLORS.length ? REGION_COLORS[region] : Color.GRAY;
                Color original = snapshot.getColor(x, y);
                Color.RGBtoHSB(original.getRed(), original.getGreen(), original.getBlue(), originalHsb);
                Color.RGBtoHSB(regionColor.getRed(), regionColor.getGreen(), regionColor.getBlue(), regionHsb);
                int shadedRgb = Color.HSBtoRGB(regionHsb[0], regionHsb[1], originalHsb[2]);
                int shadedRed = shadedRgb >> 16 & 0xFF;
                int shadedGreen = shadedRgb >> 8 & 0xFF;
                int shadedBlue = shadedRgb & 0xFF;
                out.setPixel(x, y, new Color(shadedRed, shadedGreen, shadedBlue, alpha));
            }
        }
        return out;
    }

    public static GameTexture renderFlat(GameTexture encoded, TextureColorRegions regions, String debugName) {
        int width = encoded.getWidth();
        int height = encoded.getHeight();
        GameTexture out = new GameTexture(debugName, width, height);
        out.setBlendQuality(GameTexture.BlendQuality.NEAREST);
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                int alpha = encoded.getColor(x, y).getAlpha();
                if (alpha <= 0) {
                    continue;
                }
                int region = regions.getRegion(x, y);
                Color regionColor = region >= 0 && region < REGION_COLORS.length ? REGION_COLORS[region] : Color.GRAY;
                out.setPixel(x, y, new Color(regionColor.getRed(), regionColor.getGreen(), regionColor.getBlue(), alpha));
            }
        }
        return out;
    }
}
package ColorMenu.modclass.recolor;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TextureRegionMatcher {

    private static final class Palette {
        final int[] regionOf;
        final double[][] lab;

        Palette(int[] regionOf, double[][] lab) {
            this.regionOf = regionOf;
            this.lab = lab;
        }

        int size() {
            return this.regionOf.length;
        }

        int nearestRegion(int rgb) {
            double[] target = toOklab(rgb);
            int best = -1;
            double bestDistance = Double.MAX_VALUE;
            for (int i = 0; i < this.lab.length; ++i) {
                double dl = this.lab[i][0] - target[0];
                double da = this.lab[i][1] - target[1];
                double db = this.lab[i][2] - target[2];
                double distance = dl * dl + da * da + db * db;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = i;
                }
            }
            return best < 0 ? -1 : this.regionOf[best];
        }
    }

    public static TextureColorRegions match(TextureSnapshot target, TextureSnapshot reference, TextureColorRegions referenceRegions) {
        return match(target, reference, referenceRegions, 0);
    }

    public static TextureColorRegions match(TextureSnapshot target, TextureSnapshot reference, TextureColorRegions referenceRegions, int quantizeShift) {
        int channelMask = 0xFF & (0xFF << quantizeShift);
        int colorMask = channelMask << 16 | channelMask << 8 | channelMask;
        int width = target.getWidth();
        int height = target.getHeight();
        int[] regionByPixel = new int[width * height];
        Arrays.fill(regionByPixel, -1);
        int regionCount = referenceRegions.getRegionCount();
        if (reference.getWidth() != referenceRegions.getWidth() || reference.getHeight() != referenceRegions.getHeight() || regionCount <= 0) {
            return TextureColorRegions.fromRegionByPixel(width, height, regionByPixel, 0);
        }
        Palette palette = buildPalette(reference, referenceRegions, regionCount, colorMask);
        if (palette.size() == 0) {
            return TextureColorRegions.fromRegionByPixel(width, height, regionByPixel, 0);
        }
        Map<Integer, Integer> regionByColor = new HashMap<>();
        for (int y = 0; y < height; ++y) {
            for (int x = 0; x < width; ++x) {
                if (target.getAlpha(x, y) <= 0) {
                    continue;
                }
                int rgb = target.getColor(x, y).getRGB() & colorMask;
                Integer region = regionByColor.get(rgb);
                if (region == null) {
                    region = palette.nearestRegion(rgb);
                    regionByColor.put(rgb, region);
                }
                regionByPixel[x + y * width] = region;
            }
        }
        return TextureColorRegions.fromRegionByPixel(width, height, regionByPixel, regionCount);
    }

    private static Palette buildPalette(TextureSnapshot reference, TextureColorRegions referenceRegions, int regionCount, int colorMask) {
        Map<Integer, int[]> votesByColor = new LinkedHashMap<>();
        for (int y = 0; y < reference.getHeight(); ++y) {
            for (int x = 0; x < reference.getWidth(); ++x) {
                if (reference.getAlpha(x, y) <= 0) {
                    continue;
                }
                int region = referenceRegions.getRegion(x, y);
                if (region < 0 || region >= regionCount) {
                    continue;
                }
                Color color = reference.getColor(x, y);
                int rgb = color.getRGB() & colorMask;
                int[] votes = votesByColor.get(rgb);
                if (votes == null) {
                    votes = new int[regionCount];
                    votesByColor.put(rgb, votes);
                }
                ++votes[region];
            }
        }
        List<double[]> labs = new ArrayList<>();
        int[] regionOf = new int[votesByColor.size()];
        int index = 0;
        for (Map.Entry<Integer, int[]> entry : votesByColor.entrySet()) {
            int[] votes = entry.getValue();
            int bestRegion = 0;
            for (int r = 1; r < votes.length; ++r) {
                if (votes[r] > votes[bestRegion]) {
                    bestRegion = r;
                }
            }
            regionOf[index++] = bestRegion;
            labs.add(toOklab(entry.getKey()));
        }
        return new Palette(regionOf, labs.toArray(new double[0][]));
    }

    private static double srgbToLinear(double c) {
        if (c <= 0.04045) {
            return c / 12.92;
        }
        return Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double[] toOklab(int rgb) {
        double lr = srgbToLinear(((rgb >> 16) & 0xFF) / 255.0);
        double lg = srgbToLinear(((rgb >> 8) & 0xFF) / 255.0);
        double lb = srgbToLinear((rgb & 0xFF) / 255.0);
        double l = 0.4122214708 * lr + 0.5363325363 * lg + 0.0514459929 * lb;
        double m = 0.2119034982 * lr + 0.6806995451 * lg + 0.1073969566 * lb;
        double s = 0.0883024619 * lr + 0.2817188376 * lg + 0.6299787005 * lb;
        double lc = Math.cbrt(l);
        double mc = Math.cbrt(m);
        double sc = Math.cbrt(s);
        double bigL = 0.2104542553 * lc + 0.7936177850 * mc - 0.0040720468 * sc;
        double a = 1.9779984951 * lc - 2.4285922050 * mc + 0.4505937099 * sc;
        double b = 0.0259040371 * lc + 0.7827717662 * mc - 0.8086757660 * sc;
        return new double[]{bigL * 100.0, a * 100.0, b * 100.0};
    }
}
package ColorMenu.modclass.recolor;

import java.awt.Color;
import necesse.gfx.gameTexture.GameTexture;

public class RegionMapCodec {

    private static final int EMPTY_MARKER = 0;

    public static GameTexture encode(TextureSnapshot snapshot, TextureColorRegions regions, String debugName) {
        int width = snapshot.getWidth();
        int height = snapshot.getHeight();
        GameTexture out = new GameTexture(debugName, width, height);
        out.setBlendQuality(GameTexture.BlendQuality.NEAREST);
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                int alpha = snapshot.getAlpha(x, y);
                if (alpha <= 0) {
                    continue;
                }
                int region = regions.getRegion(x, y);
                int marker = region < 0 ? EMPTY_MARKER : region + 1;
                out.setPixel(x, y, new Color(marker, marker, marker, alpha));
            }
        }
        return out;
    }

    public static TextureColorRegions decode(GameTexture encoded) {
        int width = encoded.getWidth();
        int height = encoded.getHeight();
        int[] regionByPixel = new int[width * height];
        int maxRegion = -1;
        for (int x = 0; x < width; ++x) {
            for (int y = 0; y < height; ++y) {
                Color pixel = encoded.getColor(x, y);
                int index = x + y * width;
                if (pixel.getAlpha() <= 0 || pixel.getRed() == EMPTY_MARKER) {
                    regionByPixel[index] = -1;
                    continue;
                }
                int region = pixel.getRed() - 1;
                regionByPixel[index] = region;
                if (region > maxRegion) {
                    maxRegion = region;
                }
            }
        }
        int regionCount = maxRegion >= 0 ? maxRegion + 1 : 0;
        return TextureColorRegions.fromRegionByPixel(width, height, regionByPixel, regionCount);
    }
}
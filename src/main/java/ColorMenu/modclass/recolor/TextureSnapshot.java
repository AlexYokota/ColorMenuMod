package ColorMenu.modclass.recolor;

import java.awt.Color;
import java.io.File;
import java.nio.ByteBuffer;
import necesse.engine.GlobalData;
import necesse.engine.util.GameUtils;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.res.ResourceEncoder;
import necesse.gfx.ui.GameTextureData;

public class TextureSnapshot {
    private final int width;
    private final int height;
    private final byte[] pixels;

    private TextureSnapshot(int width, int height, byte[] pixels) {
        this.width = width;
        this.height = height;
        this.pixels = pixels;
    }

    public int getWidth() {
        return this.width;
    }

    public int getHeight() {
        return this.height;
    }

    public int getAlpha(int x, int y) {
        return this.pixels[(x + y * this.width) * 4 + 3] & 0xFF;
    }

    public Color getColor(int x, int y) {
        int index = (x + y * this.width) * 4;
        return new Color(this.pixels[index] & 0xFF, this.pixels[index + 1] & 0xFF, this.pixels[index + 2] & 0xFF, this.pixels[index + 3] & 0xFF);
    }

    private static byte[] readAllPixels(GameTexture texture) {
        texture.ensureNotFinal();
        int width = texture.getWidth();
        int height = texture.getHeight();
        byte[] pixels = new byte[width * height * 4];
        ByteBuffer buffer = texture.buffer;
        buffer.position(0);
        buffer.get(pixels);
        return pixels;
    }

    private static TextureSnapshot captureFromLiveFinal(GameTexture texture) {
        try {
            int width = texture.getWidth();
            int height = texture.getHeight();
            GameTextureData data = texture.getData();
            byte[] pixels = data.getBuffer();
            if (pixels == null || pixels.length != width * height * 4) {
                System.out.println("ColorMenu debug: capture live readback returned " + (pixels == null ? -1 : pixels.length) + " bytes for " + texture.debugName + " expected " + width * height * 4);
                System.out.flush();
                return null;
            }
            return new TextureSnapshot(width, height, pixels);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: capture live readback exception for " + texture.debugName + ": " + e);
            System.out.flush();
            return null;
        }
    }

    public static TextureSnapshot capture(GameTexture texture) {
        GameTexture independent = TextureSnapshot.loadIndependentCopy(texture.debugName);
        if (independent == null) {
            TextureSnapshot live = TextureSnapshot.captureFromLiveFinal(texture);
            if (live != null) {
                return live;
            }
            System.out.println("ColorMenu debug: capture independent load and live readback failed for " + texture.debugName + ", using blank fallback");
            System.out.flush();
            int width = texture.getWidth();
            int height = texture.getHeight();
            return new TextureSnapshot(width, height, new byte[width * height * 4]);
        }
        int width = independent.getWidth();
        int height = independent.getHeight();
        byte[] pixels = TextureSnapshot.readAllPixels(independent);
        return new TextureSnapshot(width, height, pixels);
    }

    public static TextureSnapshot captureFromIndependent(GameTexture independent) {
        int width = independent.getWidth();
        int height = independent.getHeight();
        byte[] pixels = TextureSnapshot.readAllPixels(independent);
        return new TextureSnapshot(width, height, pixels);
    }

    public static TextureSnapshot captureSafely(GameTexture liveTexture) {
        if (liveTexture == null) {
            return null;
        }
        if (!liveTexture.isFinal()) {
            return TextureSnapshot.captureFromIndependent(liveTexture);
        }
        return TextureSnapshot.capture(liveTexture);
    }

    public static GameTexture loadIndependentCopy(String path) {
        try {
            byte[] data;
            File outsideFile = new File(GlobalData.rootPath() + "res/" + path);
            if (outsideFile.exists()) {
                data = GameUtils.loadByteFile(outsideFile);
            } else {
                data = ResourceEncoder.getResourceBytes(path);
            }
            return new GameTexture(path + " colormenusnapshot", data);
        } catch (Exception e) {
            return null;
        }
    }
}
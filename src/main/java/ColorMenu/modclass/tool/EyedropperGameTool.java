package ColorMenu.modclass.tool;

import java.awt.Color;
import java.nio.ByteBuffer;
import java.util.function.Consumer;
import necesse.engine.GlobalData;
import necesse.engine.gameTool.GameTool;
import necesse.engine.input.InputEvent;
import necesse.engine.state.MainGame;
import necesse.engine.util.GameMath;
import necesse.engine.window.GameWindow;
import necesse.engine.window.WindowManager;
import necesse.gfx.gameTooltips.GameTooltips;
import necesse.gfx.gameTooltips.StringTooltips;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.WallObject;
import necesse.level.maps.Level;
import necesse.level.maps.light.GameLight;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

public class EyedropperGameTool implements GameTool {

    private static final float MIN_LIGHT_FACTOR = 0.02f;

    private final Consumer<Color> onPicked;
    private final Runnable onCancelled;
    private boolean finished = false;

    public EyedropperGameTool(Consumer<Color> onPicked, Runnable onCancelled) {
        this.onPicked = onPicked;
        this.onCancelled = onCancelled;
    }

    private Color readPixelAt(int windowX, int windowY) {
        GameWindow window = WindowManager.getWindow();
        int width = window.getWidth();
        int height = window.getHeight();
        int glX = windowX;
        int glY = height - windowY - 1;
        if (glX < 0 || glY < 0 || glX >= width || glY >= height) {
            return null;
        }
        GL11.glReadBuffer(GL11.GL_FRONT);
        ByteBuffer buffer = BufferUtils.createByteBuffer(4);
        GL11.glReadPixels(glX, glY, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
        int r = buffer.get(0) & 0xFF;
        int g = buffer.get(1) & 0xFF;
        int b = buffer.get(2) & 0xFF;
        return new Color(r, g, b);
    }

    private float lightFactorAt(InputEvent event) {
        if (!(GlobalData.getCurrentState() instanceof MainGame)) {
            return 1.0f;
        }
        MainGame mainGame = (MainGame) GlobalData.getCurrentState();
        if (mainGame.formManager.isMouseOver(event)) {
            return 1.0f;
        }
        Level level = mainGame.getClient().getLevel();
        if (level == null) {
            return 1.0f;
        }
        int tileX = GameMath.getTileCoordinate(event.pos.sceneX + mainGame.getCamera().getX());
        int tileY = GameMath.getTileCoordinate(event.pos.sceneY + mainGame.getCamera().getY());
        GameObject object = level.getObject(tileX, tileY);
        GameLight light = object instanceof WallObject ? level.getLightLevelWall(tileX, tileY) : level.getLightLevel(tileX, tileY);
        if (light == null) {
            return 1.0f;
        }
        return light.getFloatLevel();
    }

    private Color removeLighting(Color picked, float factor) {
        if (factor >= 1.0f || factor < MIN_LIGHT_FACTOR) {
            return picked;
        }
        int r = Math.min(255, Math.round(picked.getRed() / factor));
        int g = Math.min(255, Math.round(picked.getGreen() / factor));
        int b = Math.min(255, Math.round(picked.getBlue() / factor));
        return new Color(r, g, b);
    }

    @Override
    public boolean inputEvent(InputEvent event) {
        if (this.finished) {
            return false;
        }
        if (event.getID() == -100) {
            EyedropperToolUtil.markConsumed(event);
            if (event.state) {
                Color picked = this.readPixelAt(event.pos.windowX, event.pos.windowY);
                if (picked != null) {
                    picked = this.removeLighting(picked, this.lightFactorAt(event));
                }
                this.finished = true;
                if (picked != null && this.onPicked != null) {
                    this.onPicked.accept(picked);
                }
                EyedropperToolUtil.endTools();
            }
            return true;
        }
        if (event.getID() == -99) {
            EyedropperToolUtil.markConsumed(event);
            if (!event.state) {
                EyedropperToolUtil.endTools();
            }
            return true;
        }
        return false;
    }

    @Override
    public void isCancelled() {
        this.cleanup();
    }

    @Override
    public void isCleared() {
        this.cleanup();
    }

    private void cleanup() {
        if (!this.finished) {
            this.finished = true;
            if (this.onCancelled != null) {
                this.onCancelled.run();
            }
        }
    }

    @Override
    public GameWindow.CURSOR getCursor() {
        return GameWindow.CURSOR.INTERACT;
    }

    @Override
    public GameTooltips getTooltips() {
        return new StringTooltips("Click to pick a color (right-click to cancel)");
    }
}

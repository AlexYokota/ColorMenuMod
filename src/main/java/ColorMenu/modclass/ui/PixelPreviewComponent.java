package ColorMenu.modclass.ui;

import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.input.InputEvent;
import necesse.engine.input.controller.ControllerEvent;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.forms.components.FormComponent;
import necesse.gfx.forms.controller.ControllerFocus;
import necesse.gfx.forms.controller.ControllerNavigationHandler;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.forms.position.FormPosition;
import necesse.gfx.forms.position.FormPositionContainer;
import necesse.gfx.gameTexture.GameTexture;

public class PixelPreviewComponent extends FormComponent implements FormPositionContainer {

    private FormPosition position;
    private final int pixelWidth;
    private final int pixelHeight;
    private final int scale;
    private GameTexture texture;
    private final ZoomPanController zoomPan;

    public PixelPreviewComponent(int x, int y, int pixelWidth, int pixelHeight, int scale) {
        this.position = new FormFixedPosition(x, y);
        this.pixelWidth = pixelWidth;
        this.pixelHeight = pixelHeight;
        this.scale = scale;
        this.zoomPan = new ZoomPanController(pixelWidth, pixelHeight, scale);
    }

    public void setSource(GameTexture texture, int sourceX, int sourceY) {
        if (texture == null) {
            this.texture = null;
            return;
        }
        GameTexture copy = new GameTexture("pixelpreview " + System.identityHashCode(this) + " " + System.nanoTime(), this.pixelWidth, this.pixelHeight);
        copy.copy(texture, 0, 0, sourceX, sourceY, this.pixelWidth, this.pixelHeight);
        copy.setBlendQuality(GameTexture.BlendQuality.NEAREST);
        this.texture = copy;
        this.zoomPan.reset();
    }

    @Override
    public void handleInputEvent(InputEvent event, TickManager tickManager, PlayerMob perspective) {
        if (this.texture == null) {
            return;
        }
        if (event.isMouseMoveEvent()) {
            if (this.zoomPan.isPanning()) {
                this.zoomPan.dragPan(event.pos.hudX, event.pos.hudY);
                event.useMove();
            }
            return;
        }
        if (event.isUsed()) {
            return;
        }
        if (event.isMouseWheelEvent()) {
            if (this.isMouseOver(event)) {
                int localX = event.pos.hudX - this.getX();
                int localY = event.pos.hudY - this.getY();
                if (this.zoomPan.handleWheel(event, localX, localY)) {
                    event.use();
                }
            }
            return;
        }
        if (event.getID() == -99) {
            if (event.state) {
                if (this.isMouseOver(event)) {
                    this.zoomPan.startPan(event.pos.hudX, event.pos.hudY);
                    event.use();
                }
            } else if (this.zoomPan.isPanning()) {
                this.zoomPan.endPan();
            }
        }
    }

    @Override
    public void handleControllerEvent(ControllerEvent event, TickManager tickManager, PlayerMob perspective) {
    }

    @Override
    public void addNextControllerFocus(List<ControllerFocus> list, int currentXOffset, int currentYOffset,
                                        ControllerNavigationHandler customNavigationHandler, Rectangle area, boolean draw) {
    }

    @Override
    public void draw(TickManager tickManager, PlayerMob perspective, Rectangle renderBox) {
        if (this.texture == null) {
            return;
        }
        int startX = this.zoomPan.getSectionStartX();
        int endX = this.zoomPan.getSectionEndX();
        int startY = this.zoomPan.getSectionStartY();
        int endY = this.zoomPan.getSectionEndY();
        this.texture.initDraw()
                .section(startX, endX, startY, endY)
                .size(this.pixelWidth * this.scale, this.pixelHeight * this.scale)
                .pos(this.getX(), this.getY())
                .draw();
    }

    @Override
    public List<Rectangle> getHitboxes() {
        return Collections.singletonList(new Rectangle(this.getX(), this.getY(), this.pixelWidth * this.scale, this.pixelHeight * this.scale));
    }

    @Override
    public FormPosition getPosition() {
        return this.position;
    }

    @Override
    public void setPosition(FormPosition position) {
        this.position = position;
    }
}
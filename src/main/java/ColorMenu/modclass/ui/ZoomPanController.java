package ColorMenu.modclass.ui;

import java.awt.Rectangle;
import necesse.engine.input.InputEvent;

public class ZoomPanController {

    public static final float MIN_ZOOM = 1f;
    public static final float MAX_ZOOM = 16f;
    public static final float ZOOM_STEP = 1.25f;

    private final int sourceWidth;
    private final int sourceHeight;
    private final float baseScale;
    private final int viewportWidth;
    private final int viewportHeight;

    private float zoom = MIN_ZOOM;
    private float panX = 0f;
    private float panY = 0f;

    private boolean panning;
    private int panStartHudX;
    private int panStartHudY;
    private float panStartPanX;
    private float panStartPanY;

    public ZoomPanController(int sourceWidth, int sourceHeight, float baseScale) {
        this.sourceWidth = sourceWidth;
        this.sourceHeight = sourceHeight;
        this.baseScale = baseScale;
        this.viewportWidth = Math.round(sourceWidth * baseScale);
        this.viewportHeight = Math.round(sourceHeight * baseScale);
    }

    public void reset() {
        this.zoom = MIN_ZOOM;
        this.panX = 0f;
        this.panY = 0f;
        this.panning = false;
    }

    public float getZoom() {
        return this.zoom;
    }

    private float getEffectiveScale() {
        return this.baseScale * this.zoom;
    }

    private float getVisibleSourceWidth() {
        return this.sourceWidth / this.zoom;
    }

    private float getVisibleSourceHeight() {
        return this.sourceHeight / this.zoom;
    }

    public int getSectionStartX() {
        return (int) Math.floor(this.panX);
    }

    public int getSectionStartY() {
        return (int) Math.floor(this.panY);
    }

    public int getSectionEndX() {
        int width = Math.max(1, Math.round(this.getVisibleSourceWidth()));
        int endX = this.getSectionStartX() + width;
        return Math.min(this.sourceWidth, endX);
    }

    public int getSectionEndY() {
        int height = Math.max(1, Math.round(this.getVisibleSourceHeight()));
        int endY = this.getSectionStartY() + height;
        return Math.min(this.sourceHeight, endY);
    }

    public boolean handleWheel(InputEvent event, int localMouseX, int localMouseY) {
        if (!event.isMouseWheelEvent()) {
            return false;
        }
        double wheelY = event.getMouseWheelY();
        if (wheelY == 0.0) {
            return false;
        }
        float effectiveScale = this.getEffectiveScale();
        float sourceUnderCursorX = this.panX + localMouseX / effectiveScale;
        float sourceUnderCursorY = this.panY + localMouseY / effectiveScale;

        float newZoom = wheelY > 0.0 ? this.zoom * ZOOM_STEP : this.zoom / ZOOM_STEP;
        if (newZoom < MIN_ZOOM) {
            newZoom = MIN_ZOOM;
        } else if (newZoom > MAX_ZOOM) {
            newZoom = MAX_ZOOM;
        }
        if (newZoom == this.zoom) {
            return false;
        }
        this.zoom = newZoom;

        float newEffectiveScale = this.getEffectiveScale();
        this.panX = sourceUnderCursorX - localMouseX / newEffectiveScale;
        this.panY = sourceUnderCursorY - localMouseY / newEffectiveScale;
        this.clampPan();
        return true;
    }

    public void startPan(int hudX, int hudY) {
        this.panning = true;
        this.panStartHudX = hudX;
        this.panStartHudY = hudY;
        this.panStartPanX = this.panX;
        this.panStartPanY = this.panY;
    }

    public boolean isPanning() {
        return this.panning;
    }

    public void dragPan(int hudX, int hudY) {
        if (!this.panning) {
            return;
        }
        float effectiveScale = this.getEffectiveScale();
        float deltaX = (hudX - this.panStartHudX) / effectiveScale;
        float deltaY = (hudY - this.panStartHudY) / effectiveScale;
        this.panX = this.panStartPanX - deltaX;
        this.panY = this.panStartPanY - deltaY;
        this.clampPan();
    }

    public void endPan() {
        this.panning = false;
    }

    public int viewportToSourceX(int localX) {
        int startX = this.getSectionStartX();
        int endX = this.getSectionEndX();
        int sectionWidth = Math.max(1, endX - startX);
        int clampedLocalX = Math.max(0, Math.min(this.viewportWidth - 1, localX));
        int offset = (int) Math.floor((double) clampedLocalX * sectionWidth / this.viewportWidth);
        int srcX = startX + offset;
        if (srcX >= this.sourceWidth) {
            srcX = this.sourceWidth - 1;
        }
        return srcX;
    }

    public int viewportToSourceY(int localY) {
        int startY = this.getSectionStartY();
        int endY = this.getSectionEndY();
        int sectionHeight = Math.max(1, endY - startY);
        int clampedLocalY = Math.max(0, Math.min(this.viewportHeight - 1, localY));
        int offset = (int) Math.floor((double) clampedLocalY * sectionHeight / this.viewportHeight);
        int srcY = startY + offset;
        if (srcY >= this.sourceHeight) {
            srcY = this.sourceHeight - 1;
        }
        return srcY;
    }

    public Rectangle sourceRectToViewportRect(int startPx, int startPy, int endPxExclusive, int endPyExclusive) {
        int sectionStartX = this.getSectionStartX();
        int sectionStartY = this.getSectionStartY();
        int sectionEndX = this.getSectionEndX();
        int sectionEndY = this.getSectionEndY();
        int sectionWidth = Math.max(1, sectionEndX - sectionStartX);
        int sectionHeight = Math.max(1, sectionEndY - sectionStartY);
        float scaleX = this.viewportWidth / (float) sectionWidth;
        float scaleY = this.viewportHeight / (float) sectionHeight;
        int localStartX = startPx - sectionStartX;
        int localStartY = startPy - sectionStartY;
        int localEndX = endPxExclusive - sectionStartX;
        int localEndY = endPyExclusive - sectionStartY;
        int screenX = Math.round(localStartX * scaleX);
        int screenY = Math.round(localStartY * scaleY);
        int screenX2 = Math.round(localEndX * scaleX);
        int screenY2 = Math.round(localEndY * scaleY);
        return new Rectangle(screenX, screenY, screenX2 - screenX, screenY2 - screenY);
    }

    private void clampPan() {
        float maxPanX = Math.max(0f, this.sourceWidth - this.getVisibleSourceWidth());
        float maxPanY = Math.max(0f, this.sourceHeight - this.getVisibleSourceHeight());
        if (this.panX < 0f) {
            this.panX = 0f;
        } else if (this.panX > maxPanX) {
            this.panX = maxPanX;
        }
        if (this.panY < 0f) {
            this.panY = 0f;
        } else if (this.panY > maxPanY) {
            this.panY = maxPanY;
        }
    }
}
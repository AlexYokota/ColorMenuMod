package ColorMenu.modclass.ui;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntSupplier;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.input.InputEvent;
import necesse.engine.input.controller.ControllerEvent;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.Renderer;
import necesse.gfx.forms.components.FormComponent;
import necesse.gfx.forms.controller.ControllerFocus;
import necesse.gfx.forms.controller.ControllerNavigationHandler;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.forms.position.FormPosition;
import necesse.gfx.forms.position.FormPositionContainer;
import necesse.gfx.gameTexture.GameTexture;
import ColorMenu.modclass.editor.RegionMapRenderer;
import ColorMenu.modclass.recolor.TextureRegionConfig;
import ColorMenu.modclass.recolor.TextureSnapshot;

public class PaintableRegionComponent extends FormComponent implements FormPositionContainer {

    public enum ToolMode {
        BRUSH,
        LINE
    }

    private static final int MAX_HISTORY = 10;
    private static final float PREVIEW_ALPHA = 0.55f;

    private FormPosition position;
    private final int pixelWidth;
    private final int pixelHeight;
    private final int scale;
    private final int snapSize;
    private final TextureSnapshot snapshot;
    private final int[] regionByPixel;
    private final IntSupplier activeRegionSupplier;
    private final ZoomPanController zoomPan;
    private GameTexture renderedTexture;
    private boolean painting;

    private ToolMode toolMode = ToolMode.BRUSH;
    private int brushSize = 1;
    private boolean lineDragging;
    private int lineStartX;
    private int lineStartY;
    private int hoverSrcX = -1;
    private int hoverSrcY = -1;

    private final Deque<int[]> undoStack = new ArrayDeque<>();
    private final Deque<int[]> redoStack = new ArrayDeque<>();
    private Runnable onHistoryChanged;

    public PaintableRegionComponent(int x, int y, TextureSnapshot snapshot, int[] regionByPixel, int scale, IntSupplier activeRegionSupplier) {
        this.position = new FormFixedPosition(x, y);
        this.pixelWidth = snapshot.getWidth();
        this.pixelHeight = snapshot.getHeight();
        this.snapshot = snapshot;
        this.regionByPixel = regionByPixel;
        this.scale = scale;
        this.snapSize = Math.max(1, TextureRegionConfig.visualPixelBlockSize);
        this.activeRegionSupplier = activeRegionSupplier;
        this.zoomPan = new ZoomPanController(this.pixelWidth, this.pixelHeight, scale);
        this.repaintTexture();
    }

    public int[] getRegionByPixel() {
        return this.regionByPixel;
    }

    public void setToolMode(ToolMode toolMode) {
        this.toolMode = toolMode;
        this.lineDragging = false;
    }

    public void setBrushSize(int brushSize) {
        this.brushSize = brushSize;
    }

    public void setOnHistoryChanged(Runnable onHistoryChanged) {
        this.onHistoryChanged = onHistoryChanged;
    }

    public boolean canUndo() {
        return !this.undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !this.redoStack.isEmpty();
    }

    public void undo() {
        if (this.undoStack.isEmpty()) {
            return;
        }
        int[] previous = this.undoStack.removeLast();
        this.redoStack.addLast(this.regionByPixel.clone());
        while (this.redoStack.size() > MAX_HISTORY) {
            this.redoStack.removeFirst();
        }
        System.arraycopy(previous, 0, this.regionByPixel, 0, previous.length);
        this.repaintTexture();
        this.notifyHistoryChanged();
    }

    public void redo() {
        if (this.redoStack.isEmpty()) {
            return;
        }
        int[] next = this.redoStack.removeLast();
        this.undoStack.addLast(this.regionByPixel.clone());
        while (this.undoStack.size() > MAX_HISTORY) {
            this.undoStack.removeFirst();
        }
        System.arraycopy(next, 0, this.regionByPixel, 0, next.length);
        this.repaintTexture();
        this.notifyHistoryChanged();
    }

    public void resetRegions(int[] source) {
        System.arraycopy(source, 0, this.regionByPixel, 0, source.length);
        this.undoStack.clear();
        this.redoStack.clear();
        this.notifyHistoryChanged();
        this.repaintTexture();
    }

    private void pushUndoSnapshot() {
        this.undoStack.addLast(this.regionByPixel.clone());
        while (this.undoStack.size() > MAX_HISTORY) {
            this.undoStack.removeFirst();
        }
        this.redoStack.clear();
        this.notifyHistoryChanged();
    }

    private void notifyHistoryChanged() {
        if (this.onHistoryChanged != null) {
            this.onHistoryChanged.run();
        }
    }

    private void repaintTexture() {
        this.renderedTexture = RegionMapRenderer.renderFromRegionArray(this.snapshot, this.regionByPixel, "paintregion " + System.identityHashCode(this) + " " + System.nanoTime());
    }

    private static long blockKey(int blockX, int blockY) {
        return ((long) blockX << 32) | (blockY & 0xFFFFFFFFL);
    }

    private void collectBlockBrush(int blockX, int blockY, Set<Long> out) {
        int half = (this.brushSize - 1) / 2;
        int maxBlockX = (this.pixelWidth - 1) / this.snapSize;
        int maxBlockY = (this.pixelHeight - 1) / this.snapSize;
        for (int ox = -half; ox <= half; ++ox) {
            int bx = blockX + ox;
            if (bx < 0 || bx > maxBlockX) {
                continue;
            }
            for (int oy = -half; oy <= half; ++oy) {
                int by = blockY + oy;
                if (by < 0 || by > maxBlockY) {
                    continue;
                }
                out.add(blockKey(bx, by));
            }
        }
    }

    private void collectBrushBlocks(int srcX, int srcY, Set<Long> out) {
        this.collectBlockBrush(srcX / this.snapSize, srcY / this.snapSize, out);
    }

    private void collectLineBlocks(int x0, int y0, int x1, int y1, Set<Long> out) {
        int bx0 = x0 / this.snapSize;
        int by0 = y0 / this.snapSize;
        int bx1 = x1 / this.snapSize;
        int by1 = y1 / this.snapSize;
        int dx = Math.abs(bx1 - bx0);
        int dy = -Math.abs(by1 - by0);
        int sx = bx0 < bx1 ? 1 : -1;
        int sy = by0 < by1 ? 1 : -1;
        int err = dx + dy;
        int x = bx0;
        int y = by0;
        while (true) {
            this.collectBlockBrush(x, y, out);
            if (x == bx1 && y == by1) {
                break;
            }
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y += sy;
            }
        }
    }

    private boolean applyBlocks(Set<Long> blocks) {
        int region = this.activeRegionSupplier.getAsInt();
        boolean changed = false;
        for (long key : blocks) {
            int blockX = (int) (key >> 32);
            int blockY = (int) key;
            int startX = blockX * this.snapSize;
            int startY = blockY * this.snapSize;
            for (int dx = 0; dx < this.snapSize; ++dx) {
                int px = startX + dx;
                if (px < 0 || px >= this.pixelWidth) {
                    continue;
                }
                for (int dy = 0; dy < this.snapSize; ++dy) {
                    int py = startY + dy;
                    if (py < 0 || py >= this.pixelHeight) {
                        continue;
                    }
                    if (this.snapshot.getAlpha(px, py) <= 0) {
                        continue;
                    }
                    int index = px + py * this.pixelWidth;
                    if (this.regionByPixel[index] != region) {
                        this.regionByPixel[index] = region;
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private void paintAt(int hudX, int hudY) {
        int localX = hudX - this.getX();
        int localY = hudY - this.getY();
        if (localX < 0 || localY < 0) {
            return;
        }
        int srcX = this.zoomPan.viewportToSourceX(localX);
        int srcY = this.zoomPan.viewportToSourceY(localY);
        if (srcX < 0 || srcX >= this.pixelWidth || srcY < 0 || srcY >= this.pixelHeight) {
            return;
        }
        this.hoverSrcX = srcX;
        this.hoverSrcY = srcY;
        Set<Long> blocks = new HashSet<>();
        this.collectBrushBlocks(srcX, srcY, blocks);
        if (this.applyBlocks(blocks)) {
            this.repaintTexture();
        }
    }

    private void commitLine() {
        Set<Long> blocks = new HashSet<>();
        this.collectLineBlocks(this.lineStartX, this.lineStartY, this.hoverSrcX, this.hoverSrcY, blocks);
        if (this.applyBlocks(blocks)) {
            this.repaintTexture();
        }
    }

    private void updateHover(int hudX, int hudY) {
        int localX = hudX - this.getX();
        int localY = hudY - this.getY();
        if (localX < 0 || localY < 0) {
            return;
        }
        int srcX = this.zoomPan.viewportToSourceX(localX);
        int srcY = this.zoomPan.viewportToSourceY(localY);
        if (srcX < 0 || srcX >= this.pixelWidth || srcY < 0 || srcY >= this.pixelHeight) {
            return;
        }
        this.hoverSrcX = srcX;
        this.hoverSrcY = srcY;
    }

    @Override
    public void handleInputEvent(InputEvent event, TickManager tickManager, PlayerMob perspective) {
        if (event.getID() == -100) {
            if (event.state) {
                if (this.isMouseOver(event)) {
                    int localX = event.pos.hudX - this.getX();
                    int localY = event.pos.hudY - this.getY();
                    int srcX = this.zoomPan.viewportToSourceX(localX);
                    int srcY = this.zoomPan.viewportToSourceY(localY);
                    this.pushUndoSnapshot();
                    if (this.toolMode == ToolMode.LINE) {
                        this.lineDragging = true;
                        this.lineStartX = srcX;
                        this.lineStartY = srcY;
                        this.hoverSrcX = srcX;
                        this.hoverSrcY = srcY;
                    } else {
                        this.painting = true;
                        this.paintAt(event.pos.hudX, event.pos.hudY);
                    }
                    event.use();
                }
            } else {
                if (this.lineDragging) {
                    this.commitLine();
                    this.lineDragging = false;
                }
                this.painting = false;
            }
            return;
        }
        if (event.getID() == -99) {
            if (event.state) {
                if (this.isMouseOver(event)) {
                    this.zoomPan.startPan(event.pos.hudX, event.pos.hudY);
                    event.use();
                }
            } else {
                this.zoomPan.endPan();
            }
            return;
        }
        if (event.isMouseMoveEvent()) {
            if (this.painting) {
                this.paintAt(event.pos.hudX, event.pos.hudY);
                event.useMove();
            } else if (this.lineDragging) {
                this.updateHover(event.pos.hudX, event.pos.hudY);
                event.useMove();
            } else if (this.zoomPan.isPanning()) {
                this.zoomPan.dragPan(event.pos.hudX, event.pos.hudY);
                event.useMove();
            } else if (this.isMouseOver(event)) {
                this.updateHover(event.pos.hudX, event.pos.hudY);
                event.useMove();
            } else {
                this.hoverSrcX = -1;
                this.hoverSrcY = -1;
            }
            return;
        }
        if (event.isMouseWheelEvent() && !event.isUsed() && this.isMouseOver(event)) {
            int localX = event.pos.hudX - this.getX();
            int localY = event.pos.hudY - this.getY();
            if (this.zoomPan.handleWheel(event, localX, localY)) {
                event.use();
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

    private void drawPreview() {
        Set<Long> blocks = new HashSet<>();
        if (this.lineDragging) {
            this.collectLineBlocks(this.lineStartX, this.lineStartY, this.hoverSrcX, this.hoverSrcY, blocks);
        } else if (this.hoverSrcX >= 0 && this.hoverSrcY >= 0) {
            this.collectBrushBlocks(this.hoverSrcX, this.hoverSrcY, blocks);
        } else {
            return;
        }
        int regionIndex = this.activeRegionSupplier.getAsInt();
        Color previewColor = regionIndex >= 0 && regionIndex < RegionMapRenderer.REGION_COLORS.length ? RegionMapRenderer.REGION_COLORS[regionIndex] : Color.WHITE;
        float red = previewColor.getRed() / 255f;
        float green = previewColor.getGreen() / 255f;
        float blue = previewColor.getBlue() / 255f;
        for (long key : blocks) {
            int blockX = (int) (key >> 32);
            int blockY = (int) key;
            int startPx = blockX * this.snapSize;
            int startPy = blockY * this.snapSize;
            int endPx = Math.min(this.pixelWidth, startPx + this.snapSize);
            int endPy = Math.min(this.pixelHeight, startPy + this.snapSize);
            if (endPx <= startPx || endPy <= startPy) {
                continue;
            }
            Rectangle screenRect = this.zoomPan.sourceRectToViewportRect(startPx, startPy, endPx, endPy);
            if (screenRect.width <= 0 || screenRect.height <= 0) {
                continue;
            }
            Renderer.initQuadDraw(screenRect.width, screenRect.height)
                    .color(red, green, blue, PREVIEW_ALPHA)
                    .draw(this.getX() + screenRect.x, this.getY() + screenRect.y);
        }
    }

    @Override
    public void draw(TickManager tickManager, PlayerMob perspective, Rectangle renderBox) {
        if (this.renderedTexture == null) {
            return;
        }
        int startX = this.zoomPan.getSectionStartX();
        int endX = this.zoomPan.getSectionEndX();
        int startY = this.zoomPan.getSectionStartY();
        int endY = this.zoomPan.getSectionEndY();
        this.renderedTexture.initDraw()
                .section(startX, endX, startY, endY)
                .size(this.pixelWidth * this.scale, this.pixelHeight * this.scale)
                .pos(this.getX(), this.getY())
                .draw();
        this.drawPreview();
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
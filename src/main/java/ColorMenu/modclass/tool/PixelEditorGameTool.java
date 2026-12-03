package ColorMenu.modclass.tool;

import java.util.ArrayList;
import java.util.List;
import ColorMenu.ColorMenuMod;
import ColorMenu.modclass.editor.PixelEditorLauncher;
import ColorMenu.modclass.patch.RecolorPatchSupport;
import ColorMenu.modclass.patch.TileRecolorSupport;
import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.GlobalData;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.gameTool.GameTool;
import necesse.engine.input.InputEvent;
import necesse.engine.state.MainGame;
import necesse.engine.util.GameMath;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.Renderer;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.SortedDrawable;
import necesse.gfx.gameTooltips.GameTooltips;
import necesse.gfx.gameTooltips.StringTooltips;
import necesse.gfx.ui.HUD;
import necesse.level.maps.Level;
import necesse.level.maps.LevelObject;
import necesse.level.maps.hudManager.HudDrawElement;

public class PixelEditorGameTool implements GameTool {

    private static final int AUTO_LAYER = -2;

    private final ColorMenuForm menuForm;
    private HudDrawElement hudElement;
    private int targetLayer = AUTO_LAYER;

    public PixelEditorGameTool(ColorMenuForm menuForm) {
        this.menuForm = menuForm;
    }

    public Level getLevel() {
        if (!(GlobalData.getCurrentState() instanceof MainGame)) {
            return null;
        }
        return ((MainGame) GlobalData.getCurrentState()).getClient().getLevel();
    }

    @Override
    public void init() {
        Level level = this.getLevel();
        if (level == null) {
            PixelEditorToolUtil.endTools();
            return;
        }
        if (this.hudElement != null) {
            this.hudElement.remove();
        }
        this.hudElement = new HudDrawElement() {
            @Override
            public void addDrawables(List<SortedDrawable> list, GameCamera camera, PlayerMob perspective) {
                int tileX = GameMath.getTileCoordinate(PixelEditorGameTool.this.getMouseX());
                int tileY = GameMath.getTileCoordinate(PixelEditorGameTool.this.getMouseY());
                list.add(new SortedDrawable() {
                    @Override
                    public int getPriority() {
                        return Integer.MIN_VALUE;
                    }

                    @Override
                    public void draw(TickManager tickManager) {
                        Renderer.initQuadDraw(32, 32)
                                .color(0.2f, 0.6f, 1.0f, 0.25f)
                                .draw(camera.getTileDrawX(tileX), camera.getTileDrawY(tileY));
                        HUD.tileBoundOptions(camera, tileX, tileY, tileX, tileY).draw();
                    }
                });
            }
        };
        level.hudManager.addElement(this.hudElement);
    }

    private List<Integer> getAvailableLayers(Level level, int tileX, int tileY) {
        List<Integer> availableLayers = new ArrayList<>();
        for (int layerID = 0; layerID < ObjectLayerScan.count(); ++layerID) {
            LevelObject picked = new LevelObject(level, layerID, tileX, tileY);
            if (picked.object.getID() != 0 && RecolorPatchSupport.isRecolorable(picked.object)) {
                availableLayers.add(layerID);
            }
        }
        return availableLayers;
    }

    private List<Integer> buildCycleOptions(Level level, int tileX, int tileY) {
        List<Integer> options = new ArrayList<>(this.getAvailableLayers(level, tileX, tileY));
        if (TileRecolorSupport.isPixelEditableTile(level, tileX, tileY)) {
            options.add(TileRecolorSupport.TILE_LAYER_ID);
        }
        return options;
    }

    private void cycleTargetLayer(Level level) {
        int tileX = GameMath.getTileCoordinate(this.getMouseX());
        int tileY = GameMath.getTileCoordinate(this.getMouseY());
        List<Integer> options = this.buildCycleOptions(level, tileX, tileY);
        if (options.isEmpty()) {
            this.targetLayer = AUTO_LAYER;
            return;
        }
        int currentIndex = options.indexOf(this.targetLayer);
        if (currentIndex < 0 || currentIndex + 1 >= options.size()) {
            this.targetLayer = options.get(0);
        } else {
            this.targetLayer = options.get(currentIndex + 1);
        }
    }

    private int resolveTargetLayer(Level level, int tileX, int tileY) {
        if (this.targetLayer == TileRecolorSupport.TILE_LAYER_ID) {
            return TileRecolorSupport.TILE_LAYER_ID;
        }
        if (this.targetLayer == AUTO_LAYER) {
            List<Integer> availableLayers = this.getAvailableLayers(level, tileX, tileY);
            if (availableLayers.isEmpty()) {
                return AUTO_LAYER;
            }
            return availableLayers.get(0);
        }
        return this.targetLayer;
    }

    private String describeTarget(Level level) {
        int tileX = GameMath.getTileCoordinate(this.getMouseX());
        int tileY = GameMath.getTileCoordinate(this.getMouseY());
        if (this.targetLayer == TileRecolorSupport.TILE_LAYER_ID) {
            if (TileRecolorSupport.isPixelEditableTile(level, tileX, tileY)) {
                return "ColorMenu: editing floor tile " + level.getTile(tileX, tileY).getStringID() + " (press R to cycle, click to edit)";
            }
            return "ColorMenu: editing floor tile (not colorable here, press R to cycle)";
        }
        if (this.targetLayer == AUTO_LAYER) {
            List<Integer> availableLayers = this.getAvailableLayers(level, tileX, tileY);
            if (availableLayers.isEmpty()) {
                return "ColorMenu: no editable object here";
            }
            LevelObject picked = new LevelObject(level, availableLayers.get(0), tileX, tileY);
            return "ColorMenu: editing " + picked.object.getStringID() + " (press R to cycle, click to edit)";
        }
        LevelObject picked = new LevelObject(level, this.targetLayer, tileX, tileY);
        if (picked.object.getID() == 0 || !RecolorPatchSupport.isRecolorable(picked.object)) {
            return "ColorMenu: editing layer " + ObjectLayerScan.label(this.targetLayer) + " (empty here, press R to cycle)";
        }
        return "ColorMenu: editing " + picked.object.getStringID() + " on layer " + ObjectLayerScan.label(this.targetLayer) + " (press R to cycle, click to edit)";
    }

    @Override
    public boolean inputEvent(InputEvent event) {
        if (!(GlobalData.getCurrentState() instanceof MainGame)) {
            return false;
        }
        if (((MainGame) GlobalData.getCurrentState()).formManager.isMouseOver(event)) {
            return false;
        }
        if (ColorMenuMod.CYCLE_LAYER_CONTROL != null && event.getID() == ColorMenuMod.CYCLE_LAYER_CONTROL.getKey()) {
            if (event.state) {
                Level level = this.getLevel();
                if (level != null) {
                    this.cycleTargetLayer(level);
                }
            }
            return true;
        }
        if (event.getID() == -100) {
            if (event.state) {
                Level level = this.getLevel();
                if (level != null) {
                    int tileX = GameMath.getTileCoordinate(this.getMouseX());
                    int tileY = GameMath.getTileCoordinate(this.getMouseY());
                    int resolvedLayer = this.resolveTargetLayer(level, tileX, tileY);
                    if (resolvedLayer != AUTO_LAYER) {
                        PixelEditorLauncher.openFor(this.menuForm, level, resolvedLayer, tileX, tileY);
                    }
                }
            }
            return true;
        }
        if (event.getID() == -99) {
            if (!event.state) {
                PixelEditorToolUtil.endTools();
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

    @Override
    public GameTooltips getTooltips() {
        Level level = this.getLevel();
        if (level == null) {
            return null;
        }
        return new StringTooltips(this.describeTarget(level));
    }

    private void cleanup() {
        if (this.hudElement != null) {
            this.hudElement.remove();
        }
    }
}
package ColorMenu.modclass.tool;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import ColorMenu.ColorMenuMod;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.editor.PixelPieceSourceKeyResolver;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignSet;
import ColorMenu.modclass.patch.TileRecolorSupport;
import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.GlobalData;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.gameTool.GameTool;
import necesse.engine.input.InputEvent;
import necesse.engine.network.client.Client;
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
import necesse.level.maps.hudManager.HudDrawElement;

public class VariantApplyGameTool implements GameTool {

    private static final int MAX_DRAG_SIDE = 20;
    private static final int AUTO_LAYER = -2;
    private static final int ALL_LAYERS = -1;

    private final ColorMenuForm menuForm;
    private final String variantName;
    private boolean dragging;
    private int dragStartTileX;
    private int dragStartTileY;
    private HudDrawElement hudElement;
    private int targetLayer = AUTO_LAYER;

    public VariantApplyGameTool(ColorMenuForm menuForm, String variantName) {
        this.menuForm = menuForm;
        this.variantName = variantName;
    }

    public Level getLevel() {
        if (!(GlobalData.getCurrentState() instanceof MainGame)) {
            return null;
        }
        return ((MainGame) GlobalData.getCurrentState()).getClient().getLevel();
    }

    public Client getClient() {
        if (!(GlobalData.getCurrentState() instanceof MainGame)) {
            return null;
        }
        return ((MainGame) GlobalData.getCurrentState()).getClient();
    }

    @Override
    public void init() {
        Level level = this.getLevel();
        if (level == null) {
            VariantApplyToolUtil.endTools();
            return;
        }
        if (this.hudElement != null) {
            this.hudElement.remove();
        }
        this.hudElement = new HudDrawElement() {
            @Override
            public void addDrawables(List<SortedDrawable> list, GameCamera camera, PlayerMob perspective) {
                if (!VariantApplyGameTool.this.dragging) {
                    return;
                }
                int endTileX = GameMath.getTileCoordinate(VariantApplyGameTool.this.getMouseX());
                int endTileY = GameMath.getTileCoordinate(VariantApplyGameTool.this.getMouseY());
                int[] bounds = ColorMenuToolUtil.clampDragBounds(
                        VariantApplyGameTool.this.dragStartTileX, VariantApplyGameTool.this.dragStartTileY,
                        endTileX, endTileY, MAX_DRAG_SIDE);
                int minX = bounds[0], minY = bounds[1], maxX = bounds[2], maxY = bounds[3];
                list.add(new SortedDrawable() {
                    @Override
                    public int getPriority() {
                        return Integer.MIN_VALUE;
                    }

                    @Override
                    public void draw(TickManager tickManager) {
                        Renderer.initQuadDraw((maxX - minX + 1) * 32, (maxY - minY + 1) * 32)
                                .color(1.0f, 0.6f, 0.0f, 0.2f)
                                .draw(camera.getTileDrawX(minX), camera.getTileDrawY(minY));
                        HUD.tileBoundOptions(camera, minX, minY, maxX, maxY).draw();
                    }
                });
            }
        };
        level.hudManager.addElement(this.hudElement);
    }

    private List<Integer> getAvailableLayers(Level level, int tileX, int tileY) {
        List<Integer> availableLayers = new ArrayList<>();
        for (int layerID = 0; layerID < ObjectLayerScan.count(); ++layerID) {
            if (PixelPieceSourceKeyResolver.resolveForLayer(level, layerID, tileX, tileY) != null) {
                availableLayers.add(layerID);
            }
        }
        return availableLayers;
    }

    private List<Integer> buildCycleOptions(Level level, int tileX, int tileY) {
        List<Integer> options = new ArrayList<>(this.getAvailableLayers(level, tileX, tileY));
        if (!options.isEmpty()) {
            options.add(ALL_LAYERS);
        }
        if (PixelPieceSourceKeyResolver.resolveForLayer(level, TileRecolorSupport.TILE_LAYER_ID, tileX, tileY) != null) {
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

    private String describeTarget(Level level) {
        int tileX = GameMath.getTileCoordinate(this.getMouseX());
        int tileY = GameMath.getTileCoordinate(this.getMouseY());
        if (this.targetLayer == TileRecolorSupport.TILE_LAYER_ID) {
            boolean colorable = PixelPieceSourceKeyResolver.resolveForLayer(level, TileRecolorSupport.TILE_LAYER_ID, tileX, tileY) != null;
            return colorable
                    ? "ColorMenu: applying '" + this.variantName + "' to floor tile (press R to cycle)"
                    : "ColorMenu: targeting floor tile (not colorable here, press R to cycle)";
        }
        if (this.targetLayer == ALL_LAYERS) {
            return "ColorMenu: applying '" + this.variantName + "' to ALL objects on this tile (press R to cycle)";
        }
        if (this.targetLayer == AUTO_LAYER) {
            List<Integer> availableLayers = this.getAvailableLayers(level, tileX, tileY);
            if (availableLayers.isEmpty()) {
                return "ColorMenu: no eligible object here";
            }
            return "ColorMenu: applying '" + this.variantName + "' (press R to cycle)";
        }
        String sourceKey = PixelPieceSourceKeyResolver.resolveForLayer(level, this.targetLayer, tileX, tileY);
        if (sourceKey == null) {
            return "ColorMenu: targeting layer " + ObjectLayerScan.label(this.targetLayer) + " (empty here, press R to cycle)";
        }
        return "ColorMenu: applying '" + this.variantName + "' on layer " + ObjectLayerScan.label(this.targetLayer) + " (press R to cycle)";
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
            Level level = this.getLevel();
            if (level == null) {
                return true;
            }
            if (event.state) {
                this.dragging = true;
                this.dragStartTileX = GameMath.getTileCoordinate(this.getMouseX());
                this.dragStartTileY = GameMath.getTileCoordinate(this.getMouseY());
            } else if (this.dragging) {
                this.dragging = false;
                Client client = this.getClient();
                if (client == null) {
                    return true;
                }
                int endTileX = GameMath.getTileCoordinate(this.getMouseX());
                int endTileY = GameMath.getTileCoordinate(this.getMouseY());
                int[] bounds = ColorMenuToolUtil.clampDragBounds(
                        this.dragStartTileX, this.dragStartTileY, endTileX, endTileY, MAX_DRAG_SIDE);
                int minX = bounds[0], minY = bounds[1], maxX = bounds[2], maxY = bounds[3];
                String worldKey = TileColorWorldContext.getWorldKey(level);
                String levelStringID = level.getIdentifier().stringID;
                for (int tx = minX; tx <= maxX; ++tx) {
                    for (int ty = minY; ty <= maxY; ++ty) {
                        if (this.targetLayer == TileRecolorSupport.TILE_LAYER_ID) {
                            String sourceKey = PixelPieceSourceKeyResolver.resolveForLayer(level, TileRecolorSupport.TILE_LAYER_ID, tx, ty);
                            if (sourceKey != null) {
                                this.applyVariant(client, sourceKey, worldKey, levelStringID, tx, ty);
                            }
                            continue;
                        }
                        List<Integer> layersToApply;
                        if (this.targetLayer == ALL_LAYERS) {
                            layersToApply = new ArrayList<>();
                            for (int layerID = 0; layerID < ObjectLayerScan.count(); ++layerID) {
                                layersToApply.add(layerID);
                            }
                        } else if (this.targetLayer == AUTO_LAYER) {
                            List<Integer> available = this.getAvailableLayers(level, tx, ty);
                            layersToApply = available.isEmpty() ? new ArrayList<>() : List.of(available.get(0));
                        } else {
                            layersToApply = List.of(this.targetLayer);
                        }
                        for (int layerID : layersToApply) {
                            String sourceKey = PixelPieceSourceKeyResolver.resolveForLayer(level, layerID, tx, ty);
                            if (sourceKey == null) {
                                continue;
                            }
                            Point masterTile = PixelPieceSourceKeyResolver.resolveMasterTile(level, layerID, tx, ty);
                            this.applyVariant(client, sourceKey, worldKey, levelStringID, masterTile.x, masterTile.y);
                        }
                    }
                }
            }
            return true;
        }
        if (event.getID() == -99) {
            if (!event.state) {
                VariantApplyToolUtil.endTools();
            }
            return true;
        }
        return false;
    }

    private void applyVariant(Client client, String sourceKey, String worldKey, String levelStringID, int tileX, int tileY) {
        PixelPieceKey key = PixelPieceKey.thisInstance(sourceKey, "", worldKey, levelStringID, tileX, tileY);
        client.network.sendPacket(new PacketColorMenuVariantAssignSet(key.toAddressString(), this.variantName));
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
        this.menuForm.setHidden(false);
    }
}
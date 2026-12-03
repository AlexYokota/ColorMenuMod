package ColorMenu.modclass.tool;

import java.awt.Color;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ColorMenu.ColorMenuMod;
import ColorMenu.modclass.color.PieceVariantAssignmentStore;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.ObjectColorAliases;
import ColorMenu.modclass.color.TileColorKey;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.editor.PixelPieceSourceKeyResolver;
import ColorMenu.modclass.packet.PacketColorMenuTileColorSet;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignSet;
import ColorMenu.modclass.patch.RecolorPatchSupport;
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
import necesse.level.maps.LevelObject;
import necesse.level.maps.hudManager.HudDrawElement;
import necesse.level.maps.multiTile.MultiTile;

public class ColorMenuCopyGameTool implements GameTool {

    private static final int MAX_DRAG_SIDE = 20;
    private static final int AUTO_LAYER = -2;

    private final ColorMenuForm menuForm;
    private boolean dragging;
    private int dragStartTileX;
    private int dragStartTileY;
    private HudDrawElement hudElement;
    private int pickTargetLayer = AUTO_LAYER;

    private boolean sourceCaptured;
    private int sourceLayer;
    private String sourceObjectStringID;
    private Color[] sourceColors;
    private String sourceVariantName;

    public ColorMenuCopyGameTool(ColorMenuForm menuForm) {
        this.menuForm = menuForm;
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
            ColorMenuCopyToolUtil.endTools();
            return;
        }
        if (this.hudElement != null) {
            this.hudElement.remove();
        }
        this.hudElement = new HudDrawElement() {
            @Override
            public void addDrawables(List<SortedDrawable> list, GameCamera camera, PlayerMob perspective) {
                if (!ColorMenuCopyGameTool.this.sourceCaptured || !ColorMenuCopyGameTool.this.dragging) {
                    return;
                }
                int endTileX = GameMath.getTileCoordinate(ColorMenuCopyGameTool.this.getMouseX());
                int endTileY = GameMath.getTileCoordinate(ColorMenuCopyGameTool.this.getMouseY());
                int[] bounds = ColorMenuToolUtil.clampDragBounds(
                        ColorMenuCopyGameTool.this.dragStartTileX, ColorMenuCopyGameTool.this.dragStartTileY,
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
                                .color(0.2f, 0.5f, 1.0f, 0.2f)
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
            LevelObject picked = new LevelObject(level, layerID, tileX, tileY);
            if (picked.object.getID() != 0 && RecolorPatchSupport.isRecolorable(picked.object)) {
                availableLayers.add(layerID);
            }
        }
        return availableLayers;
    }

    private List<Integer> buildPickCycleOptions(Level level, int tileX, int tileY) {
        List<Integer> options = new ArrayList<>(this.getAvailableLayers(level, tileX, tileY));
        if (TileRecolorSupport.isColorableTile(level, tileX, tileY)) {
            options.add(TileRecolorSupport.TILE_LAYER_ID);
        }
        return options;
    }

    private void cyclePickTargetLayer(Level level) {
        int tileX = GameMath.getTileCoordinate(this.getMouseX());
        int tileY = GameMath.getTileCoordinate(this.getMouseY());
        List<Integer> options = this.buildPickCycleOptions(level, tileX, tileY);
        if (options.isEmpty()) {
            this.pickTargetLayer = AUTO_LAYER;
            return;
        }
        int currentIndex = options.indexOf(this.pickTargetLayer);
        if (currentIndex < 0 || currentIndex + 1 >= options.size()) {
            this.pickTargetLayer = options.get(0);
        } else {
            this.pickTargetLayer = options.get(currentIndex + 1);
        }
    }

    private String describeTarget(Level level) {
        if (this.sourceCaptured) {
            String variantSuffix = this.sourceVariantName != null ? " with variant '" + this.sourceVariantName + "'" : "";
            return "ColorMenu: copying " + this.sourceObjectStringID + variantSuffix + " — drag a box to apply to matching pieces";
        }
        int tileX = GameMath.getTileCoordinate(this.getMouseX());
        int tileY = GameMath.getTileCoordinate(this.getMouseY());
        if (this.pickTargetLayer == TileRecolorSupport.TILE_LAYER_ID) {
            if (TileRecolorSupport.isColorableTile(level, tileX, tileY)) {
                return "ColorMenu: copy source floor tile " + level.getTile(tileX, tileY).getStringID() + " (press R to cycle, click to pick)";
            }
            return "ColorMenu: targeting floor tile (not colorable here, press R to cycle)";
        }
        if (this.pickTargetLayer == AUTO_LAYER) {
            List<Integer> availableLayers = this.getAvailableLayers(level, tileX, tileY);
            if (availableLayers.isEmpty()) {
                return "ColorMenu: no colorable object here";
            }
            LevelObject picked = new LevelObject(level, availableLayers.get(0), tileX, tileY);
            return "ColorMenu: copy source " + picked.object.getStringID() + " (press R to cycle, click to pick)";
        }
        LevelObject picked = new LevelObject(level, this.pickTargetLayer, tileX, tileY);
        if (picked.object.getID() == 0 || !RecolorPatchSupport.isRecolorable(picked.object)) {
            return "ColorMenu: targeting layer " + ObjectLayerScan.label(this.pickTargetLayer) + " (empty here, press R to cycle)";
        }
        return "ColorMenu: copy source " + picked.object.getStringID() + " on layer " + ObjectLayerScan.label(this.pickTargetLayer) + " (press R to cycle, click to pick)";
    }

    private boolean tryCaptureSource(Level level, int tileX, int tileY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;

        if (this.pickTargetLayer == TileRecolorSupport.TILE_LAYER_ID) {
            if (!TileRecolorSupport.isColorableTile(level, tileX, tileY)) {
                return false;
            }
            String objectStringID = level.getTile(tileX, tileY).getStringID();
            Color[] colors = TileColorStore.get(worldKey, levelStringID, objectStringID, TileRecolorSupport.TILE_LAYER_ID, tileX, tileY);
            if (colors == null) {
                return false;
            }
            String sourceKey = PixelPieceSourceKeyResolver.resolveForLayer(level, TileRecolorSupport.TILE_LAYER_ID, tileX, tileY);
            String variantName = sourceKey == null ? null : PieceVariantAssignmentStore.get(PixelPieceKey.thisInstance(sourceKey, "", worldKey, levelStringID, tileX, tileY));
            this.sourceLayer = TileRecolorSupport.TILE_LAYER_ID;
            this.sourceObjectStringID = objectStringID;
            this.sourceColors = colors;
            this.sourceVariantName = variantName;
            this.sourceCaptured = true;
            return true;
        }

        int layerID;
        if (this.pickTargetLayer == AUTO_LAYER) {
            List<Integer> available = this.getAvailableLayers(level, tileX, tileY);
            if (available.isEmpty()) {
                return false;
            }
            layerID = available.get(0);
        } else {
            layerID = this.pickTargetLayer;
        }

        LevelObject picked = new LevelObject(level, layerID, tileX, tileY);
        if (picked.object.getID() == 0 || !RecolorPatchSupport.isRecolorable(picked.object)) {
            return false;
        }
        MultiTile multiTile = picked.getMultiTile();
        Optional<Point> masterPos = multiTile.getMasterTilePos(picked.tileX, picked.tileY);
        int masterTileX = masterPos.isPresent() ? masterPos.get().x : picked.tileX;
        int masterTileY = masterPos.isPresent() ? masterPos.get().y : picked.tileY;
        String objectStringID = picked.object.getStringID();
        Color[] colors = TileColorStore.get(worldKey, levelStringID, objectStringID, layerID, masterTileX, masterTileY);
        if (colors == null) {
            return false;
        }
        String sourceKey = PixelPieceSourceKeyResolver.resolveForLayer(level, layerID, tileX, tileY);
        String variantName = sourceKey == null ? null : PieceVariantAssignmentStore.get(PixelPieceKey.thisInstance(sourceKey, "", worldKey, levelStringID, masterTileX, masterTileY));
        this.sourceLayer = layerID;
        this.sourceObjectStringID = ObjectColorAliases.canonical(objectStringID);
        this.sourceColors = colors;
        this.sourceVariantName = variantName;
        this.sourceCaptured = true;
        return true;
    }

    private void applyToMatchingPieces(Client client, Level level, int minX, int minY, int maxX, int maxY) {
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        for (int tx = minX; tx <= maxX; ++tx) {
            for (int ty = minY; ty <= maxY; ++ty) {
                if (this.sourceLayer == TileRecolorSupport.TILE_LAYER_ID) {
                    if (!TileRecolorSupport.isColorableTile(level, tx, ty)) {
                        continue;
                    }
                    if (!level.getTile(tx, ty).getStringID().equals(this.sourceObjectStringID)) {
                        continue;
                    }
                    TileColorKey key = new TileColorKey(worldKey, levelStringID, this.sourceObjectStringID, TileRecolorSupport.TILE_LAYER_ID, tx, ty);
                    client.network.sendPacket(new PacketColorMenuTileColorSet(key, this.sourceColors));
                    if (this.sourceVariantName != null) {
                        String matchSourceKey = PixelPieceSourceKeyResolver.resolveForLayer(level, TileRecolorSupport.TILE_LAYER_ID, tx, ty);
                        if (matchSourceKey != null) {
                            PixelPieceKey pieceKey = PixelPieceKey.thisInstance(matchSourceKey, "", worldKey, levelStringID, tx, ty);
                            client.network.sendPacket(new PacketColorMenuVariantAssignSet(pieceKey.toAddressString(), this.sourceVariantName));
                        }
                    }
                    continue;
                }
                LevelObject picked = new LevelObject(level, this.sourceLayer, tx, ty);
                if (picked.object.getID() == 0 || !RecolorPatchSupport.isRecolorable(picked.object)) {
                    continue;
                }
                if (!ObjectColorAliases.canonical(picked.object.getStringID()).equals(this.sourceObjectStringID)) {
                    continue;
                }
                MultiTile multiTile = picked.getMultiTile();
                Optional<Point> masterPos = multiTile.getMasterTilePos(picked.tileX, picked.tileY);
                int masterTileX = masterPos.isPresent() ? masterPos.get().x : picked.tileX;
                int masterTileY = masterPos.isPresent() ? masterPos.get().y : picked.tileY;
                TileColorKey key = new TileColorKey(worldKey, levelStringID, this.sourceObjectStringID, this.sourceLayer, masterTileX, masterTileY);
                client.network.sendPacket(new PacketColorMenuTileColorSet(key, this.sourceColors));
                if (this.sourceVariantName != null) {
                    String matchSourceKey = PixelPieceSourceKeyResolver.resolveForLayer(level, this.sourceLayer, tx, ty);
                    if (matchSourceKey != null) {
                        PixelPieceKey pieceKey = PixelPieceKey.thisInstance(matchSourceKey, "", worldKey, levelStringID, masterTileX, masterTileY);
                        client.network.sendPacket(new PacketColorMenuVariantAssignSet(pieceKey.toAddressString(), this.sourceVariantName));
                    }
                }
            }
        }
    }

    private void resetToPicking() {
        this.sourceCaptured = false;
        this.sourceObjectStringID = null;
        this.sourceColors = null;
        this.sourceVariantName = null;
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
            if (event.state && !this.sourceCaptured) {
                Level level = this.getLevel();
                if (level != null) {
                    this.cyclePickTargetLayer(level);
                }
            }
            return true;
        }
        if (event.getID() == -100) {
            Level level = this.getLevel();
            if (level == null) {
                return true;
            }
            if (!this.sourceCaptured) {
                if (event.state) {
                    int tileX = GameMath.getTileCoordinate(this.getMouseX());
                    int tileY = GameMath.getTileCoordinate(this.getMouseY());
                    this.tryCaptureSource(level, tileX, tileY);
                }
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
                    this.resetToPicking();
                    return true;
                }
                int endTileX = GameMath.getTileCoordinate(this.getMouseX());
                int endTileY = GameMath.getTileCoordinate(this.getMouseY());
                int[] bounds = ColorMenuToolUtil.clampDragBounds(
                        this.dragStartTileX, this.dragStartTileY, endTileX, endTileY, MAX_DRAG_SIDE);
                this.applyToMatchingPieces(client, level, bounds[0], bounds[1], bounds[2], bounds[3]);
                this.resetToPicking();
            }
            return true;
        }
        if (event.getID() == -99) {
            if (!event.state) {
                if (this.sourceCaptured) {
                    this.resetToPicking();
                } else {
                    ColorMenuCopyToolUtil.endTools();
                }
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
        this.menuForm.setHidden(false);
    }
}
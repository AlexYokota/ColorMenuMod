package ColorMenu.modclass.editor;

import java.awt.Point;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import ColorMenu.modclass.color.ObjectColorAliases;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.patch.CarpetRecolorSupport;
import ColorMenu.modclass.patch.EdgedTileRecolorSupport;
import ColorMenu.modclass.patch.GenericRecolorSupport;
import ColorMenu.modclass.patch.ObservedTextureFieldRegistry;
import ColorMenu.modclass.patch.PlantRecolorSupport;
import ColorMenu.modclass.patch.RecolorPatchSupport;
import ColorMenu.modclass.patch.SplatEdgeRecolorSupport;
import ColorMenu.modclass.patch.TileRecolorSupport;
import ColorMenu.modclass.patch.WallRecolorSupport;
import ColorMenu.modclass.tool.PixelEditorToolUtil;
import ColorMenu.modclass.ui.ColorMenuForm;
import ColorMenu.modclass.ui.PixelEditorForm;
import necesse.engine.GlobalData;
import necesse.engine.state.MainGame;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.GrassObject;
import necesse.level.gameObject.ModularCarpetObject;
import necesse.level.gameObject.WallObject;
import necesse.level.gameTile.EdgedTiledTexture;
import necesse.level.gameTile.GameTile;
import necesse.level.gameTile.TerrainSplatterTile;
import necesse.level.maps.Level;
import necesse.level.maps.LevelObject;
import necesse.level.maps.multiTile.MultiTile;
import necesse.level.maps.splattingManager.SplattingOptions;

public class PixelEditorLauncher {

    private static PixelEditorForm currentForm;

    public static void openFor(ColorMenuForm menuForm, Level level, int layerID, int tileX, int tileY) {
        if (layerID == TileRecolorSupport.TILE_LAYER_ID) {
            openForTile(level, tileX, tileY);
            return;
        }

        LevelObject picked = new LevelObject(level, layerID, tileX, tileY);
        GameObject object = picked.object;
        if (object.getID() == 0 || !RecolorPatchSupport.isRecolorable(object)) {
            System.out.println("ColorMenu debug: pixel editor found nothing recolorable on layer " + layerID + " at " + tileX + "," + tileY);
            System.out.flush();
            PixelEditorToolUtil.endTools();
            return;
        }

        if (object instanceof WallObject) {
            openForWall((WallObject) object, level, tileX, tileY);
            return;
        }

        if (CarpetRecolorSupport.isModularCarpet(object)) {
            openForCarpet((ModularCarpetObject) object, level, tileX, tileY);
            return;
        }

        if (PlantRecolorSupport.isPlant(object)) {
            openForPlant((GrassObject) object, level, tileX, tileY);
            return;
        }

        List<PixelEditorForm.PieceInput> pieceInputs = new ArrayList<>();

        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        byte rotation = level.getObjectRotation(layerID, tileX, tileY);
        MultiTile multiTile = object.getMultiTile(rotation);
        Optional<Point> masterPos = multiTile.getMasterTilePos(tileX, tileY);
        int masterTileX = masterPos.isPresent() ? masterPos.get().x : tileX;
        int masterTileY = masterPos.isPresent() ? masterPos.get().y : tileY;

        GameTexture wholeTexture;
        String editSourceKey;
        GameObject resolvedOwner = RecolorPatchSupport.resolveTextureOwner(object);
        GameObject textureObject = resolvedOwner != null ? resolvedOwner : object;
        String observedFieldName = ObservedTextureFieldRegistry.getObservedFieldName(worldKey, levelStringID, masterTileX, masterTileY, textureObject.getStringID());
        Field observedField = observedFieldName == null ? null : GenericRecolorSupport.findTextureFieldByName(textureObject.getClass(), observedFieldName);
        if (observedField != null) {
            wholeTexture = GenericRecolorSupport.readTextureField(textureObject, observedField);
            editSourceKey = ObjectColorAliases.canonicalSourceKey(GenericRecolorSupport.sourceKeyForField(textureObject, observedField));
        } else {
            wholeTexture = GenericRecolorSupport.getCurrentTexture(textureObject);
            editSourceKey = ObjectColorAliases.canonical(textureObject.getStringID());
        }

        if (wholeTexture != null) {
            PixelEditorForm.EditableContext genericContext = new PixelEditorForm.EditableContext(editSourceKey, worldKey, levelStringID, masterTileX, masterTileY);
            pieceInputs.add(new PixelEditorForm.PieceInput(wholeTexture, genericContext));
        } else {
            List<SpritePieceRecorder.RecordedPiece> pieces = dedupe(DetectedPieceCache.resolve(object, level, tileX, tileY));
            if (pieces.isEmpty()) {
                System.out.println("ColorMenu debug: " + object.getStringID() + " has no SharedTextureDrawOptions pieces and no readable texture field, cannot open pixel editor");
                System.out.flush();
                PixelEditorToolUtil.endTools();
                return;
            }
            for (SpritePieceRecorder.RecordedPiece piece : pieces) {
                GameTexture vanillaPieceCopy = new GameTexture("vanillapiece " + object.getStringID() + " " + System.nanoTime(), piece.width, piece.height);
                vanillaPieceCopy.copy(piece.texture, 0, 0, piece.startX, piece.startY, piece.width, piece.height);
                pieceInputs.add(new PixelEditorForm.PieceInput(vanillaPieceCopy, null));
            }
        }

        openFormWith(object.getStringID(), pieceInputs);
    }

    private static void openForPlant(GrassObject plant, Level level, int tileX, int tileY) {
        GameTexture sheet = PlantRecolorSupport.getEditableSheet(plant);
        String sourceKey = PlantRecolorSupport.resolveSourceKey(plant);
        if (sheet == null || sourceKey == null) {
            System.out.println("ColorMenu debug: pixel editor found no sprite sheet for plant " + plant.getStringID());
            System.out.flush();
            PixelEditorToolUtil.endTools();
            return;
        }
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        PixelEditorForm.EditableContext context = new PixelEditorForm.EditableContext(sourceKey, worldKey, levelStringID, tileX, tileY);
        List<PixelEditorForm.PieceInput> pieceInputs = new ArrayList<>();
        pieceInputs.add(new PixelEditorForm.PieceInput(sheet, context));
        openFormWith(plant.getStringID(), pieceInputs);
    }

    private static void openForWall(WallObject wallObject, Level level, int tileX, int tileY) {
        GameTexture wallTexture = WallRecolorSupport.getVanillaWallTexture(wallObject);
        if (wallTexture == null) {
            System.out.println("ColorMenu debug: pixel editor could not load wall texture for " + wallObject.getStringID());
            System.out.flush();
            PixelEditorToolUtil.endTools();
            return;
        }

        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        PixelEditorForm.EditableContext wallContext = new PixelEditorForm.EditableContext(wallObject.getStringID(), worldKey, levelStringID, tileX, tileY);

        List<PixelEditorForm.PieceInput> pieceInputs = new ArrayList<>();
        pieceInputs.add(new PixelEditorForm.PieceInput(wallTexture, wallContext));

        GameTexture outlineTexture = WallRecolorSupport.getVanillaOutlineTexture(wallObject);
        if (outlineTexture != null) {
            pieceInputs.add(new PixelEditorForm.PieceInput(outlineTexture, null));
        }

        openFormWith(wallObject.getStringID(), pieceInputs);
    }

    private static void openForCarpet(ModularCarpetObject carpet, Level level, int tileX, int tileY) {
        GameTexture variant = CarpetRecolorSupport.getVanillaVariant(carpet, tileX, tileY);
        if (variant == null) {
            System.out.println("ColorMenu debug: pixel editor could not build carpet variant for " + carpet.getStringID());
            System.out.flush();
            PixelEditorToolUtil.endTools();
            return;
        }

        List<PixelEditorForm.PieceInput> pieceInputs = new ArrayList<>();
        String variantKey = CarpetRecolorSupport.getVariantSourceKey(carpet, tileX, tileY);
        if (variantKey != null) {
            String worldKey = TileColorWorldContext.getWorldKey(level);
            String levelStringID = level.getIdentifier().stringID;
            PixelEditorForm.EditableContext carpetContext = new PixelEditorForm.EditableContext(variantKey, worldKey, levelStringID, tileX, tileY);
            pieceInputs.add(new PixelEditorForm.PieceInput(variant, carpetContext));
        } else {
            pieceInputs.add(new PixelEditorForm.PieceInput(variant, null));
        }

        openFormWith(carpet.getStringID(), pieceInputs);
    }

    private static void openForTile(Level level, int tileX, int tileY) {
        if (!TileRecolorSupport.isColorableTile(level, tileX, tileY)) {
            System.out.println("ColorMenu debug: pixel editor found no colorable floor tile at " + tileX + "," + tileY);
            System.out.flush();
            PixelEditorToolUtil.endTools();
            return;
        }

        GameTile tile = level.getTile(tileX, tileY);
        GameTexture vanillaPiece;
        String sourceKey;
        if (tile instanceof EdgedTiledTexture) {
            EdgedTiledTexture edgedTile = (EdgedTiledTexture) tile;
            vanillaPiece = EdgedTileRecolorSupport.getVanillaCell(edgedTile, level, tileX, tileY);
            sourceKey = EdgedTileRecolorSupport.getCellSourceKey(edgedTile, tileX, tileY);
        } else if (tile instanceof TerrainSplatterTile) {
            TerrainSplatterTile terrainTile = (TerrainSplatterTile) tile;
            SplattingOptions splat = level.regionManager.getSplatTiles(tileX, tileY);
            if (splat != null) {
                vanillaPiece = SplatEdgeRecolorSupport.getVanillaComposite(terrainTile, splat, level, tileX, tileY);
                sourceKey = SplatEdgeRecolorSupport.getCompositeSourceKey(tileX, tileY, level);
            } else {
                vanillaPiece = TileRecolorSupport.getVanillaPiece(terrainTile, level, tileX, tileY);
                sourceKey = TileRecolorSupport.getPieceSourceKey(terrainTile, level, tileX, tileY);
            }
        } else {
            vanillaPiece = null;
            sourceKey = null;
        }

        if (vanillaPiece == null) {
            System.out.println("ColorMenu debug: pixel editor could not build a vanilla piece for floor tile " + tile.getStringID() + " at " + tileX + "," + tileY);
            System.out.flush();
            PixelEditorToolUtil.endTools();
            return;
        }

        List<PixelEditorForm.PieceInput> pieceInputs = new ArrayList<>();
        if (sourceKey != null) {
            String worldKey = TileColorWorldContext.getWorldKey(level);
            String levelStringID = level.getIdentifier().stringID;
            PixelEditorForm.EditableContext tileContext = new PixelEditorForm.EditableContext(sourceKey, worldKey, levelStringID, tileX, tileY);
            pieceInputs.add(new PixelEditorForm.PieceInput(vanillaPiece, tileContext));
        } else {
            pieceInputs.add(new PixelEditorForm.PieceInput(vanillaPiece, null));
        }

        openFormWith(tile.getStringID(), pieceInputs);
    }

    private static void openFormWith(String label, List<PixelEditorForm.PieceInput> pieces) {
        if (currentForm != null) {
            currentForm.close();
        }

        PixelEditorForm form = new PixelEditorForm(label + " pixel editor", pieces);
        currentForm = form;

        if (GlobalData.getCurrentState() instanceof MainGame) {
            ((MainGame) GlobalData.getCurrentState()).formManager.addComponent(form);
            form.tryPutOnTop();
        }
        PixelEditorToolUtil.endTools();
    }

    private static List<SpritePieceRecorder.RecordedPiece> dedupe(List<SpritePieceRecorder.RecordedPiece> pieces) {
        List<SpritePieceRecorder.RecordedPiece> result = new ArrayList<>();
        for (SpritePieceRecorder.RecordedPiece piece : pieces) {
            boolean duplicate = false;
            for (SpritePieceRecorder.RecordedPiece existing : result) {
                if (existing.texture == piece.texture && existing.startX == piece.startX && existing.startY == piece.startY && existing.width == piece.width && existing.height == piece.height) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                result.add(piece);
            }
        }
        return result;
    }
}
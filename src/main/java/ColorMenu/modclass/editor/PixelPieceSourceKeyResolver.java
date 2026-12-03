package ColorMenu.modclass.editor;

import java.awt.Point;
import java.util.Optional;
import ColorMenu.modclass.color.ObjectColorAliases;
import ColorMenu.modclass.patch.CarpetRecolorSupport;
import ColorMenu.modclass.patch.EdgedTileRecolorSupport;
import ColorMenu.modclass.patch.GenericRecolorSupport;
import ColorMenu.modclass.patch.PlantRecolorSupport;
import ColorMenu.modclass.patch.RecolorPatchSupport;
import ColorMenu.modclass.patch.SplatEdgeRecolorSupport;
import ColorMenu.modclass.patch.TileRecolorSupport;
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

public class PixelPieceSourceKeyResolver {

    public static String resolveForLayer(Level level, int layerID, int tileX, int tileY) {
        if (layerID == TileRecolorSupport.TILE_LAYER_ID) {
            return resolveForTile(level, tileX, tileY);
        }

        LevelObject picked = new LevelObject(level, layerID, tileX, tileY);
        GameObject object = picked.object;
        if (object.getID() == 0 || !RecolorPatchSupport.isRecolorable(object)) {
            return null;
        }

        if (object instanceof WallObject) {
            return ((WallObject) object).getStringID();
        }

        if (PlantRecolorSupport.isPlant(object)) {
            return PlantRecolorSupport.resolveSourceKey((GrassObject) object);
        }

        if (CarpetRecolorSupport.isModularCarpet(object)) {
            return CarpetRecolorSupport.getVariantSourceKey((ModularCarpetObject) object, tileX, tileY);
        }

        GameObject textureObject = RecolorPatchSupport.resolveTextureOwner(object);
        if (textureObject != null && GenericRecolorSupport.hasTextureField(textureObject.getClass())) {
            return ObjectColorAliases.canonical(textureObject.getStringID());
        }

        return null;
    }

    public static Point resolveMasterTile(Level level, int layerID, int tileX, int tileY) {
        if (layerID == TileRecolorSupport.TILE_LAYER_ID) {
            return new Point(tileX, tileY);
        }
        LevelObject picked = new LevelObject(level, layerID, tileX, tileY);
        if (picked.object.getID() == 0) {
            return new Point(tileX, tileY);
        }
        MultiTile multiTile = picked.getMultiTile();
        Optional<Point> masterPos = multiTile.getMasterTilePos(picked.tileX, picked.tileY);
        return masterPos.isPresent() ? masterPos.get() : new Point(picked.tileX, picked.tileY);
    }

    private static String resolveForTile(Level level, int tileX, int tileY) {
        if (!TileRecolorSupport.isColorableTile(level, tileX, tileY)) {
            return null;
        }
        GameTile tile = level.getTile(tileX, tileY);
        if (tile instanceof EdgedTiledTexture) {
            return EdgedTileRecolorSupport.getCellSourceKey((EdgedTiledTexture) tile, tileX, tileY);
        }
        if (tile instanceof TerrainSplatterTile) {
            TerrainSplatterTile terrainTile = (TerrainSplatterTile) tile;
            SplattingOptions splat = level.regionManager.getSplatTiles(tileX, tileY);
            if (splat != null) {
                return SplatEdgeRecolorSupport.getCompositeSourceKey(tileX, tileY, level);
            }
            return TileRecolorSupport.getPieceSourceKey(terrainTile, level, tileX, tileY);
        }
        return null;
    }
}
package ColorMenu.modclass.patch;

import java.util.ArrayList;
import java.util.List;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.registries.ObjectRegistry;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.WallDoorObject;
import necesse.level.gameObject.WallObject;
import necesse.level.maps.Level;
import necesse.level.maps.regionSystem.Region;
import necesse.level.maps.regionSystem.layers.ObjectLayerAbstract;
import necesse.level.maps.regionSystem.layers.ObjectRegionLayer;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = ObjectRegionLayer.class, name = "addObjectDrawablesByRegion", arguments = {List.class, OrderableDrawables.class, Level.class, int.class, int.class, TickManager.class, GameCamera.class, PlayerMob.class})
public class ObjectRegionLayerRecolorPatch {

    @Advice.OnMethodEnter
    public static ObjectDrawSwapState onEnter(@Advice.This ObjectRegionLayer regionLayer, @Advice.FieldValue(value = "region") Region region, @Advice.FieldValue(value = "layers") ObjectLayerAbstract[] layers, @Advice.Argument(0) List<LevelSortedDrawable> list, @Advice.Argument(2) Level level, @Advice.Argument(3) int regionTileX, @Advice.Argument(4) int regionTileY, @Advice.Argument(6) GameCamera camera, @Advice.Argument(7) PlayerMob perspective) {
        int tileX = regionTileX + region.tileXOffset;
        int tileY = regionTileY + region.tileYOffset;

        List<GameObject> candidateObjects = new ArrayList<>();
        List<Integer> candidateLayers = new ArrayList<>();

        GameObject layer0Object = regionLayer.getObjectByRegion(0, regionTileX, regionTileY);
        candidateObjects.add(layer0Object);
        candidateLayers.add(0);

        for (int layerID = 1; layerID < layers.length; ++layerID) {
            int extraObjectID = regionLayer.getObjectIDByRegion(layerID, regionTileX, regionTileY);
            candidateObjects.add(extraObjectID == 0 ? null : ObjectRegistry.getObject(extraObjectID));
            candidateLayers.add(layerID);
        }

        List<WallObject> lockedWallObjects = new ArrayList<>();
        for (int i = 0; i < candidateObjects.size(); ++i) {
            GameObject candidate = candidateObjects.get(i);
            if (!(candidate instanceof WallDoorObject)) {
                continue;
            }
            WallDoorObject door = (WallDoorObject) candidate;
            WallObject wallObject = DoorRecolorSupport.getWallObject(door);
            if (wallObject == null) {
                continue;
            }
            WallRecolorSupport.lockWall(wallObject);
            lockedWallObjects.add(wallObject);
            int layerID = candidateLayers.get(i);
            if (DoorRecolorSupport.hasPendingColor(door, level, layerID, tileX, tileY)) {
                DoorRecolorSupport.addColoredOverlay(door, level, layerID, tileX, tileY, camera, perspective, list);
            }
        }

        List<TileDrawContext.Entry> drawEntries = new ArrayList<>();
        for (int i = 0; i < candidateObjects.size(); ++i) {
            GameObject candidate = candidateObjects.get(i);
            if (candidate == null) {
                continue;
            }
            drawEntries.add(new TileDrawContext.Entry(candidate, candidateLayers.get(i)));
        }
        TileDrawContext.push(new TileDrawContext.Frame(level, tileX, tileY, drawEntries));

        return new ObjectDrawSwapState(lockedWallObjects);
    }

    @Advice.OnMethodExit(onThrowable = Throwable.class)
    public static void onExit(@Advice.Enter ObjectDrawSwapState state) {
        TileDrawContext.pop();
        for (WallObject wallObject : state.lockedWallObjects) {
            WallRecolorSupport.unlockWall(wallObject);
        }
    }
}
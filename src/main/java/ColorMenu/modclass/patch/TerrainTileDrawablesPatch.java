package ColorMenu.modclass.patch;

import java.util.List;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelTileLiquidDrawOptions;
import necesse.gfx.drawables.LevelTileTerrainDrawOptions;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.level.gameTile.TerrainSplatterTile;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = TerrainSplatterTile.class, name = "addDrawables", arguments = {LevelTileTerrainDrawOptions.class, LevelTileLiquidDrawOptions.class, LevelTileTerrainDrawOptions.class, OrderableDrawables.class, List.class, Level.class, int.class, int.class, GameCamera.class, TickManager.class, PlayerMob.class})
public class TerrainTileDrawablesPatch {

    @Advice.OnMethodExit
    public static void onExit(@Advice.This TerrainSplatterTile tile, @Advice.Argument(0) LevelTileTerrainDrawOptions underLiquidList, @Advice.Argument(5) Level level, @Advice.Argument(6) int tileX, @Advice.Argument(7) int tileY, @Advice.Argument(8) GameCamera camera) {
        TileRecolorSupport.addColoredOverlay(tile, level, tileX, tileY, camera, underLiquidList);
    }
}
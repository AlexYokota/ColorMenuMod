package ColorMenu.modclass.patch;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.gfx.drawables.LevelTileLiquidDrawOptions;
import necesse.level.gameTile.LiquidTile;
import necesse.level.maps.Level;
import necesse.level.maps.biomes.Biome;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = LiquidTile.class, name = "addFullDrawables", arguments = {LevelTileLiquidDrawOptions.class, Level.class, int.class, int.class, int.class, int.class, Biome.class, int.class, int.class})
public class LiquidSimpleDrawPatch {

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    public static boolean onEnter(@Advice.This LiquidTile tile, @Advice.Argument(0) LevelTileLiquidDrawOptions liquidList, @Advice.Argument(1) Level level, @Advice.Argument(2) int tileX, @Advice.Argument(3) int tileY, @Advice.Argument(4) int spriteX, @Advice.Argument(5) int spriteY, @Advice.Argument(6) Biome biome, @Advice.Argument(7) int drawX, @Advice.Argument(8) int drawY) {
        return LiquidRecolorSupport.tryAddSimple(tile, liquidList, level, tileX, tileY, spriteX, spriteY, biome, drawX, drawY);
    }
}
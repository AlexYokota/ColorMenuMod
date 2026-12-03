package ColorMenu.modclass.patch;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.gfx.drawables.LevelTileLiquidDrawOptions;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = LevelTileLiquidDrawOptions.class, name = "draw", arguments = {})
public class LiquidDrawExtrasPatch {

    @Advice.OnMethodExit
    public static void onExit(@Advice.This LevelTileLiquidDrawOptions liquidList) {
        LiquidRecolorSupport.drawExtras(liquidList);
    }
}
package ColorMenu.modclass.patch;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.gfx.drawOptions.texture.TextureDrawOptions;
import necesse.gfx.gameTexture.AbstractGameTexture;
import necesse.gfx.gameTexture.GameTexture;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = TextureDrawOptions.class, name = "initDraw", arguments = {AbstractGameTexture.class})
public class TextureDrawOptionsInitPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.Argument(value = 0, readOnly = false) AbstractGameTexture texture) {
        if (!(texture instanceof GameTexture)) {
            return;
        }
        GameTexture recolored = GenericRecolorSupport.resolveDrawTexture((GameTexture) texture);
        if (recolored != null && recolored != texture) {
            texture = recolored;
        }
    }
}

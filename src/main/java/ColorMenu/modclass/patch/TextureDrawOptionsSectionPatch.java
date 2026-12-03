package ColorMenu.modclass.patch;

import ColorMenu.modclass.editor.SpritePieceRecorder;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.gfx.drawOptions.texture.TextureDrawOptionsStart;
import necesse.gfx.gameTexture.GameTexture;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = TextureDrawOptionsStart.class, name = "section", arguments = {int.class, int.class, int.class, int.class})
public class TextureDrawOptionsSectionPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This TextureDrawOptionsStart start, @Advice.Argument(0) int startX, @Advice.Argument(1) int endX, @Advice.Argument(2) int startY, @Advice.Argument(3) int endY) {
        if (start.texture instanceof GameTexture) {
            int x = Math.min(startX, endX);
            int y = Math.min(startY, endY);
            SpritePieceRecorder.recordRawIfActive((GameTexture) start.texture, x, y, Math.abs(endX - startX), Math.abs(endY - startY));
        }
    }
}
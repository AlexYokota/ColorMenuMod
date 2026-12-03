package ColorMenu.modclass.patch;

import ColorMenu.modclass.editor.SpritePieceRecorder;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.gfx.drawOptions.texture.TextureDrawOptionsStart;
import necesse.gfx.gameTexture.GameTexture;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = TextureDrawOptionsStart.class, name = "sprite", arguments = {int.class, int.class, int.class, int.class})
public class TextureDrawOptionsSpritePatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This TextureDrawOptionsStart start, @Advice.Argument(0) int spriteX, @Advice.Argument(1) int spriteY, @Advice.Argument(2) int spriteWidth, @Advice.Argument(3) int spriteHeight) {
        if (start.texture instanceof GameTexture) {
            SpritePieceRecorder.recordRawIfActive((GameTexture) start.texture, spriteX * spriteWidth, spriteY * spriteHeight, spriteWidth, spriteHeight);
        }
    }
}
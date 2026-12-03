package ColorMenu.modclass.patch;

import ColorMenu.modclass.editor.SpritePieceRecorder;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.gfx.drawOptions.texture.SharedTextureDrawOptions;
import necesse.gfx.gameTexture.GameTextureSection;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = SharedTextureDrawOptions.class, name = "add", arguments = {GameTextureSection.class})
public class SharedTextureDrawOptionsAddPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.Argument(0) GameTextureSection section) {
        SpritePieceRecorder.recordIfActive(section);
    }
}
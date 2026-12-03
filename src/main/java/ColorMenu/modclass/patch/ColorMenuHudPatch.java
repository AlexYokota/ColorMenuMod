package ColorMenu.modclass.patch;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.network.client.Client;
import necesse.gfx.forms.MainGameFormManager;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = MainGameFormManager.class, name = "setup", arguments = {})
public class ColorMenuHudPatch {

    @Advice.OnMethodExit
    static void onExit(@Advice.This MainGameFormManager formManager, @Advice.FieldValue(value = "client") Client client) {
        ColorMenuHudPatchLogic.apply(formManager, client);
    }
}
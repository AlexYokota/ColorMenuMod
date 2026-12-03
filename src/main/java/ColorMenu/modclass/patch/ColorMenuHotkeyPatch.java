package ColorMenu.modclass.patch;

import ColorMenu.ColorMenuMod;
import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.network.client.Client;
import necesse.engine.state.MainGame;
import necesse.engine.window.GameWindow;
import necesse.gfx.forms.components.FormTypingComponent;
import net.bytebuddy.asm.Advice;

@ModMethodPatch(target = MainGame.class, name = "frameTick", arguments = {TickManager.class, GameWindow.class})
public class ColorMenuHotkeyPatch {

    @Advice.OnMethodExit
    static void onExit(@Advice.This MainGame game, @Advice.FieldValue(value = "client") Client client) {
        if (ColorMenuMod.OPEN_MENU_CONTROL == null) {
            return;
        }
        if (!game.isRunning() || client == null || client.isDead) {
            return;
        }
        if (FormTypingComponent.isCurrentlyTyping()) {
            return;
        }
        if (ColorMenuMod.OPEN_MENU_CONTROL.isPressed()) {
            ColorMenuForm.toggle();
        }
    }
}
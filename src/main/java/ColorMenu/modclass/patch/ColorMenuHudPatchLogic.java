package ColorMenu.modclass.patch;

import java.awt.Color;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.packet.PacketColorMenuInitialSyncRequest;
import ColorMenu.modclass.ui.ColorMenuForm;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.network.client.Client;
import necesse.gfx.forms.MainGameFormManager;
import necesse.gfx.forms.components.FormButton;
import necesse.gfx.forms.components.FormContentIconButton;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.ui.ButtonColor;
import necesse.gfx.ui.ButtonTexture;

public class ColorMenuHudPatchLogic {

    public static void apply(MainGameFormManager formManager, Client client) {
        ColorMenuForm menuForm = new ColorMenuForm("colorMenu");
        formManager.addComponent(menuForm);
        menuForm.setHidden(true);

        ButtonTexture quickbarIcon = new ButtonTexture(GameTexture.fromFile("colormenu/colormenu.png"), Color.WHITE);
        FormContentIconButton quickbarButton = new FormContentIconButton(
                0, 0, FormInputSize.SIZE_32, ButtonColor.BASE, quickbarIcon, new LocalMessage("ui", "colormenu_icon"));
        quickbarButton.onClicked(e -> {
            ((FormButton) e.from).startCooldown(500);
            ColorMenuForm.toggle();
        });
        formManager.rightQuickbar.addButton(quickbarButton);

        if (client != null) {
            TileColorWorldContext.setOverrideWorldKey(null);
            client.network.sendPacket(new PacketColorMenuInitialSyncRequest());
        }
    }
}
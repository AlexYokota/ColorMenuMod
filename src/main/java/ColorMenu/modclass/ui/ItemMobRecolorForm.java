package ColorMenu.modclass.ui;

import java.awt.Color;
import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import ColorMenu.modclass.itemmob.ItemInstanceRecolorTarget;
import ColorMenu.modclass.itemmob.ItemInventorySlotAddress;
import ColorMenu.modclass.itemmob.ItemMobRecolorTarget;
import ColorMenu.modclass.itemmob.PetMountResolver;
import ColorMenu.modclass.packet.PacketColorMenuItemQuickColorSet;
import necesse.engine.GlobalData;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.state.MainGame;
import necesse.engine.network.client.Client;
import necesse.engine.window.WindowManager;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormTextButton;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.ui.ButtonColor;
import necesse.inventory.InventoryItem;
import necesse.level.maps.Level;

public class ItemMobRecolorForm extends Form {

    public static final int SLOT_COUNT = 5;

    private static final int PADDING = 4;
    private static final int ELEMENT_WIDTH = 32 + PADDING * 2;
    private static final int BUTTON_HEIGHT = 24;
    private static final int BUTTON_GAP = 2;
    private static final int ROW_GAP = 10;
    private static final int LABEL_GAP = 8;
    private static final int SWATCH_ROW_BUFFER = 6;
    private static final int PICKER_ROW_HEIGHT = 32 + PADDING;
    private static final int SWATCH_ROW_HEIGHT = 32 + PADDING;
    private static final int FORM_WIDTH = (SLOT_COUNT + 1) * ELEMENT_WIDTH;
    private static final int FORM_HEIGHT = PICKER_ROW_HEIGHT + SWATCH_ROW_HEIGHT + SWATCH_ROW_BUFFER + BUTTON_HEIGHT * 3 + BUTTON_GAP * 2 + ROW_GAP;

    private static ItemMobRecolorForm instance;

    private final ColorMenuSlotComponent[] slots = new ColorMenuSlotComponent[SLOT_COUNT];
    private final Color[] regionColors = new Color[SLOT_COUNT];
    private ItemMobPickerSlotComponent pickerSlot;

    public ItemMobRecolorForm(String name) {
        super(name, FORM_WIDTH, FORM_HEIGHT);
        instance = this;
        this.setPosition(new AboveMainFormPosition(FORM_WIDTH, FORM_HEIGHT));

        PlayerMob player = getLocalPlayer();

        this.pickerSlot = this.addComponent(new ItemMobPickerSlotComponent(PADDING, PADDING, player, this::onItemSelected));

        int labelX = PADDING + 32 + LABEL_GAP;
        this.addComponent(new TextLabelComponent(labelX, PADDING, FORM_WIDTH - labelX - PADDING, 32, "(select item)", Color.WHITE));

        int swatchY = PICKER_ROW_HEIGHT + ROW_GAP;
        for (int i = 0; i < SLOT_COUNT; ++i) {
            int index = i;
            ColorMenuSlotComponent slot = new ColorMenuSlotComponent(index, index * ELEMENT_WIDTH + PADDING, swatchY, null, (regionIndex, color) -> this.regionColors[regionIndex] = color, true, this);
            slot.setTooltips(new LocalMessage("ui", "colormenu_slot_regioncolor"));
            this.slots[i] = this.addComponent(slot);
        }

        int buttonY = swatchY + SWATCH_ROW_HEIGHT + SWATCH_ROW_BUFFER;
        FormTextButton applyButton = this.addComponent(new FormTextButton("Apply", PADDING, buttonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        applyButton.onClicked(e -> this.applyQuick());
        buttonY += BUTTON_HEIGHT + BUTTON_GAP;

        FormTextButton pixelEditorButton = this.addComponent(new FormTextButton("Pixel Editor", PADDING, buttonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        pixelEditorButton.onClicked(e -> this.openPixelEditor());
        buttonY += BUTTON_HEIGHT + BUTTON_GAP;

        FormTextButton closeButton = this.addComponent(new FormTextButton("Close", PADDING, buttonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        closeButton.onClicked(e -> this.close());
    }

    private static boolean isMobPath(InventoryItem selected) {
        return selected != null && selected.item != null && PetMountResolver.resolveMobStringID(selected.item) != null;
    }

    private void onItemSelected(InventoryItem selected) {
        if (selected == null) {
            this.setPreview(new Color[SLOT_COUNT]);
            return;
        }
        Level level = getLocalLevel();
        if (isMobPath(selected)) {
            ItemMobRecolorTarget target = ItemMobRecolorTarget.resolve(selected.item, level);
            Color[] preview = target == null ? new Color[SLOT_COUNT] : ItemInstanceRecolorSupport.previewRegionColors(selected, target.roleTag, target.texture);
            this.setPreview(preview);
            return;
        }
        ItemInstanceRecolorTarget target = ItemInstanceRecolorTarget.resolve(selected);
        Color[] preview = target == null ? new Color[SLOT_COUNT] : ItemInstanceRecolorSupport.previewRegionColors(selected, target.roleTag, target.texture);
        this.setPreview(preview);
    }

    private void setPreview(Color[] preview) {
        for (int i = 0; i < SLOT_COUNT; ++i) {
            this.regionColors[i] = preview[i];
            this.slots[i].setSlotColor(preview[i]);
        }
    }

    private void applyQuick() {
        InventoryItem selected = this.pickerSlot.getSelectedItem();
        if (selected == null) {
            return;
        }
        Level level = getLocalLevel();
        boolean isMob = isMobPath(selected);
        String role;
        if (isMob) {
            ItemMobRecolorTarget target = ItemMobRecolorTarget.resolve(selected.item, level);
            if (target == null) {
                return;
            }
            role = target.roleTag;
        } else {
            ItemInstanceRecolorTarget target = ItemInstanceRecolorTarget.resolve(selected);
            if (target == null) {
                return;
            }
            role = target.roleTag;
        }
        ItemInventorySlotAddress address = ItemInventorySlotAddress.resolve(this.pickerSlot.getSelectedSlot());
        Client client = getLocalClient();
        if (address != null && client != null) {
            client.network.sendPacket(new PacketColorMenuItemQuickColorSet(address.inventoryID, address.slot, role, this.regionColors.clone()));
        } else {
            ItemInstanceRecolorSupport.applyQuickColors(selected, role, this.regionColors.clone());
        }
    }

    private void openPixelEditor() {
        InventoryItem selected = this.pickerSlot.getSelectedItem();
        if (selected == null) {
            return;
        }
        Level level = getLocalLevel();
        ItemInventorySlotAddress address = ItemInventorySlotAddress.resolve(this.pickerSlot.getSelectedSlot());
        if (isMobPath(selected)) {
            ItemMobRecolorTarget target = ItemMobRecolorTarget.resolve(selected.item, level);
            if (target == null) {
                return;
            }
            ItemMobPixelEditorForm.openFor(target, selected, address);
            return;
        }
        ItemInstanceRecolorTarget target = ItemInstanceRecolorTarget.resolve(selected);
        if (target == null) {
            return;
        }
        ItemInstancePixelEditorForm.openFor(target, address);
    }

    public void close() {
        this.setHidden(true);
        this.dispose();
        if (instance == this) {
            instance = null;
        }
    }

    public static void openWindow() {
        if (instance != null) {
            instance.close();
        }
        ItemMobRecolorForm form = new ItemMobRecolorForm("itemMobRecolor");
        if (GlobalData.getCurrentState() instanceof MainGame) {
            MainGame mainGame = (MainGame) GlobalData.getCurrentState();
            mainGame.formManager.addComponent(form);
            mainGame.formManager.setTimeout(form::tryPutOnTop, 0);
        }
    }

    private static PlayerMob getLocalPlayer() {
        if (GlobalData.getCurrentState() instanceof MainGame) {
            return ((MainGame) GlobalData.getCurrentState()).getClient().getPlayer();
        }
        return null;
    }

    private static Level getLocalLevel() {
        if (GlobalData.getCurrentState() instanceof MainGame) {
            return ((MainGame) GlobalData.getCurrentState()).getClient().getLevel();
        }
        return null;
    }

    private static Client getLocalClient() {
        if (GlobalData.getCurrentState() instanceof MainGame) {
            return ((MainGame) GlobalData.getCurrentState()).getClient();
        }
        return null;
    }

    private static class AboveMainFormPosition extends FormFixedPosition {
        private final int formWidth;
        private final int formHeight;

        public AboveMainFormPosition(int formWidth, int formHeight) {
            super(0, 0);
            this.formWidth = formWidth;
            this.formHeight = formHeight;
        }

        @Override
        public int getX() {
            ColorMenuForm mainForm = ColorMenuForm.getActiveInstance();
            if (mainForm == null) {
                return (WindowManager.getWindow().getHudWidth() - this.formWidth) / 2;
            }
            return mainForm.getX() + mainForm.getWidth() / 2 - this.formWidth / 2;
        }

        @Override
        public int getY() {
            ColorMenuForm mainForm = ColorMenuForm.getActiveInstance();
            int gap = 8;
            if (mainForm == null) {
                return (WindowManager.getWindow().getHudHeight() - this.formHeight) / 2;
            }
            return mainForm.getY() - this.formHeight - gap;
        }
    }
}
package ColorMenu.modclass.ui;

import java.awt.Color;
import ColorMenu.modclass.tool.ColorMenuCopyToolUtil;
import ColorMenu.modclass.tool.ColorMenuRemoveToolUtil;
import ColorMenu.modclass.tool.ColorMenuToolUtil;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.window.WindowManager;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormTextButton;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.ui.ButtonColor;

public class ColorMenuForm extends Form {

    public static final int SLOT_COUNT = 5;

    private static final int BOTTOM_MARGIN = 100;
    private static final int PADDING = 2;
    private static final int ELEMENT_WIDTH = 32 + PADDING * 2;
    private static final int BUTTON_HEIGHT = 24;
    private static final int BUTTON_GAP = 2;
    private static final int TRAILING_MARGIN = 8;
    private static final int FORM_WIDTH = SLOT_COUNT * ELEMENT_WIDTH;
    private static final int FORM_HEIGHT = ELEMENT_WIDTH + PADDING + (BUTTON_HEIGHT + BUTTON_GAP) * 7 + TRAILING_MARGIN;

    private static ColorMenuForm instance;

    private final ColorMenuSlotComponent[] slots = new ColorMenuSlotComponent[SLOT_COUNT];
    private final Color[] regionColors = new Color[SLOT_COUNT];

    public ColorMenuForm(String name) {
        super(name, FORM_WIDTH, FORM_HEIGHT);
        instance = this;
        this.setPosition(new BottomCenterPosition(FORM_WIDTH, FORM_HEIGHT));
        for (int i = 0; i < SLOT_COUNT; ++i) {
            int index = i;
            ColorMenuSlotComponent slot = new ColorMenuSlotComponent(index, index * ELEMENT_WIDTH + PADDING, PADDING, null, (regionIndex, color) -> this.regionColors[regionIndex] = color, this);
            slot.setTooltips(new LocalMessage("ui", "colormenu_slot_regioncolor"));
            this.slots[i] = this.addComponent(slot);
        }
        int applyButtonY = ELEMENT_WIDTH + PADDING;
        FormTextButton applyButton = this.addComponent(new FormTextButton("Apply", PADDING, applyButtonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        applyButton.onClicked(e -> ColorMenuToolUtil.startApplyTool(this));

        int removeColorButtonY = applyButtonY + BUTTON_HEIGHT + BUTTON_GAP;
        FormTextButton removeColorButton = this.addComponent(new FormTextButton("Remove Color", PADDING, removeColorButtonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        removeColorButton.onClicked(e -> ColorMenuRemoveToolUtil.startRemoveTool(this));

        int copyButtonY = removeColorButtonY + BUTTON_HEIGHT + BUTTON_GAP;
        FormTextButton copyButton = this.addComponent(new FormTextButton("Copy", PADDING, copyButtonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        copyButton.onClicked(e -> ColorMenuCopyToolUtil.startCopyTool(this));

        int pixelEditorButtonY = copyButtonY + BUTTON_HEIGHT + BUTTON_GAP;
        FormTextButton pixelEditorButton = this.addComponent(new FormTextButton("Pixel Editor", PADDING, pixelEditorButtonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        pixelEditorButton.onClicked(e -> ColorMenu.modclass.tool.PixelEditorToolUtil.startPixelEditorTool(this));

        int variantsButtonY = pixelEditorButtonY + BUTTON_HEIGHT + BUTTON_GAP;
        FormTextButton variantsButton = this.addComponent(new FormTextButton("Variants", PADDING, variantsButtonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        variantsButton.onClicked(e -> VariantBrowserForm.openFor(this, null));

        int itemMobButtonY = variantsButtonY + BUTTON_HEIGHT + BUTTON_GAP;
        FormTextButton itemMobButton = this.addComponent(new FormTextButton("Item / Pet / Mount", PADDING, itemMobButtonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        itemMobButton.onClicked(e -> ItemMobRecolorForm.openWindow());

        int closeButtonY = itemMobButtonY + BUTTON_HEIGHT + BUTTON_GAP;
        FormTextButton closeButton = this.addComponent(new FormTextButton("Close", PADDING, closeButtonY, FORM_WIDTH - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        closeButton.onClicked(e -> this.setHidden(true));
    }

    public Color[] getRegionColors() {
        return this.regionColors.clone();
    }

    public void resetColors() {
        for (int i = 0; i < SLOT_COUNT; ++i) {
            this.regionColors[i] = null;
            this.slots[i].setSlotColor(null);
        }
    }

    public static ColorMenuForm getActiveInstance() {
        return instance;
    }

    public static void toggle() {
        if (instance != null) {
            instance.setHidden(!instance.isHidden());
        }
    }

    private static class BottomCenterPosition extends FormFixedPosition {
        private final int formWidth;
        private final int formHeight;

        public BottomCenterPosition(int formWidth, int formHeight) {
            super(0, 0);
            this.formWidth = formWidth;
            this.formHeight = formHeight;
        }

        @Override
        public int getX() {
            return (WindowManager.getWindow().getHudWidth() - this.formWidth) / 2;
        }

        @Override
        public int getY() {
            return WindowManager.getWindow().getHudHeight() - this.formHeight - BOTTOM_MARGIN;
        }
    }
}
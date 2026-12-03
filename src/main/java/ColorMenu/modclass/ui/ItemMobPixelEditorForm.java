package ColorMenu.modclass.ui;

import java.awt.Color;
import ColorMenu.modclass.color.RegionVariantStore;
import ColorMenu.modclass.editor.RegionMapRenderer;
import ColorMenu.modclass.itemmob.ItemInstanceRecolorSupport;
import ColorMenu.modclass.itemmob.ItemInventorySlotAddress;
import ColorMenu.modclass.itemmob.ItemMobRecolorTarget;
import ColorMenu.modclass.packet.PacketColorMenuItemRevert;
import ColorMenu.modclass.packet.PacketColorMenuItemVariantApply;
import ColorMenu.modclass.recolor.TextureSnapshot;
import ColorMenu.modclass.sync.RegionVariantSyncManager;
import necesse.engine.GlobalData;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.localization.message.StaticMessage;
import necesse.engine.network.client.Client;
import necesse.engine.state.MainGame;
import necesse.engine.window.WindowManager;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormTextButton;
import necesse.gfx.forms.components.FormTextInput;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.ui.ButtonColor;
import necesse.inventory.InventoryItem;

public class ItemMobPixelEditorForm extends Form {

    private static final int PADDING = 8;
    private static final int DEFAULT_SCALE = 6;
    private static final int GAP = 12;
    private static final int ROW_GAP = 10;
    private static final int BUTTON_HEIGHT = 24;
    private static final int SWATCH_SIZE = 32;
    private static final int SWATCH_GAP = 4;
    private static final int NAME_INPUT_HEIGHT = 24;
    private static final double MAX_SCREEN_FRACTION = 0.8;
    private static final int ERASE_REGION = -1;
    private static final Color ERASE_SWATCH_COLOR = Color.GRAY;
    private static final int SWATCH_COUNT = RegionMapRenderer.REGION_COLORS.length + 1;
    private static final int TOOLBAR_ROW_WIDTH =
            SWATCH_COUNT * SWATCH_SIZE + (SWATCH_COUNT - 1) * SWATCH_GAP
            + GAP
            + 3 * SWATCH_SIZE + 2 * SWATCH_GAP
            + GAP
            + 2 * SWATCH_SIZE + SWATCH_GAP
            + GAP
            + 2 * SWATCH_SIZE + SWATCH_GAP;

    private static ItemMobPixelEditorForm currentForm;

    private final ItemMobRecolorTarget target;
    private final InventoryItem inventoryItem;
    private final ItemInventorySlotAddress address;
    private final TextureSnapshot snapshot;
    private final int[] originalRegionByPixel;
    private final Color[] regionColors = new Color[RegionMapRenderer.REGION_COLORS.length];
    private final ColorSwatchComponent[] regionSelectSwatches = new ColorSwatchComponent[SWATCH_COUNT];
    private PaintableRegionComponent editablePreview;
    private int selectedRegionIndex;

    private ItemMobPixelEditorForm(ItemMobRecolorTarget target, InventoryItem inventoryItem, ItemInventorySlotAddress address, TextureSnapshot snapshot, int[] initialRegions, Color[] initialColors) {
        super("itemMobPixelEditor", computeFormWidth(snapshot), computeFormHeight(snapshot));
        this.target = target;
        this.inventoryItem = inventoryItem;
        this.address = address;
        this.snapshot = snapshot;
        if (initialColors != null) {
            System.arraycopy(initialColors, 0, this.regionColors, 0, Math.min(initialColors.length, this.regionColors.length));
        }

        this.setPosition(new CenterPosition(this.getWidth(), this.getHeight()));

        int scale = computeScale(snapshot);
        this.originalRegionByPixel = initialRegions.clone();

        int y = PADDING;
        PaintableRegionComponent paintable = new PaintableRegionComponent(PADDING, y, snapshot, initialRegions.clone(), scale, () -> this.selectedRegionIndex);
        this.editablePreview = this.addComponent(paintable);
        y += snapshot.getHeight() * scale + ROW_GAP;

        y = this.buildEditPanel(y);

        int closeY = y - ROW_GAP + PADDING;
        FormTextButton closeButton = this.addComponent(new FormTextButton("Close", PADDING, closeY, this.getWidth() - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        closeButton.onClicked(e -> this.close());
    }

    private int buildEditPanel(int startY) {
        int y = startY;
        int x = PADDING;

        for (int i = 0; i < SWATCH_COUNT; ++i) {
            int regionIndex = swatchRegionValue(i);
            ColorSwatchComponent swatch = this.addComponent(new ColorSwatchComponent(x, y, SWATCH_SIZE, color -> this.selectRegion(regionIndex), null));
            swatch.setTooltips(new LocalMessage("ui", "colormenu_swatch_region"));
            if (regionIndex == ERASE_REGION) {
                swatch.setColor(ERASE_SWATCH_COLOR);
                swatch.setLabel("X");
            } else {
                swatch.setColor(RegionMapRenderer.REGION_COLORS[regionIndex]);
            }
            swatch.setSelected(regionIndex == this.selectedRegionIndex);
            this.regionSelectSwatches[i] = swatch;
            x += SWATCH_SIZE + SWATCH_GAP;
        }

        x += GAP - SWATCH_GAP;
        IconToggleButton brushSize1Button = this.addComponent(new IconToggleButton(x, y, SWATCH_SIZE, "1", true));
        brushSize1Button.setTooltips(new LocalMessage("ui", "colormenu_pixeleditor_brush1"));
        x += SWATCH_SIZE + SWATCH_GAP;
        IconToggleButton brushSize3Button = this.addComponent(new IconToggleButton(x, y, SWATCH_SIZE, "3", false));
        brushSize3Button.setTooltips(new LocalMessage("ui", "colormenu_pixeleditor_brush3"));
        x += SWATCH_SIZE + SWATCH_GAP;
        IconToggleButton brushSize5Button = this.addComponent(new IconToggleButton(x, y, SWATCH_SIZE, "5", false));
        brushSize5Button.setTooltips(new LocalMessage("ui", "colormenu_pixeleditor_brush5"));
        x += SWATCH_SIZE + GAP;

        IconToggleButton brushToolButton = this.addComponent(new IconToggleButton(x, y, SWATCH_SIZE, "B", true));
        brushToolButton.setTooltips(new LocalMessage("ui", "colormenu_pixeleditor_brushtool"));
        x += SWATCH_SIZE + SWATCH_GAP;
        IconToggleButton lineToolButton = this.addComponent(new IconToggleButton(x, y, SWATCH_SIZE, "L", false));
        lineToolButton.setTooltips(new LocalMessage("ui", "colormenu_pixeleditor_linetool"));
        x += SWATCH_SIZE + GAP;

        IconButton undoButton = this.addComponent(new IconButton(x, y, SWATCH_SIZE, "U"));
        undoButton.setTooltips(new LocalMessage("ui", "colormenu_pixeleditor_undo"));
        x += SWATCH_SIZE + SWATCH_GAP;
        IconButton redoButton = this.addComponent(new IconButton(x, y, SWATCH_SIZE, "R"));
        redoButton.setTooltips(new LocalMessage("ui", "colormenu_pixeleditor_redo"));

        brushSize1Button.onToggled(e -> {
            if (brushSize1Button.isToggled()) {
                brushSize3Button.setToggled(false);
                brushSize5Button.setToggled(false);
                this.editablePreview.setBrushSize(1);
            } else {
                brushSize1Button.setToggled(true);
            }
        });
        brushSize3Button.onToggled(e -> {
            if (brushSize3Button.isToggled()) {
                brushSize1Button.setToggled(false);
                brushSize5Button.setToggled(false);
                this.editablePreview.setBrushSize(3);
            } else {
                brushSize3Button.setToggled(true);
            }
        });
        brushSize5Button.onToggled(e -> {
            if (brushSize5Button.isToggled()) {
                brushSize1Button.setToggled(false);
                brushSize3Button.setToggled(false);
                this.editablePreview.setBrushSize(5);
            } else {
                brushSize5Button.setToggled(true);
            }
        });
        brushToolButton.onToggled(e -> {
            if (brushToolButton.isToggled()) {
                lineToolButton.setToggled(false);
                this.editablePreview.setToolMode(PaintableRegionComponent.ToolMode.BRUSH);
            } else {
                brushToolButton.setToggled(true);
            }
        });
        lineToolButton.onToggled(e -> {
            if (lineToolButton.isToggled()) {
                brushToolButton.setToggled(false);
                this.editablePreview.setToolMode(PaintableRegionComponent.ToolMode.LINE);
            } else {
                lineToolButton.setToggled(true);
            }
        });
        undoButton.onClicked(e -> this.editablePreview.undo());
        redoButton.onClicked(e -> this.editablePreview.redo());
        this.editablePreview.setOnHistoryChanged(() -> {
            undoButton.setActive(this.editablePreview.canUndo());
            redoButton.setActive(this.editablePreview.canRedo());
        });
        undoButton.setActive(this.editablePreview.canUndo());
        redoButton.setActive(this.editablePreview.canRedo());

        y += SWATCH_SIZE + ROW_GAP;

        FormTextInput variantNameInput = this.addComponent(new FormTextInput(PADDING, y, FormInputSize.SIZE_24, this.getWidth() - PADDING * 2, 48));
        variantNameInput.placeHolder = new StaticMessage("variant name");
        y += NAME_INPUT_HEIGHT + ROW_GAP;

        int buttonWidth = (this.getWidth() - PADDING * 2 - GAP * 2) / 3;
        FormTextButton cancelButton = this.addComponent(new FormTextButton("Cancel", PADDING, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        FormTextButton applyButton = this.addComponent(new FormTextButton("Apply", PADDING + buttonWidth + GAP, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        FormTextButton returnToDefaultButton = this.addComponent(new FormTextButton("Return to default", PADDING + (buttonWidth + GAP) * 2, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        y += BUTTON_HEIGHT + ROW_GAP;

        cancelButton.onClicked(e -> this.editablePreview.resetRegions(this.originalRegionByPixel));

        applyButton.onClicked(e -> {
            String variantName = variantNameInput.getText().trim();
            if (variantName.isEmpty()) {
                variantName = this.inventoryItem.item.getStringID() + "_" + System.currentTimeMillis();
            }
            ItemInstanceRecolorSupport.buildAndSaveVariant(this.inventoryItem, this.target.roleTag, this.target.texture, this.editablePreview.getRegionByPixel(), variantName);
            Client client = getLocalClient();
            if (this.address != null && client != null) {
                RegionVariantSyncManager.upload(client, variantName, RegionVariantStore.getOwner(variantName));
                client.network.sendPacket(new PacketColorMenuItemVariantApply(this.address.inventoryID, this.address.slot, this.target.roleTag, this.regionColors.clone(), variantName));
            } else {
                ItemInstanceRecolorSupport.applyPaintedRegions(this.inventoryItem, this.target.roleTag, this.regionColors.clone(), variantName);
            }
            this.close();
        });

        returnToDefaultButton.onClicked(e -> {
            Client client = getLocalClient();
            if (this.address != null && client != null) {
                client.network.sendPacket(new PacketColorMenuItemRevert(this.address.inventoryID, this.address.slot, this.target.roleTag));
            } else {
                ItemInstanceRecolorSupport.revertRoleToDefault(this.inventoryItem, this.target.roleTag);
            }
            this.close();
        });

        return y;
    }

    private void selectRegion(int regionIndex) {
        this.selectedRegionIndex = regionIndex;
        for (int i = 0; i < this.regionSelectSwatches.length; ++i) {
            this.regionSelectSwatches[i].setSelected(swatchRegionValue(i) == regionIndex);
        }
    }

    private static int swatchRegionValue(int swatchIndex) {
        return swatchIndex < RegionMapRenderer.REGION_COLORS.length ? swatchIndex : ERASE_REGION;
    }

    public void close() {
        this.setHidden(true);
        this.dispose();
        if (currentForm == this) {
            currentForm = null;
        }
    }

    public static void openFor(ItemMobRecolorTarget target, InventoryItem inventoryItem, ItemInventorySlotAddress address) {
        TextureSnapshot snapshot = ItemInstanceRecolorSupport.resolveSnapshotForEditing(inventoryItem, target.roleTag, target.texture);
        if (snapshot == null) {
            return;
        }

        int[] initialRegions = ItemInstanceRecolorSupport.resolveRegionsForEditing(inventoryItem, target.roleTag, target.texture);
        Color[] initialColors = ItemInstanceRecolorSupport.getStoredColors(inventoryItem, target.roleTag);

        if (currentForm != null) {
            currentForm.close();
        }
        ItemMobPixelEditorForm form = new ItemMobPixelEditorForm(target, inventoryItem, address, snapshot, initialRegions, initialColors);
        currentForm = form;
        if (GlobalData.getCurrentState() instanceof MainGame) {
            MainGame mainGame = (MainGame) GlobalData.getCurrentState();
            mainGame.formManager.addComponent(form);
            mainGame.formManager.setTimeout(form::tryPutOnTop, 0);
        }
    }

    private static Client getLocalClient() {
        if (GlobalData.getCurrentState() instanceof MainGame) {
            return ((MainGame) GlobalData.getCurrentState()).getClient();
        }
        return null;
    }

    private static int computeScale(TextureSnapshot snapshot) {
        int maxTotalWidth = (int) (WindowManager.getWindow().getHudWidth() * MAX_SCREEN_FRACTION);
        int maxTotalHeight = (int) (WindowManager.getWindow().getHudHeight() * MAX_SCREEN_FRACTION);
        int panelHeight = SWATCH_SIZE + ROW_GAP + NAME_INPUT_HEIGHT + ROW_GAP + BUTTON_HEIGHT + ROW_GAP;
        int availableWidth = Math.max(snapshot.getWidth(), maxTotalWidth - PADDING * 2);
        int availableHeight = Math.max(1, maxTotalHeight - PADDING * 2 - BUTTON_HEIGHT - PADDING - panelHeight);
        int scaleByWidth = Math.max(1, availableWidth / snapshot.getWidth());
        int scaleByHeight = Math.max(1, availableHeight / snapshot.getHeight());
        return Math.max(1, Math.min(DEFAULT_SCALE, Math.min(scaleByWidth, scaleByHeight)));
    }

    private static int computeFormWidth(TextureSnapshot snapshot) {
        int scale = computeScale(snapshot);
        int contentWidth = PADDING * 2 + snapshot.getWidth() * scale;
        int toolbarWidth = PADDING * 2 + TOOLBAR_ROW_WIDTH;
        return Math.max(contentWidth, toolbarWidth);
    }

    private static int computeFormHeight(TextureSnapshot snapshot) {
        int scale = computeScale(snapshot);
        int panelHeight = SWATCH_SIZE + ROW_GAP + NAME_INPUT_HEIGHT + ROW_GAP + BUTTON_HEIGHT + ROW_GAP;
        return PADDING * 2 + snapshot.getHeight() * scale + ROW_GAP + panelHeight + PADDING + BUTTON_HEIGHT;
    }

    private static class CenterPosition extends FormFixedPosition {
        private final int formWidth;
        private final int formHeight;

        public CenterPosition(int formWidth, int formHeight) {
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
            return (WindowManager.getWindow().getHudHeight() - this.formHeight) / 2;
        }
    }
}
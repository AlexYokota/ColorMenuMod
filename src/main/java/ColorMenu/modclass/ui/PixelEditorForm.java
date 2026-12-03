package ColorMenu.modclass.ui;

import java.awt.Color;
import java.util.List;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.RegionVariantStore;
import ColorMenu.modclass.editor.RegionMapRenderer;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignRemove;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignSet;
import ColorMenu.modclass.recolor.RegionMapCodec;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.recolor.TextureSnapshot;
import ColorMenu.modclass.sync.RegionVariantSyncManager;
import necesse.engine.GlobalData;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.localization.message.StaticMessage;
import necesse.engine.network.client.Client;
import necesse.engine.state.MainGame;
import necesse.engine.window.WindowManager;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.components.FormCheckBox;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormTextButton;
import necesse.gfx.forms.components.FormTextInput;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.ui.ButtonColor;

public class PixelEditorForm extends Form {

    private static final int PADDING = 8;
    private static final int DEFAULT_SCALE = 6;
    private static final int GAP = 12;
    private static final int ROW_GAP = 10;
    private static final int BUTTON_HEIGHT = 24;
    private static final int SWATCH_SIZE = 32;
    private static final int SWATCH_GAP = 4;
    private static final int NAME_INPUT_HEIGHT = 24;
    private static final int CHECKBOX_ROW_HEIGHT = 20;
    private static final double MAX_SCREEN_FRACTION = 0.8;
    private static final int PANEL_HEIGHT = SWATCH_SIZE + ROW_GAP + NAME_INPUT_HEIGHT + ROW_GAP
            + CHECKBOX_ROW_HEIGHT + CHECKBOX_ROW_HEIGHT + ROW_GAP
            + BUTTON_HEIGHT + ROW_GAP;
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

    public static final class EditableContext {
        public final String baseSourceKey;
        public final String worldKey;
        public final String levelStringID;
        public final int tileX;
        public final int tileY;

        public EditableContext(String baseSourceKey, String worldKey, String levelStringID, int tileX, int tileY) {
            this.baseSourceKey = baseSourceKey;
            this.worldKey = worldKey;
            this.levelStringID = levelStringID;
            this.tileX = tileX;
            this.tileY = tileY;
        }
    }

    public static final class PieceInput {
        public final GameTexture vanillaTexture;
        public final EditableContext editableContext;

        public PieceInput(GameTexture vanillaTexture, EditableContext editableContext) {
            this.vanillaTexture = vanillaTexture;
            this.editableContext = editableContext;
        }
    }

    private PaintableRegionComponent editablePreview;
    private EditableContext editableContext;
    private TextureSnapshot editableSnapshot;
    private int[] originalRegionByPixel;
    private int selectedRegionIndex;
    private final ColorSwatchComponent[] swatches = new ColorSwatchComponent[SWATCH_COUNT];

    public PixelEditorForm(String name, List<PieceInput> pieces) {
        super(name, computeFormWidth(pieces), computeFormHeight(pieces));

        this.setPosition(new CenterPosition(this.getWidth(), this.getHeight()));

        int scale = computeScale(pieces);
        int maxPieceWidth = maxWidth(pieces);

        int y = PADDING;
        boolean editableAssigned = false;
        for (PieceInput piece : pieces) {
            int pieceWidth = piece.vanillaTexture.getWidth();
            int pieceHeight = piece.vanillaTexture.getHeight();

            PixelPreviewComponent vanillaPreview = this.addComponent(new PixelPreviewComponent(PADDING, y, pieceWidth, pieceHeight, scale));
            vanillaPreview.setSource(piece.vanillaTexture, 0, 0);

            int coloredX = PADDING + maxPieceWidth * scale + GAP;
            if (!editableAssigned && piece.editableContext != null) {
                TextureSnapshot snapshot = TextureSnapshot.captureFromIndependent(piece.vanillaTexture);
                int[] initialRegions = RegionMapRenderer.analyzeToRegionArray(snapshot);
                this.originalRegionByPixel = initialRegions.clone();
                this.editableSnapshot = snapshot;
                this.editableContext = piece.editableContext;
                PaintableRegionComponent paintable = new PaintableRegionComponent(coloredX, y, snapshot, initialRegions.clone(), scale, () -> this.selectedRegionIndex);
                this.editablePreview = this.addComponent(paintable);
                editableAssigned = true;
            } else {
                PixelPreviewComponent coloredPreview = this.addComponent(new PixelPreviewComponent(coloredX, y, pieceWidth, pieceHeight, scale));
                GameTexture regionMap = RegionMapRenderer.render(piece.vanillaTexture);
                coloredPreview.setSource(regionMap, 0, 0);
            }

            y += pieceHeight * scale + ROW_GAP;
        }

        int panelY = y;
        if (this.editablePreview != null) {
            panelY = this.buildEditPanel(panelY);
        }

        int closeY = panelY - ROW_GAP + PADDING;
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
            this.swatches[i] = swatch;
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

        FormCheckBox allInstancesBox = this.addComponent(new FormCheckBox("Save as default for all instances", PADDING, y, false));
        y += CHECKBOX_ROW_HEIGHT;
        FormCheckBox thisInstanceBox = this.addComponent(new FormCheckBox("Save for this instance only", PADDING, y, true));
        y += CHECKBOX_ROW_HEIGHT + ROW_GAP;

        allInstancesBox.onClicked(e -> {
            if (allInstancesBox.checked) {
                thisInstanceBox.checked = false;
            } else {
                allInstancesBox.checked = true;
            }
        });
        thisInstanceBox.onClicked(e -> {
            if (thisInstanceBox.checked) {
                allInstancesBox.checked = false;
            } else {
                thisInstanceBox.checked = true;
            }
        });

        int buttonWidth = (this.getWidth() - PADDING * 2 - GAP * 2) / 3;
        FormTextButton cancelButton = this.addComponent(new FormTextButton("Cancel", PADDING, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        FormTextButton applyButton = this.addComponent(new FormTextButton("Apply", PADDING + buttonWidth + GAP, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        FormTextButton returnToDefaultButton = this.addComponent(new FormTextButton("Return to default", PADDING + (buttonWidth + GAP) * 2, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        y += BUTTON_HEIGHT + ROW_GAP;

        cancelButton.onClicked(e -> this.editablePreview.resetRegions(this.originalRegionByPixel));

        applyButton.onClicked(e -> {
            String variantName = variantNameInput.getText().trim();
            if (variantName.isEmpty()) {
                variantName = this.editableContext.baseSourceKey + "_" + System.currentTimeMillis();
            }
            this.saveVariant(variantName);
            PixelPieceKey key = this.resolveKey(thisInstanceBox.checked);
            Client client = getLocalClient();
            if (client != null) {
                String ownerAddress = PixelPieceKey.allInstances(this.editableContext.baseSourceKey, "").toAddressString();
                RegionVariantSyncManager.upload(client, variantName, ownerAddress);
                client.network.sendPacket(new PacketColorMenuVariantAssignSet(key.toAddressString(), variantName));
            }
            this.close();
        });

        returnToDefaultButton.onClicked(e -> {
            PixelPieceKey key = this.resolveKey(thisInstanceBox.checked);
            Client client = getLocalClient();
            if (client != null) {
                client.network.sendPacket(new PacketColorMenuVariantAssignRemove(key.toAddressString()));
            }
            this.close();
        });

        return y;
    }

    private void selectRegion(int regionIndex) {
        this.selectedRegionIndex = regionIndex;
        for (int i = 0; i < this.swatches.length; ++i) {
            this.swatches[i].setSelected(swatchRegionValue(i) == regionIndex);
        }
    }

    private static int swatchRegionValue(int swatchIndex) {
        return swatchIndex < RegionMapRenderer.REGION_COLORS.length ? swatchIndex : ERASE_REGION;
    }

    private PixelPieceKey resolveKey(boolean thisInstanceOnly) {
        EditableContext context = this.editableContext;
        if (thisInstanceOnly) {
            return PixelPieceKey.thisInstance(context.baseSourceKey, "", context.worldKey, context.levelStringID, context.tileX, context.tileY);
        }
        return PixelPieceKey.allInstances(context.baseSourceKey, "");
    }

    private void saveVariant(String variantName) {
        int[] regionByPixel = this.editablePreview.getRegionByPixel();
        int maxRegion = -1;
        for (int region : regionByPixel) {
            if (region > maxRegion) {
                maxRegion = region;
            }
        }
        int regionCount = maxRegion >= 0 ? maxRegion + 1 : 0;
        TextureColorRegions regions = TextureColorRegions.fromRegionByPixel(this.editableSnapshot.getWidth(), this.editableSnapshot.getHeight(), regionByPixel, regionCount);
        GameTexture encoded = RegionMapCodec.encode(this.editableSnapshot, regions, variantName + " regionvariant " + System.nanoTime());
        String ownerAddress = PixelPieceKey.allInstances(this.editableContext.baseSourceKey, "").toAddressString();
        RegionVariantStore.save(variantName, encoded, ownerAddress);
    }

    private static Client getLocalClient() {
        if (GlobalData.getCurrentState() instanceof MainGame) {
            return ((MainGame) GlobalData.getCurrentState()).getClient();
        }
        return null;
    }

    private static int summedHeight(List<PieceInput> pieces) {
        int sum = 0;
        for (PieceInput piece : pieces) {
            sum += piece.vanillaTexture.getHeight();
        }
        return Math.max(1, sum);
    }

    private static int maxWidth(List<PieceInput> pieces) {
        int max = 1;
        for (PieceInput piece : pieces) {
            if (piece.vanillaTexture.getWidth() > max) {
                max = piece.vanillaTexture.getWidth();
            }
        }
        return max;
    }

    private static boolean hasEditablePiece(List<PieceInput> pieces) {
        for (PieceInput piece : pieces) {
            if (piece.editableContext != null) {
                return true;
            }
        }
        return false;
    }

    private static int computeScale(List<PieceInput> pieces) {
        int maxPieceWidth = maxWidth(pieces);
        int totalHeight = summedHeight(pieces);
        int rowCount = pieces.size();
        int maxTotalWidth = (int) (WindowManager.getWindow().getHudWidth() * MAX_SCREEN_FRACTION);
        int maxTotalHeight = (int) (WindowManager.getWindow().getHudHeight() * MAX_SCREEN_FRACTION);
        int panelHeight = hasEditablePiece(pieces) ? PANEL_HEIGHT : 0;
        int availableWidthPerPanel = Math.max(maxPieceWidth, (maxTotalWidth - PADDING * 3 - GAP) / 2);
        int availableHeight = Math.max(1, maxTotalHeight - PADDING * 2 - BUTTON_HEIGHT - PADDING - panelHeight - ROW_GAP * Math.max(0, rowCount - 1));
        int scaleByWidth = Math.max(1, availableWidthPerPanel / maxPieceWidth);
        int scaleByHeight = Math.max(1, availableHeight / totalHeight);
        return Math.max(1, Math.min(DEFAULT_SCALE, Math.min(scaleByWidth, scaleByHeight)));
    }

    private static int computeFormWidth(List<PieceInput> pieces) {
        int scale = computeScale(pieces);
        int contentWidth = PADDING * 3 + maxWidth(pieces) * scale * 2 + GAP;
        int toolbarWidth = hasEditablePiece(pieces) ? PADDING * 2 + TOOLBAR_ROW_WIDTH : 0;
        return Math.max(contentWidth, toolbarWidth);
    }

    private static int computeFormHeight(List<PieceInput> pieces) {
        int scale = computeScale(pieces);
        int stackedHeight = summedHeight(pieces) * scale + ROW_GAP * Math.max(0, pieces.size() - 1);
        int panelHeight = hasEditablePiece(pieces) ? PANEL_HEIGHT : 0;
        return PADDING * 2 + stackedHeight + panelHeight + PADDING + BUTTON_HEIGHT;
    }

    public void close() {
        this.setHidden(true);
        this.dispose();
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
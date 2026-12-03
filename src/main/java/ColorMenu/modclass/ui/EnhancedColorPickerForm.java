package ColorMenu.modclass.ui;

import java.awt.Color;
import java.util.List;
import ColorMenu.modclass.color.FavoriteColorStore;
import ColorMenu.modclass.tool.EyedropperToolUtil;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.localization.message.StaticMessage;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.components.FormColorPicker;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormTextButton;
import necesse.gfx.forms.components.FormTextInput;
import necesse.gfx.ui.ButtonColor;

public abstract class EnhancedColorPickerForm extends Form {

    private static final int PADDING = 6;
    private static final int GAP = 6;
    private static final int SWATCH_GAP = 4;
    private static final int PICKER_WIDTH = 220;
    private static final int PICKER_HEIGHT = 170;
    private static final int HEX_ROW_HEIGHT = 24;
    private static final int SWATCH_SIZE = 24;
    private static final int BUTTON_ROW_HEIGHT = 24;
    private static final int PIPETTE_WIDTH = 40;
    private static final int MAX_FAVORITES_SHOWN = FavoriteColorStore.MAX_PER_ROW;
    private static final int FAVORITE_ROW_COUNT = FavoriteColorStore.ROW_COUNT;

    private static final int FORM_WIDTH = PICKER_WIDTH + PADDING * 2;
    private static final int FORM_HEIGHT = PADDING + PICKER_HEIGHT + GAP + HEX_ROW_HEIGHT + GAP
            + FAVORITE_ROW_COUNT * (SWATCH_SIZE + GAP) + BUTTON_ROW_HEIGHT + PADDING;

    public static int getFormWidth() {
        return FORM_WIDTH;
    }

    public static int getFormHeight() {
        return FORM_HEIGHT;
    }

    private final FormColorPicker picker;
    private final FormTextInput hexInput;
    private final FormTextButton pipetteButton;
    private final FormTextButton selectButton;
    private final ColorSwatchComponent[][] favoriteSwatches = new ColorSwatchComponent[FAVORITE_ROW_COUNT][MAX_FAVORITES_SHOWN];

    public EnhancedColorPickerForm(Color startColor) {
        super(FORM_WIDTH, FORM_HEIGHT);
        int y = PADDING;

        this.picker = this.addComponent(new FormColorPicker(PADDING, y, PICKER_WIDTH, PICKER_HEIGHT));
        y += PICKER_HEIGHT + GAP;

        int hexInputWidth = PICKER_WIDTH - PIPETTE_WIDTH - GAP;
        this.hexInput = this.addComponent(new FormTextInput(PADDING, y, FormInputSize.SIZE_24, hexInputWidth, 6));
        this.hexInput.placeHolder = new StaticMessage("RRGGBB");

        this.pipetteButton = this.addComponent(new FormTextButton("Pick", PADDING + hexInputWidth + GAP, y, PIPETTE_WIDTH, FormInputSize.SIZE_24, ButtonColor.BASE));
        this.pipetteButton.setTooltip(new LocalMessage("ui", "colormenu_colorpicker_pipette").translate());
        this.pipetteButton.onClicked(e -> this.startEyedropper());
        y += HEX_ROW_HEIGHT + GAP;

        for (int row = 0; row < FAVORITE_ROW_COUNT; ++row) {
            int rowIndex = row;
            FormTextButton addFavoriteButton = this.addComponent(new FormTextButton("+", PADDING, y, SWATCH_SIZE, FormInputSize.SIZE_24, ButtonColor.BASE));
            addFavoriteButton.setTooltip(new LocalMessage("ui", "colormenu_colorpicker_addfavorite").translate());
            int swatchX = PADDING + SWATCH_SIZE + SWATCH_GAP;
            for (int i = 0; i < MAX_FAVORITES_SHOWN; ++i) {
                ColorSwatchComponent swatch = new ColorSwatchComponent(
                        swatchX, y, SWATCH_SIZE,
                        this::applyFavorite,
                        color -> this.removeFavorite(rowIndex, color));
                swatch.setTooltips(new LocalMessage("ui", "colormenu_swatch_favorite"));
                this.favoriteSwatches[row][i] = this.addComponent(swatch);
                swatchX += SWATCH_SIZE + SWATCH_GAP;
            }
            addFavoriteButton.onClicked(e -> {
                FavoriteColorStore.add(rowIndex, this.picker.getSelectedColor());
                this.refreshFavorites();
            });
            y += SWATCH_SIZE + GAP;
        }

        int buttonWidth = this.getWidth() / 2 - PADDING - 2;
        this.selectButton = this.addComponent(new FormTextButton("Apply", PADDING, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        this.selectButton.onClicked(e -> this.onApplied(this.picker.getSelectedColor()));
        FormTextButton cancelButton = this.addComponent(new FormTextButton("Cancel", this.getWidth() / 2 + 2, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        cancelButton.onClicked(e -> this.onApplied(null));

        this.picker.onChanged(e -> {
            this.updateHexFromPicker();
            this.selectButton.setActive(this.picker.getSelectedColor() != null);
            this.onSelected(this.picker.getSelectedColor());
        });
        this.hexInput.onSubmit(e -> this.applyHexInput());

        this.picker.setSelectedColor(startColor);
        this.selectButton.setActive(startColor != null);
        this.updateHexFromPicker();
        this.refreshFavorites();
    }

    private void startEyedropper() {
        this.onEyedropperStateChanged(true);
        EyedropperToolUtil.startEyedropper(
                color -> {
                    this.applyPickedColor(color);
                    this.onEyedropperStateChanged(false);
                },
                () -> this.onEyedropperStateChanged(false));
    }

    protected void onEyedropperStateChanged(boolean active) {
    }

    private void applyPickedColor(Color color) {
        this.picker.setSelectedColor(color);
        this.updateHexFromPicker();
        this.selectButton.setActive(true);
        this.onSelected(color);
    }

    private void applyFavorite(Color color) {
        this.picker.setSelectedColor(color);
        this.updateHexFromPicker();
        this.selectButton.setActive(true);
        this.onSelected(color);
    }

    private void removeFavorite(int row, Color color) {
        FavoriteColorStore.remove(row, color);
        this.refreshFavorites();
    }

    private void refreshFavorites() {
        for (int row = 0; row < FAVORITE_ROW_COUNT; ++row) {
            List<Color> favorites = FavoriteColorStore.getAll(row);
            for (int i = 0; i < this.favoriteSwatches[row].length; ++i) {
                this.favoriteSwatches[row][i].setColor(i < favorites.size() ? favorites.get(i) : null);
            }
        }
    }

    private void updateHexFromPicker() {
        Color color = this.picker.getSelectedColor();
        if (color == null) {
            this.hexInput.setText("", false);
            return;
        }
        this.hexInput.setText(String.format("%06X", color.getRGB() & 0xFFFFFF), false);
    }

    private void applyHexInput() {
        String raw = this.hexInput.getText().trim();
        if (raw.startsWith("#")) {
            raw = raw.substring(1);
        }
        if (raw.length() != 6) {
            this.updateHexFromPicker();
            return;
        }
        try {
            Color color = new Color(Integer.parseInt(raw, 16));
            this.picker.setSelectedColor(color);
            this.selectButton.setActive(true);
            this.onSelected(color);
        } catch (NumberFormatException e) {
            this.updateHexFromPicker();
        }
    }

    public abstract void onApplied(Color color);

    public abstract void onSelected(Color color);
}
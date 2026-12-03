package ColorMenu.modclass.ui;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.input.InputEvent;
import necesse.engine.input.controller.ControllerEvent;
import necesse.engine.localization.message.GameMessage;
import necesse.engine.window.WindowManager;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.Renderer;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.FormManager;
import necesse.gfx.forms.components.FormComponent;
import necesse.gfx.forms.controller.ControllerFocus;
import necesse.gfx.forms.controller.ControllerNavigationHandler;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.forms.position.FormPosition;
import necesse.gfx.forms.position.FormPositionContainer;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTooltips.GameTooltipManager;
import necesse.gfx.gameTooltips.GameTooltips;
import necesse.gfx.gameTooltips.StringTooltips;
import necesse.gfx.gameTooltips.TooltipLocation;
import necesse.gfx.ui.HoverStateTextures;

public class ColorMenuSlotComponent extends FormComponent implements FormPositionContainer {

    private FormPosition position;
    public final int regionIndex;
    private Color slotColor;
    private boolean isHovering;
    private final boolean useLargeSlot;
    private final BiConsumer<Integer, Color> onColorChanged;
    private final Form anchorForm;
    private GameMessage[] tooltips = new GameMessage[0];

    public ColorMenuSlotComponent(int regionIndex, int x, int y, Color slotColor, BiConsumer<Integer, Color> onColorChanged, Form anchorForm) {
        this(regionIndex, x, y, slotColor, onColorChanged, false, anchorForm);
    }

    public ColorMenuSlotComponent(int regionIndex, int x, int y, Color slotColor, BiConsumer<Integer, Color> onColorChanged, boolean useLargeSlot, Form anchorForm) {
        this.regionIndex = regionIndex;
        this.position = new FormFixedPosition(x, y);
        this.slotColor = slotColor;
        this.onColorChanged = onColorChanged;
        this.useLargeSlot = useLargeSlot;
        this.anchorForm = anchorForm;
    }

    public Color getSlotColor() {
        return this.slotColor;
    }

    public void setSlotColor(Color slotColor) {
        this.slotColor = slotColor;
    }

    public void setTooltips(GameMessage... tooltips) {
        this.tooltips = tooltips;
    }

    public GameTooltips getTooltips() {
        if (this.tooltips.length != 0) {
            StringTooltips out = new StringTooltips();
            for (GameMessage tooltip : this.tooltips) {
                out.add(tooltip.translate());
            }
            return out;
        }
        return null;
    }

    private GameTexture getSlotTexture() {
        HoverStateTextures variantTexture = this.useLargeSlot ? this.getInterfaceStyle().inventoryslot_big : this.getInterfaceStyle().inventoryslot_small;
        return this.isHovering ? variantTexture.highlighted : variantTexture.active;
    }

    @Override
    public void handleInputEvent(InputEvent event, TickManager tickManager, PlayerMob perspective) {
        if (event.isMouseMoveEvent()) {
            this.isHovering = this.isMouseOver(event);
            if (this.isHovering) {
                event.useMove();
            }
        }
        if (event.isUsed() || !this.isMouseOver(event)) {
            return;
        }
        if (event.state && event.getID() == -100) {
            this.openPicker(event);
            event.use();
        } else if (event.state && event.getID() == -99) {
            this.slotColor = null;
            if (this.onColorChanged != null) {
                this.onColorChanged.accept(this.regionIndex, null);
            }
            event.use();
        }
    }

    private void openPicker(InputEvent event) {
        ColorMenuSlotComponent slot = this;
        EnhancedColorSelectorFloatMenu menu = new EnhancedColorSelectorFloatMenu(this, this.slotColor == null ? Color.WHITE : this.slotColor) {
            @Override
            public void onApplied(Color color) {
                if (color != null) {
                    slot.slotColor = color;
                    if (slot.onColorChanged != null) {
                        slot.onColorChanged.accept(slot.regionIndex, color);
                    }
                }
            }

            @Override
            public void onSelected(Color color) {
            }
        };
        FormManager manager = this.getManager();
        if (manager != null) {
            int gap = 8;
            if (this.anchorForm != null) {
                int menuWidth = EnhancedColorPickerForm.getFormWidth();
                int menuHeight = EnhancedColorPickerForm.getFormHeight();
                int margin = 4;
                int hudWidth = WindowManager.getWindow().getHudWidth();
                int hudHeight = WindowManager.getWindow().getHudHeight();
                int drawX = this.anchorForm.getX() + this.anchorForm.getWidth() / 2 - menuWidth / 2;
                int drawY = this.anchorForm.getY() - menuHeight - gap;
                if (drawY < margin) {
                    int belowY = this.anchorForm.getY() + this.anchorForm.getHeight() + gap;
                    if (belowY + menuHeight + margin <= hudHeight) {
                        drawY = belowY;
                    } else {
                        drawY = margin;
                    }
                }
                drawX = Math.max(margin, Math.min(drawX, hudWidth - menuWidth - margin));
                manager.openFloatMenuAt(menu, drawX, drawY);
            } else {
                Rectangle bounds = this.getBoundingBox();
                manager.openFloatMenu(menu, this, event, bounds.width + gap, 0);
            }
        }
    }

    @Override
    public void addNextControllerFocus(List<ControllerFocus> list, int currentXOffset, int currentYOffset,
                                        ControllerNavigationHandler customNavigationHandler, Rectangle area, boolean draw) {
        ControllerFocus.add(list, area, this, this.getBoundingBox(), currentXOffset, currentYOffset,
                this.controllerInitialFocusPriority, customNavigationHandler);
    }

    @Override
    public void handleControllerEvent(ControllerEvent event, TickManager tickManager, PlayerMob perspective) {
    }

    @Override
    public void draw(TickManager tickManager, PlayerMob perspective, Rectangle renderBox) {
        Color color = this.getInterfaceStyle().activeElementColor;
        if (this.isHovering) {
            color = this.getInterfaceStyle().highlightElementColor;
        }
        GameTexture slotTexture = this.getSlotTexture();
        slotTexture.initDraw().color(color).draw(this.getX(), this.getY());
        if (this.slotColor != null) {
            int padding = 4;
            int innerWidth = Math.max(1, slotTexture.getWidth() - padding * 2);
            int innerHeight = Math.max(1, slotTexture.getHeight() - padding * 2);
            Renderer.initQuadDraw(innerWidth, innerHeight).color((float) this.slotColor.getRed() / 255.0f, (float) this.slotColor.getGreen() / 255.0f, (float) this.slotColor.getBlue() / 255.0f, 1.0f).draw(this.getX() + padding, this.getY() + padding);
        }
        GameTooltips hoverTooltips;
        if (this.isHovering && (hoverTooltips = this.getTooltips()) != null) {
            GameTooltipManager.addTooltip(hoverTooltips, TooltipLocation.FORM_FOCUS);
        }
    }

    @Override
    public List<Rectangle> getHitboxes() {
        GameTexture slotTexture = this.getSlotTexture();
        return Collections.singletonList(new Rectangle(this.getX(), this.getY(), slotTexture.getWidth(), slotTexture.getHeight()));
    }

    @Override
    public FormPosition getPosition() {
        return this.position;
    }

    @Override
    public void setPosition(FormPosition position) {
        this.position = position;
    }
}
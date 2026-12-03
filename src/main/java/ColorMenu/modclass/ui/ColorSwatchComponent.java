package ColorMenu.modclass.ui;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.input.InputEvent;
import necesse.engine.input.controller.ControllerEvent;
import necesse.engine.localization.message.GameMessage;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.Renderer;
import necesse.gfx.forms.components.FormComponent;
import necesse.gfx.forms.controller.ControllerFocus;
import necesse.gfx.forms.controller.ControllerNavigationHandler;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.forms.position.FormPosition;
import necesse.gfx.forms.position.FormPositionContainer;
import necesse.gfx.gameFont.FontManager;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.gameTooltips.GameTooltipManager;
import necesse.gfx.gameTooltips.GameTooltips;
import necesse.gfx.gameTooltips.StringTooltips;
import necesse.gfx.gameTooltips.TooltipLocation;

public class ColorSwatchComponent extends FormComponent implements FormPositionContainer {

    private FormPosition position;
    private final int size;
    private Color color;
    private boolean isHovering;
    private boolean selected;
    private String label;
    private final Consumer<Color> onClick;
    private final Consumer<Color> onRemove;
    private GameMessage[] tooltips = new GameMessage[0];

    public ColorSwatchComponent(int x, int y, int size, Consumer<Color> onClick, Consumer<Color> onRemove) {
        this.position = new FormFixedPosition(x, y);
        this.size = size;
        this.onClick = onClick;
        this.onRemove = onRemove;
    }

    public Color getColor() {
        return this.color;
    }

    public void setColor(Color color) {
        this.color = color;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public void setLabel(String label) {
        this.label = label;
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

    @Override
    public void handleInputEvent(InputEvent event, TickManager tickManager, PlayerMob perspective) {
        if (event.isMouseMoveEvent()) {
            this.isHovering = this.isMouseOver(event);
            if (this.isHovering) {
                event.useMove();
            }
        }
        if (event.isUsed() || this.color == null || !this.isMouseOver(event)) {
            return;
        }
        if (event.state && event.getID() == -100) {
            if (this.onClick != null) {
                this.onClick.accept(this.color);
            }
            event.use();
        } else if (event.state && event.getID() == -99) {
            if (this.onRemove != null) {
                this.onRemove.accept(this.color);
            }
            event.use();
        }
    }

    @Override
    public void handleControllerEvent(ControllerEvent event, TickManager tickManager, PlayerMob perspective) {
    }

    @Override
    public void addNextControllerFocus(List<ControllerFocus> list, int currentXOffset, int currentYOffset,
                                        ControllerNavigationHandler customNavigationHandler, Rectangle area, boolean draw) {
    }

    @Override
    public void draw(TickManager tickManager, PlayerMob perspective, Rectangle renderBox) {
        Color borderColor = (this.isHovering || this.selected) ? this.getInterfaceStyle().highlightElementColor : this.getInterfaceStyle().activeElementColor;
        Renderer.initQuadDraw(this.size, this.size).color((float) borderColor.getRed() / 255.0f, (float) borderColor.getGreen() / 255.0f, (float) borderColor.getBlue() / 255.0f, 1.0f).draw(this.getX(), this.getY());
        if (this.color != null) {
            Renderer.initQuadDraw(this.size - 4, this.size - 4).color((float) this.color.getRed() / 255.0f, (float) this.color.getGreen() / 255.0f, (float) this.color.getBlue() / 255.0f, 1.0f).draw(this.getX() + 2, this.getY() + 2);
        }
        if (this.label != null && !this.label.isEmpty()) {
            FontOptions fontOptions = new FontOptions(16).defaultColor(Color.WHITE);
            int textWidth = FontManager.bit.getWidthCeil(this.label, fontOptions);
            int textHeight = FontManager.bit.getHeightCeil(this.label, fontOptions);
            FontManager.bit.drawString(this.getX() + (this.size - textWidth) / 2, this.getY() + (this.size - textHeight) / 2, this.label, fontOptions);
        }
        GameTooltips hoverTooltips;
        if (this.isHovering && (hoverTooltips = this.getTooltips()) != null) {
            GameTooltipManager.addTooltip(hoverTooltips, TooltipLocation.FORM_FOCUS);
        }
    }

    @Override
    public List<Rectangle> getHitboxes() {
        return Collections.singletonList(new Rectangle(this.getX(), this.getY(), this.size, this.size));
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
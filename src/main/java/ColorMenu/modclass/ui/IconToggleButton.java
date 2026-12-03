package ColorMenu.modclass.ui;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.localization.message.GameMessage;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.forms.components.FormButtonToggle;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.forms.position.FormPosition;
import necesse.gfx.forms.position.FormPositionContainer;
import necesse.gfx.gameFont.FontManager;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTooltips.GameTooltipManager;
import necesse.gfx.gameTooltips.GameTooltips;
import necesse.gfx.gameTooltips.StringTooltips;
import necesse.gfx.gameTooltips.TooltipLocation;
import necesse.gfx.ui.HoverStateTextures;

public class IconToggleButton extends FormButtonToggle implements FormPositionContainer {

    private final int size;
    private final String label;
    private FormPosition position;
    private GameMessage[] tooltips = new GameMessage[0];

    public IconToggleButton(int x, int y, int size, String label, boolean toggled) {
        super(toggled);
        this.position = new FormFixedPosition(x, y);
        this.size = size;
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
    public void draw(TickManager tickManager, PlayerMob perspective, Rectangle renderBox) {
        Color drawColor = this.getDrawColor();
        HoverStateTextures slotTexture = this.getInterfaceStyle().inventoryslot_small;
        GameTexture texture = this.isHovering() ? slotTexture.highlighted : slotTexture.active;
        texture.initDraw().color(drawColor).draw(this.getX(), this.getY());
        if (this.label != null && !this.label.isEmpty()) {
            FontOptions fontOptions = new FontOptions(14).defaultColor(this.getTextColor());
            int textWidth = FontManager.bit.getWidthCeil(this.label, fontOptions);
            int textHeight = FontManager.bit.getHeightCeil(this.label, fontOptions);
            FontManager.bit.drawString(this.getX() + (this.size - textWidth) / 2, this.getY() + (this.size - textHeight) / 2, this.label, fontOptions);
        }
        GameTooltips hoverTooltips;
        if (this.isHovering() && (hoverTooltips = this.getTooltips()) != null) {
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
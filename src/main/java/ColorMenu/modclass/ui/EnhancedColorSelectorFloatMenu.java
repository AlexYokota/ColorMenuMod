package ColorMenu.modclass.ui;

import java.awt.Color;
import ColorMenu.modclass.tool.EyedropperToolUtil;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.input.InputEvent;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.forms.components.FormComponent;
import necesse.gfx.forms.floatMenu.FormFloatMenu;

public abstract class EnhancedColorSelectorFloatMenu extends FormFloatMenu {

    private boolean appliedPressed = false;

    public EnhancedColorSelectorFloatMenu(FormComponent parent, Color startColor) {
        super(parent);
        this.setForm(new EnhancedColorPickerForm(startColor) {
            @Override
            public void onApplied(Color color) {
                EnhancedColorSelectorFloatMenu.this.onApplied(color);
                EnhancedColorSelectorFloatMenu.this.appliedPressed = true;
                EnhancedColorSelectorFloatMenu.this.remove();
            }

            @Override
            public void onSelected(Color color) {
                EnhancedColorSelectorFloatMenu.this.onSelected(color);
            }
        });
    }

    public abstract void onApplied(Color color);

    public abstract void onSelected(Color color);

    @Override
    public void handleInputEvent(InputEvent event, TickManager tickManager, PlayerMob perspective) {
        boolean click = event.wasMouseClickEvent() || event.isMouseClickEvent();
        if (click && (EyedropperToolUtil.isActive() || EyedropperToolUtil.wasConsumed(event))) {
            return;
        }
        super.handleInputEvent(event, tickManager, perspective);
    }

    @Override
    public void dispose() {
        if (!this.isDisposed() && !this.appliedPressed) {
            this.onApplied(null);
        }
        super.dispose();
    }
}

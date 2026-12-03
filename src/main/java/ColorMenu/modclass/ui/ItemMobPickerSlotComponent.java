package ColorMenu.modclass.ui;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.input.InputEvent;
import necesse.engine.input.controller.ControllerEvent;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.forms.FormManager;
import necesse.gfx.forms.components.FormComponent;
import necesse.gfx.forms.controller.ControllerFocus;
import necesse.gfx.forms.controller.ControllerNavigationHandler;
import necesse.gfx.forms.floatMenu.SelectionFloatMenu;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.forms.position.FormPosition;
import necesse.gfx.forms.position.FormPositionContainer;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.ui.HoverStateTextures;
import necesse.inventory.InventoryItem;
import necesse.inventory.InventorySlot;
import necesse.inventory.PlayerEquipmentInventory;
import necesse.inventory.item.Item;
import necesse.inventory.item.armorItem.ArmorItem;
import necesse.inventory.item.mountItem.MountItem;
import necesse.inventory.item.placeableItem.followerSummonItem.FollowerSummonPlaceableItem;
import necesse.inventory.item.toolItem.ToolItem;

public class ItemMobPickerSlotComponent extends FormComponent implements FormPositionContainer {

    private static final int SIZE = 32;

    private FormPosition position;
    private final PlayerMob player;
    private final Consumer<InventoryItem> onSelected;
    private InventoryItem selectedItem;
    private InventorySlot selectedSlot;
    private boolean isHovering;

    public ItemMobPickerSlotComponent(int x, int y, PlayerMob player, Consumer<InventoryItem> onSelected) {
        this.position = new FormFixedPosition(x, y);
        this.player = player;
        this.onSelected = onSelected;
    }

    public InventoryItem getSelectedItem() {
        return this.selectedItem;
    }

    public InventorySlot getSelectedSlot() {
        return this.selectedSlot;
    }

    private static boolean isEligible(Item item) {
        return item instanceof ArmorItem || item instanceof ToolItem || item instanceof MountItem || item instanceof FollowerSummonPlaceableItem;
    }

    private void openPicker(InputEvent event) {
        SelectionFloatMenu menu = new SelectionFloatMenu(this, SelectionFloatMenu.Solid(new FontOptions(12)), 160);
        menu.setCreateEvent(event);
        if (this.player == null) {
            menu.add("No player found", () -> {
                menu.remove();
            });
        } else {
            List<InventorySlot> eligible = new ArrayList<>();
            this.player.getInv().streamInventorySlots(false, false, false, false).forEach(slot -> {
                Item itemSlot = slot.getItemSlot();
                if (itemSlot != null && !slot.isSlotClear() && isEligible(itemSlot)) {
                    eligible.add(slot);
                }
            });
            if (eligible.isEmpty()) {
                menu.add("No eligible items", () -> {
                    menu.remove();
                });
            } else {
                for (InventorySlot slot : eligible) {
                    InventoryItem inventoryItem = slot.getItem();
                    String baseLabel = inventoryItem.item.getDisplayName(inventoryItem);
                    String label = slot.inventory instanceof PlayerEquipmentInventory ? baseLabel + " (worn)" : baseLabel;
                    menu.add(label, () -> {
                        this.selectedItem = inventoryItem;
                        this.selectedSlot = slot;
                        if (this.onSelected != null) {
                            this.onSelected.accept(inventoryItem);
                        }
                        menu.remove();
                    });
                }
            }
        }
        FormManager manager = this.getManager();
        if (manager != null) {
            manager.openFloatMenu(menu, this, event, 0, SIZE + 4);
        }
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
        }
    }

    @Override
    public void handleControllerEvent(ControllerEvent event, TickManager tickManager, PlayerMob perspective) {
    }

    @Override
    public void addNextControllerFocus(List<ControllerFocus> list, int currentXOffset, int currentYOffset,
                                        ControllerNavigationHandler customNavigationHandler, Rectangle area, boolean draw) {
        ControllerFocus.add(list, area, this, this.getBoundingBox(), currentXOffset, currentYOffset,
                this.controllerInitialFocusPriority, customNavigationHandler);
    }

    @Override
    public void draw(TickManager tickManager, PlayerMob perspective, Rectangle renderBox) {
        Color color = this.getInterfaceStyle().activeElementColor;
        if (this.isHovering) {
            color = this.getInterfaceStyle().highlightElementColor;
        }
        HoverStateTextures variantTexture = this.getInterfaceStyle().inventoryslot_big;
        GameTexture slotTexture = this.isHovering ? variantTexture.highlighted : variantTexture.active;
        slotTexture.initDraw().color(color).draw(this.getX(), this.getY());
        if (this.selectedItem != null) {
            this.selectedItem.drawIcon(perspective, this.getX() + 4, this.getY() + 4, SIZE, Color.WHITE);
        }
    }

    @Override
    public List<Rectangle> getHitboxes() {
        return Collections.singletonList(new Rectangle(this.getX(), this.getY(), SIZE, SIZE));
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
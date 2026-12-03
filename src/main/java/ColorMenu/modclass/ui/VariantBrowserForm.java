package ColorMenu.modclass.ui;

import java.util.ArrayList;
import java.util.List;
import ColorMenu.modclass.color.PieceVariantAssignmentStore;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.RegionVariantStore;
import ColorMenu.modclass.editor.RegionMapRenderer;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignRemove;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignSet;
import ColorMenu.modclass.recolor.RegionMapCodec;
import ColorMenu.modclass.sync.RegionVariantSyncManager;
import ColorMenu.modclass.recolor.RegionOverrideResolver;
import ColorMenu.modclass.recolor.TextureColorRegions;
import ColorMenu.modclass.tool.VariantApplyToolUtil;
import necesse.engine.GlobalData;
import necesse.engine.commands.PermissionLevel;
import necesse.engine.input.InputEvent;
import necesse.engine.network.client.Client;
import necesse.engine.state.MainGame;
import necesse.engine.window.WindowManager;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.FormManager;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormTextButton;
import necesse.gfx.forms.floatMenu.SelectionFloatMenu;
import necesse.gfx.forms.position.FormFixedPosition;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.ui.ButtonColor;

public class VariantBrowserForm extends Form {

    private static final int PADDING = 8;
    private static final int ROW_GAP = 10;
    private static final int BUTTON_HEIGHT = 24;
    private static final int MAX_PREVIEW = 200;
    private static final int MIN_FORM_WIDTH = 220;
    private static final int GAP = 8;
    private static final PermissionLevel ALL_INSTANCES_MIN_PERMISSION = PermissionLevel.MODERATOR;

    private static VariantBrowserForm instance;

    private final ColorMenuForm menuForm;

    public VariantBrowserForm(ColorMenuForm menuForm, String preselectVariant) {
        super("variantBrowser", computeFormWidth(preselectVariant), computeFormHeight(preselectVariant));
        instance = this;
        this.menuForm = menuForm;
        this.setPosition(new AboveMainFormPosition(this.getWidth(), this.getHeight()));

        List<String> names = new ArrayList<>(RegionVariantStore.list());
        names.sort(String::compareTo);
        String activeVariant = resolveInitialVariant(preselectVariant);

        int y = PADDING;
        FormTextButton dropdownButton = this.addComponent(new FormTextButton(activeVariant == null ? "No variants saved" : activeVariant, PADDING, y, this.getWidth() - PADDING * 2, FormInputSize.SIZE_24, ButtonColor.BASE));
        dropdownButton.onClicked(e -> this.openVariantDropdown(dropdownButton, names, e.event));
        y += BUTTON_HEIGHT + ROW_GAP;

        int[] previewSize = computePreviewSize(activeVariant);
        if (activeVariant != null) {
            int previewX = PADDING + Math.max(0, (this.getWidth() - PADDING * 2 - previewSize[0]) / 2);
            int scale = previewScale(activeVariant);
            PixelPreviewComponent previewComponent = this.addComponent(new PixelPreviewComponent(previewX, y, decodedWidth(activeVariant), decodedHeight(activeVariant), scale));
            previewComponent.setSource(buildPreviewTexture(activeVariant), 0, 0);
        }
        y += previewSize[1] + ROW_GAP;

        PixelPieceKey ownerKey = resolveOwnerKey(activeVariant);
        boolean isItemMob = ownerKey != null && isItemMobRole(ownerKey.pieceAddress);
        boolean canSetDefault = hasAllInstancesPermission();

        int rowButtonWidth = (this.getWidth() - PADDING * 2 - GAP) / 2;
        FormTextButton applyButton = this.addComponent(new FormTextButton("Apply", PADDING, y, rowButtonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        FormTextButton setDefaultButton = this.addComponent(new FormTextButton("Set Default", PADDING + rowButtonWidth + GAP, y, rowButtonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        y += BUTTON_HEIGHT + ROW_GAP;

        FormTextButton deleteButton = this.addComponent(new FormTextButton("Delete", PADDING, y, rowButtonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));
        FormTextButton closeButton = this.addComponent(new FormTextButton("Close", PADDING + rowButtonWidth + GAP, y, rowButtonWidth, FormInputSize.SIZE_24, ButtonColor.BASE));

        applyButton.setActive(activeVariant != null && !isItemMob);
        setDefaultButton.setActive(activeVariant != null && ownerKey != null && !isItemMob && canSetDefault);
        deleteButton.setActive(activeVariant != null);

        String finalActiveVariant = activeVariant;
        PixelPieceKey finalOwnerKey = ownerKey;
        applyButton.onClicked(e -> {
            if (finalActiveVariant != null && !isItemMob) {
                VariantApplyToolUtil.startApplyTool(this.menuForm, finalActiveVariant);
                this.close();
            }
        });
        setDefaultButton.onClicked(e -> {
            if (finalActiveVariant == null || finalOwnerKey == null || isItemMobRole(finalOwnerKey.pieceAddress) || !hasAllInstancesPermission()) {
                return;
            }
            Client client = getLocalClient();
            if (client == null) {
                return;
            }
            String pieceAddress = PixelPieceKey.allInstances(finalOwnerKey.objectStringID, finalOwnerKey.pieceAddress).toAddressString();
            client.network.sendPacket(new PacketColorMenuVariantAssignSet(pieceAddress, finalActiveVariant));
        });
        deleteButton.onClicked(e -> {
            if (finalActiveVariant != null) {
                this.deleteVariant(finalActiveVariant);
            }
        });
        closeButton.onClicked(e -> this.close());
    }

    private void openVariantDropdown(FormTextButton dropdownButton, List<String> names, InputEvent event) {
        SelectionFloatMenu menu = new SelectionFloatMenu(dropdownButton, SelectionFloatMenu.Solid(new FontOptions(12)), dropdownButton.getWidth());
        if (names.isEmpty()) {
            menu.add("No variants saved", () -> {
            });
        } else {
            for (String name : names) {
                menu.add(name, () -> {
                    ColorMenuForm targetMenuForm = this.menuForm;
                    this.close();
                    VariantBrowserForm.openFor(targetMenuForm, name);
                });
            }
        }
        FormManager manager = dropdownButton.getManager();
        if (manager != null) {
            manager.openFloatMenu(menu, dropdownButton, event, 0, BUTTON_HEIGHT + 4);
        }
    }

    private void deleteVariant(String variantName) {
        List<PixelPieceKey> removedKeys = PieceVariantAssignmentStore.removeAllForVariant(variantName);
        Client client = getLocalClient();
        for (PixelPieceKey key : removedKeys) {
            if (isItemMobRole(key.pieceAddress)) {
                continue;
            }
            if (key.scope == PixelPieceKey.Scope.THIS_INSTANCE) {
                RegionOverrideResolver.forgetInstance(key.objectStringID, key.worldKey, key.levelStringID, key.tileX, key.tileY);
            }
            if (client != null) {
                client.network.sendPacket(new PacketColorMenuVariantAssignRemove(key.toAddressString()));
            }
        }
        RegionVariantSyncManager.requestRemoval(client, variantName);
        RegionVariantStore.remove(variantName);
        ColorMenuForm targetMenuForm = this.menuForm;
        this.close();
        VariantBrowserForm.openFor(targetMenuForm, null);
    }

    public void close() {
        this.setHidden(true);
        this.dispose();
        if (instance == this) {
            instance = null;
        }
    }

    public static void openFor(ColorMenuForm menuForm, String preselectVariant) {
        if (instance != null) {
            instance.close();
        }
        VariantBrowserForm form = new VariantBrowserForm(menuForm, preselectVariant);
        if (GlobalData.getCurrentState() instanceof MainGame) {
            ((MainGame) GlobalData.getCurrentState()).formManager.addComponent(form);
            form.tryPutOnTop();
        }
    }

    private static boolean isItemMobRole(String pieceAddress) {
        return pieceAddress != null && (pieceAddress.startsWith("item:") || pieceAddress.startsWith("mob:"));
    }

    private static Client getLocalClient() {
        if (GlobalData.getCurrentState() instanceof MainGame) {
            return ((MainGame) GlobalData.getCurrentState()).getClient();
        }
        return null;
    }

    private static boolean hasAllInstancesPermission() {
        Client client = getLocalClient();
        if (client == null) {
            return false;
        }
        return client.getPermissionLevel().getLevel() >= ALL_INSTANCES_MIN_PERMISSION.getLevel();
    }

    private static String resolveInitialVariant(String preselect) {
        List<String> names = RegionVariantStore.list();
        if (preselect != null && names.contains(preselect)) {
            return preselect;
        }
        if (names.isEmpty()) {
            return null;
        }
        List<String> sorted = new ArrayList<>(names);
        sorted.sort(String::compareTo);
        return sorted.get(0);
    }

    private static PixelPieceKey resolveOwnerKey(String variantName) {
        if (variantName == null) {
            return null;
        }
        String ownerAddress = RegionVariantStore.getOwner(variantName);
        if (ownerAddress != null) {
            PixelPieceKey parsed = PixelPieceKey.fromAddressString(ownerAddress);
            if (parsed != null) {
                return parsed;
            }
            return PixelPieceKey.allInstances(ownerAddress, "");
        }
        String fallbackOwner = PieceVariantAssignmentStore.findAnyObjectStringIDForVariant(variantName);
        return fallbackOwner == null ? null : PixelPieceKey.allInstances(fallbackOwner, "");
    }

    private static GameTexture buildPreviewTexture(String variantName) {
        GameTexture encoded = RegionVariantStore.get(variantName);
        if (encoded == null) {
            return null;
        }
        TextureColorRegions regions = RegionMapCodec.decode(encoded);
        return RegionMapRenderer.renderFlat(encoded, regions, "variantpreview " + variantName + " " + System.nanoTime());
    }

    private static int decodedWidth(String variantName) {
        GameTexture encoded = RegionVariantStore.get(variantName);
        return encoded == null ? 1 : encoded.getWidth();
    }

    private static int decodedHeight(String variantName) {
        GameTexture encoded = RegionVariantStore.get(variantName);
        return encoded == null ? 1 : encoded.getHeight();
    }

    private static int previewScale(String variantName) {
        int width = decodedWidth(variantName);
        int height = decodedHeight(variantName);
        int scaleByWidth = Math.max(1, MAX_PREVIEW / width);
        int scaleByHeight = Math.max(1, MAX_PREVIEW / height);
        return Math.max(1, Math.min(scaleByWidth, scaleByHeight));
    }

    private static int[] computePreviewSize(String variantName) {
        if (variantName == null) {
            return new int[]{0, 0};
        }
        int scale = previewScale(variantName);
        return new int[]{decodedWidth(variantName) * scale, decodedHeight(variantName) * scale};
    }

    private static int computeFormWidth(String variantName) {
        String resolved = resolveInitialVariant(variantName);
        int[] previewSize = computePreviewSize(resolved);
        return Math.max(MIN_FORM_WIDTH, previewSize[0] + PADDING * 2);
    }

    private static int computeFormHeight(String variantName) {
        String resolved = resolveInitialVariant(variantName);
        int[] previewSize = computePreviewSize(resolved);
        return PADDING + BUTTON_HEIGHT + ROW_GAP + previewSize[1] + ROW_GAP + BUTTON_HEIGHT + ROW_GAP + BUTTON_HEIGHT + PADDING;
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
package ColorMenu;

import java.io.File;
import ColorMenu.modclass.color.ColorMenuServerConfig;
import ColorMenu.modclass.color.FavoriteColorStore;
import ColorMenu.modclass.color.ObjectColorAliases;
import ColorMenu.modclass.color.PieceVariantAssignmentStore;
import ColorMenu.modclass.color.RegionVariantStore;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.packet.PacketColorMenuDeliveryAck;
import ColorMenu.modclass.packet.PacketColorMenuInitialSyncRequest;
import ColorMenu.modclass.packet.PacketColorMenuItemQuickColorSet;
import ColorMenu.modclass.packet.PacketColorMenuItemRevert;
import ColorMenu.modclass.packet.PacketColorMenuItemVariantApply;
import ColorMenu.modclass.packet.PacketColorMenuMobRecolorPush;
import ColorMenu.modclass.packet.PacketColorMenuMobRecolorRequest;
import ColorMenu.modclass.packet.PacketColorMenuTileColorPush;
import ColorMenu.modclass.packet.PacketColorMenuTileColorRemove;
import ColorMenu.modclass.packet.PacketColorMenuTileColorSet;
import ColorMenu.modclass.packet.PacketColorMenuTileColorSyncChunk;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignPush;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignRemove;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignSet;
import ColorMenu.modclass.packet.PacketColorMenuVariantAssignSyncChunk;
import ColorMenu.modclass.packet.PacketColorMenuVariantContentPush;
import ColorMenu.modclass.packet.PacketColorMenuVariantContentRemove;
import ColorMenu.modclass.packet.PacketColorMenuVariantContentUpload;
import ColorMenu.modclass.packet.PacketColorMenuWorldContext;
import ColorMenu.modclass.patch.GenericRecolorSupport;
import ColorMenu.modclass.patch.PlantRecolorSupport;
import ColorMenu.modclass.patch.RecolorPatchSupport;
import ColorMenu.modclass.patch.FruitBushRecolorSupport;
import ColorMenu.modclass.sync.ColorMenuReliableDeliveryManager;
import ColorMenu.modclass.sync.ColorMenuWorldData;
import necesse.engine.GameEventListener;
import necesse.engine.GameEvents;
import necesse.engine.GlobalData;
import necesse.engine.events.ServerClientDisconnectEvent;
import necesse.engine.input.Control;
import necesse.engine.modLoader.annotations.ModEntry;
import necesse.engine.registries.ObjectRegistry;
import necesse.engine.registries.PacketRegistry;
import necesse.engine.registries.WorldDataRegistry;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.WallObject;

@ModEntry
public class ColorMenuMod {

    public static Control CYCLE_LAYER_CONTROL;
    public static Control OPEN_MENU_CONTROL;

    public void init() {
        File colorMenuDataDir = new File(GlobalData.appDataPath() + "mods/ColorMenu");
        TileColorStore.setSaveFile(new File(colorMenuDataDir, "tilecolors.dat"));
        FavoriteColorStore.setSaveFile(new File(colorMenuDataDir, "favoritecolors.dat"));
        RegionVariantStore.setSaveDirectory(new File(colorMenuDataDir, "regionvariants"));
        PieceVariantAssignmentStore.setSaveFile(new File(colorMenuDataDir, "regionassignments.dat"));
        ColorMenu.modclass.recolor.TextureRegionConfig.load(new File(colorMenuDataDir, "regionconfig.txt"));
        ColorMenuServerConfig.load(new File(colorMenuDataDir, "serverconfig.txt"));
        CYCLE_LAYER_CONTROL = Control.addModControl(new Control(82, "colormenu_cyclelayer"));
        OPEN_MENU_CONTROL = Control.addModControl(new Control(78, "colormenu_openmenu"));

        PacketRegistry.registerPacket(PacketColorMenuTileColorSet.class);
        PacketRegistry.registerPacket(PacketColorMenuTileColorRemove.class);
        PacketRegistry.registerPacket(PacketColorMenuTileColorPush.class);
        PacketRegistry.registerPacket(PacketColorMenuVariantAssignSet.class);
        PacketRegistry.registerPacket(PacketColorMenuVariantAssignRemove.class);
        PacketRegistry.registerPacket(PacketColorMenuVariantAssignPush.class);
        PacketRegistry.registerPacket(PacketColorMenuInitialSyncRequest.class);
        PacketRegistry.registerPacket(PacketColorMenuTileColorSyncChunk.class);
        PacketRegistry.registerPacket(PacketColorMenuVariantAssignSyncChunk.class);
        PacketRegistry.registerPacket(PacketColorMenuDeliveryAck.class);
        PacketRegistry.registerPacket(PacketColorMenuItemQuickColorSet.class);
        PacketRegistry.registerPacket(PacketColorMenuItemVariantApply.class);
        PacketRegistry.registerPacket(PacketColorMenuItemRevert.class);
        PacketRegistry.registerPacket(PacketColorMenuMobRecolorRequest.class);
        PacketRegistry.registerPacket(PacketColorMenuMobRecolorPush.class);
        PacketRegistry.registerPacket(PacketColorMenuWorldContext.class);
        PacketRegistry.registerPacket(PacketColorMenuVariantContentUpload.class);
        PacketRegistry.registerPacket(PacketColorMenuVariantContentPush.class);
        PacketRegistry.registerPacket(PacketColorMenuVariantContentRemove.class);

        WorldDataRegistry.registerWorldData(ColorMenuWorldData.KEY, ColorMenuWorldData.class);

        GameEvents.addListener(ServerClientDisconnectEvent.class, new GameEventListener<ServerClientDisconnectEvent>() {
            @Override
            public void onEvent(ServerClientDisconnectEvent event) {
                ColorMenuReliableDeliveryManager.clear(event.client);
            }
        });

        ColorMenuReliableDeliveryManager.startTicking();
    }

    public void initResources() {
        int registeredCount = 0;
        int wallCount = 0;
        for (GameObject object : ObjectRegistry.getObjects()) {
            if (GenericRecolorSupport.hasTextureField(object.getClass())) {
                RecolorPatchSupport.registerClass(object.getClass());
                ++registeredCount;
            }
            if (object instanceof WallObject) {
                ++wallCount;
            }
        }
        System.out.println("ColorMenu debug: auto-registered " + registeredCount + " object classes for recoloring");
        System.out.println("ColorMenu debug: detected " + wallCount + " wall object classes for wall recoloring");
        System.out.flush();
        RecolorPatchSupport.warmCroppedSnapshots();
        FruitBushRecolorSupport.warmSnapshots();
        PlantRecolorSupport.warmSheets();
    }

    public void postInit() {
        ObjectColorAliases.rebuild();
        TileColorStore.load();
    }
}
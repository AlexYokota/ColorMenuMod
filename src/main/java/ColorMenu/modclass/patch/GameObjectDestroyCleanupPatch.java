package ColorMenu.modclass.patch;

import java.awt.Point;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import necesse.engine.GlobalData;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.ServerClient;
import necesse.engine.state.MainGame;
import necesse.entity.mobs.Attacker;
import necesse.entity.pickup.ItemPickupEntity;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;
import necesse.level.maps.multiTile.MultiTile;
import net.bytebuddy.asm.Advice;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.TileColorKey;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.editor.PixelPieceSourceKeyResolver;
import ColorMenu.modclass.packet.PacketColorMenuTileColorRemove;
import ColorMenu.modclass.sync.PieceVariantOwnershipRegistry;
import ColorMenu.modclass.sync.TileColorOwnershipRegistry;

@ModMethodPatch(target = GameObject.class, name = "onDestroyed", arguments = {Level.class, int.class, int.class, int.class, Attacker.class, ServerClient.class, ArrayList.class})
public class GameObjectDestroyCleanupPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This GameObject object, @Advice.Argument(0) Level level, @Advice.Argument(1) int layerID, @Advice.Argument(2) int x, @Advice.Argument(3) int y) {
        if (!RecolorPatchSupport.isRecolorable(object)) {
            return;
        }

        int rotation = level.getObjectRotation(layerID, x, y);
        MultiTile multiTile = object.getMultiTile(rotation);
        Optional<Point> masterPos = multiTile.getMasterTilePos(x, y);
        int masterTileX = masterPos.isPresent() ? masterPos.get().x : x;
        int masterTileY = masterPos.isPresent() ? masterPos.get().y : y;
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;

        if (level.isServer()) {
            TileColorKey colorKey = new TileColorKey(worldKey, levelStringID, object.getStringID(), layerID, masterTileX, masterTileY);
            TileColorOwnershipRegistry.removeAll(colorKey);

            Set<String> baseKeys = new HashSet<>();
            String resolvedKey = PixelPieceSourceKeyResolver.resolveForLayer(level, layerID, x, y);
            if (resolvedKey != null) {
                baseKeys.add(resolvedKey);
            }
            if (RecolorPatchSupport.isRegistered(object)) {
                for (Field field : GenericRecolorSupport.getAllTextureFields(object.getClass())) {
                    baseKeys.add(GenericRecolorSupport.sourceKeyForField(object, field));
                }
            }
            for (String baseKey : baseKeys) {
                PixelPieceKey instanceKey = PixelPieceKey.thisInstance(baseKey, "", worldKey, levelStringID, masterTileX, masterTileY);
                PieceVariantOwnershipRegistry.removeAll(instanceKey.toAddressString());
            }
            return;
        }

        ObservedTextureFieldRegistry.clear(worldKey, levelStringID, masterTileX, masterTileY, object.getStringID());

        if (!(GlobalData.getCurrentState() instanceof MainGame)) {
            return;
        }
        Client client = ((MainGame) GlobalData.getCurrentState()).getClient();
        if (client == null) {
            return;
        }
        TileColorKey key = new TileColorKey(worldKey, levelStringID, object.getStringID(), layerID, masterTileX, masterTileY);
        client.network.sendPacket(new PacketColorMenuTileColorRemove(key));
    }
}
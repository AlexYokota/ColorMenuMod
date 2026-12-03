package ColorMenu.modclass.patch;

import java.util.ArrayList;
import necesse.engine.GlobalData;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.ServerClient;
import necesse.engine.state.MainGame;
import necesse.entity.mobs.Attacker;
import necesse.entity.pickup.ItemPickupEntity;
import necesse.level.gameTile.GameTile;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import ColorMenu.modclass.color.PixelPieceKey;
import ColorMenu.modclass.color.TileColorKey;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.editor.PixelPieceSourceKeyResolver;
import ColorMenu.modclass.packet.PacketColorMenuTileColorRemove;
import ColorMenu.modclass.sync.PieceVariantOwnershipRegistry;
import ColorMenu.modclass.sync.TileColorOwnershipRegistry;

@ModMethodPatch(target = GameTile.class, name = "onDestroyed", arguments = {Level.class, int.class, int.class, Attacker.class, ServerClient.class, ArrayList.class})
public class GameTileDestroyCleanupPatch {

    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This GameTile tile, @Advice.Argument(0) Level level, @Advice.Argument(1) int x, @Advice.Argument(2) int y) {
        if (!TileRecolorSupport.isColorableTile(level, x, y)) {
            return;
        }

        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;

        if (level.isServer()) {
            TileColorKey colorKey = new TileColorKey(worldKey, levelStringID, tile.getStringID(), TileRecolorSupport.TILE_LAYER_ID, x, y);
            TileColorOwnershipRegistry.removeAll(colorKey);

            String baseKey = PixelPieceSourceKeyResolver.resolveForLayer(level, TileRecolorSupport.TILE_LAYER_ID, x, y);
            if (baseKey != null) {
                PixelPieceKey instanceKey = PixelPieceKey.thisInstance(baseKey, "", worldKey, levelStringID, x, y);
                PieceVariantOwnershipRegistry.removeAll(instanceKey.toAddressString());
            }
            return;
        }

        if (!(GlobalData.getCurrentState() instanceof MainGame)) {
            return;
        }
        Client client = ((MainGame) GlobalData.getCurrentState()).getClient();
        if (client == null) {
            return;
        }
        TileColorKey key = new TileColorKey(worldKey, levelStringID, tile.getStringID(), TileRecolorSupport.TILE_LAYER_ID, x, y);
        client.network.sendPacket(new PacketColorMenuTileColorRemove(key));
    }
}
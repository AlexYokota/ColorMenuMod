package ColorMenu.modclass.packet;

import ColorMenu.modclass.color.TileColorKey;
import ColorMenu.modclass.sync.ColorMenuPacketCodec;
import ColorMenu.modclass.sync.ColorMenuSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuTileColorRemove extends Packet {

    public final TileColorKey key;

    public PacketColorMenuTileColorRemove(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.key = ColorMenuPacketCodec.readTileColorKey(reader);
    }

    public PacketColorMenuTileColorRemove(TileColorKey key) {
        this.key = key;
        PacketWriter writer = new PacketWriter(this);
        ColorMenuPacketCodec.writeTileColorKey(writer, key);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuSyncManager.onTileColorRemove(server, client, this.key);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
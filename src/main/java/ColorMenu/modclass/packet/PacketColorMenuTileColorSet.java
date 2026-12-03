package ColorMenu.modclass.packet;

import java.awt.Color;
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

public class PacketColorMenuTileColorSet extends Packet {

    public final TileColorKey key;
    public final Color[] colors;

    public PacketColorMenuTileColorSet(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.key = ColorMenuPacketCodec.readTileColorKey(reader);
        this.colors = ColorMenuPacketCodec.readColors(reader);
    }

    public PacketColorMenuTileColorSet(TileColorKey key, Color[] colors) {
        this.key = key;
        this.colors = colors;
        PacketWriter writer = new PacketWriter(this);
        ColorMenuPacketCodec.writeTileColorKey(writer, key);
        ColorMenuPacketCodec.writeColors(writer, colors);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuSyncManager.onTileColorSet(server, client, this.key, this.colors);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
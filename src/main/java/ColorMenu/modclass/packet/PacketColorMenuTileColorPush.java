package ColorMenu.modclass.packet;

import java.awt.Color;
import ColorMenu.modclass.color.TileColorKey;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.sync.ColorMenuPacketCodec;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuTileColorPush extends Packet {

    public final long deliveryID;
    public final TileColorKey key;
    public final Color[] colors;

    public PacketColorMenuTileColorPush(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.deliveryID = reader.getNextLong();
        this.key = ColorMenuPacketCodec.readTileColorKey(reader);
        this.colors = ColorMenuPacketCodec.readColors(reader);
    }

    public PacketColorMenuTileColorPush(long deliveryID, TileColorKey key, Color[] colors) {
        this.deliveryID = deliveryID;
        this.key = key;
        this.colors = colors;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextLong(deliveryID);
        ColorMenuPacketCodec.writeTileColorKey(writer, key);
        ColorMenuPacketCodec.writeColors(writer, colors);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
        TileColorStore.remove(this.key.worldKey, this.key.levelStringID, this.key.objectStringID, this.key.layerID, this.key.tileX, this.key.tileY);
        if (this.colors.length > 0) {
            TileColorStore.applyPartial(this.key.worldKey, this.key.levelStringID, this.key.objectStringID, this.key.layerID, this.key.tileX, this.key.tileY, this.colors);
        }
        client.network.sendPacket(new PacketColorMenuDeliveryAck(this.deliveryID));
    }
}
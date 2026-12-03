package ColorMenu.modclass.packet;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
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

public class PacketColorMenuTileColorSyncChunk extends Packet {

    public final long deliveryID;
    public final List<TileColorKey> keys;
    public final List<Color[]> colors;

    public PacketColorMenuTileColorSyncChunk(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.deliveryID = reader.getNextLong();
        int count = reader.getNextShortUnsigned();
        this.keys = new ArrayList<>(count);
        this.colors = new ArrayList<>(count);
        for (int i = 0; i < count; ++i) {
            this.keys.add(ColorMenuPacketCodec.readTileColorKey(reader));
            this.colors.add(ColorMenuPacketCodec.readColors(reader));
        }
    }

    public PacketColorMenuTileColorSyncChunk(long deliveryID, List<TileColorKey> keys, List<Color[]> colors) {
        this.deliveryID = deliveryID;
        this.keys = keys;
        this.colors = colors;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextLong(deliveryID);
        writer.putNextShortUnsigned(keys.size());
        for (int i = 0; i < keys.size(); ++i) {
            ColorMenuPacketCodec.writeTileColorKey(writer, keys.get(i));
            ColorMenuPacketCodec.writeColors(writer, colors.get(i));
        }
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
        for (int i = 0; i < this.keys.size(); ++i) {
            TileColorKey key = this.keys.get(i);
            Color[] regionColors = this.colors.get(i);
            TileColorStore.remove(key.worldKey, key.levelStringID, key.objectStringID, key.layerID, key.tileX, key.tileY);
            if (regionColors.length > 0) {
                TileColorStore.applyPartial(key.worldKey, key.levelStringID, key.objectStringID, key.layerID, key.tileX, key.tileY, regionColors);
            }
        }
        client.network.sendPacket(new PacketColorMenuDeliveryAck(this.deliveryID));
    }
}
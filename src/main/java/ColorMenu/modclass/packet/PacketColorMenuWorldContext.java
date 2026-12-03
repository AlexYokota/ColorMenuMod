package ColorMenu.modclass.packet;

import ColorMenu.modclass.color.TileColorWorldContext;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuWorldContext extends Packet {

    public final long deliveryID;
    public final String worldKey;

    public PacketColorMenuWorldContext(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.deliveryID = reader.getNextLong();
        this.worldKey = reader.getNextStringLong();
    }

    public PacketColorMenuWorldContext(long deliveryID, String worldKey) {
        this.deliveryID = deliveryID;
        this.worldKey = worldKey;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextLong(deliveryID);
        writer.putNextStringLong(worldKey);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
        TileColorWorldContext.setOverrideWorldKey(this.worldKey);
        client.network.sendPacket(new PacketColorMenuDeliveryAck(this.deliveryID));
    }
}
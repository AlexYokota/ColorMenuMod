package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.ColorMenuReliableDeliveryManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuDeliveryAck extends Packet {

    public final long deliveryID;

    public PacketColorMenuDeliveryAck(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.deliveryID = reader.getNextLong();
    }

    public PacketColorMenuDeliveryAck(long deliveryID) {
        this.deliveryID = deliveryID;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextLong(deliveryID);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuReliableDeliveryManager.onAck(client, this.deliveryID);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
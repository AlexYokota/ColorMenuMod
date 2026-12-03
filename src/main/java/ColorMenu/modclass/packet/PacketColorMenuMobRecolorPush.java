package ColorMenu.modclass.packet;

import java.awt.Color;
import ColorMenu.modclass.sync.ColorMenuPacketCodec;
import ColorMenu.modclass.sync.MobRecolorClientCache;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuMobRecolorPush extends Packet {

    public final long deliveryID;
    public final int uniqueID;
    public final Color[] colors;
    public final String variantName;

    public PacketColorMenuMobRecolorPush(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.deliveryID = reader.getNextLong();
        this.uniqueID = reader.getNextInt();
        this.colors = ColorMenuPacketCodec.readColors(reader);
        this.variantName = reader.getNextStringLong();
    }

    public PacketColorMenuMobRecolorPush(long deliveryID, int uniqueID, Color[] colors, String variantName) {
        this.deliveryID = deliveryID;
        this.uniqueID = uniqueID;
        this.colors = colors;
        this.variantName = variantName;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextLong(deliveryID);
        writer.putNextInt(uniqueID);
        ColorMenuPacketCodec.writeColors(writer, colors);
        writer.putNextStringLong(variantName);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
        MobRecolorClientCache.applyPush(this.uniqueID, this.colors, this.variantName);
        client.network.sendPacket(new PacketColorMenuDeliveryAck(this.deliveryID));
    }
}
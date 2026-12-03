package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.ColorMenuMobSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuMobRecolorRequest extends Packet {

    public final int uniqueID;

    public PacketColorMenuMobRecolorRequest(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.uniqueID = reader.getNextInt();
    }

    public PacketColorMenuMobRecolorRequest(int uniqueID) {
        this.uniqueID = uniqueID;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextInt(uniqueID);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuMobSyncManager.onRecolorRequest(client, this.uniqueID);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.ColorMenuSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuInitialSyncRequest extends Packet {

    public PacketColorMenuInitialSyncRequest(byte[] data) {
        super(data);
    }

    public PacketColorMenuInitialSyncRequest() {
        new PacketWriter(this);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuSyncManager.sendInitialSync(server, client);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
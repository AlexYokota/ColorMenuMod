package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.ColorMenuSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuVariantAssignRemove extends Packet {

    public final String pieceAddress;

    public PacketColorMenuVariantAssignRemove(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.pieceAddress = reader.getNextStringLong();
    }

    public PacketColorMenuVariantAssignRemove(String pieceAddress) {
        this.pieceAddress = pieceAddress;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextStringLong(pieceAddress);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuSyncManager.onVariantAssignRemove(server, client, this.pieceAddress);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
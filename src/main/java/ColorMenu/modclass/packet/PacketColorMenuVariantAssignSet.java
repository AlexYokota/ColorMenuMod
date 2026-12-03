package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.ColorMenuSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuVariantAssignSet extends Packet {

    public final String pieceAddress;
    public final String variantName;

    public PacketColorMenuVariantAssignSet(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.pieceAddress = reader.getNextStringLong();
        this.variantName = reader.getNextStringLong();
    }

    public PacketColorMenuVariantAssignSet(String pieceAddress, String variantName) {
        this.pieceAddress = pieceAddress;
        this.variantName = variantName;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextStringLong(pieceAddress);
        writer.putNextStringLong(variantName);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuSyncManager.onVariantAssignSet(server, client, this.pieceAddress, this.variantName);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
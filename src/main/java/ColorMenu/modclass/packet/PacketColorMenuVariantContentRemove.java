package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.RegionVariantSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuVariantContentRemove extends Packet {

    public final String variantName;

    public PacketColorMenuVariantContentRemove(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.variantName = reader.getNextStringLong();
    }

    public PacketColorMenuVariantContentRemove(String variantName) {
        this.variantName = variantName;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextStringLong(variantName);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        RegionVariantSyncManager.onRemove(server, client, this.variantName);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
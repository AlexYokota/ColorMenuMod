package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.RegionVariantSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuVariantContentUpload extends Packet {

    public final String variantName;
    public final String ownerAddress;
    public final byte[] pngBytes;

    public PacketColorMenuVariantContentUpload(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.variantName = reader.getNextStringLong();
        this.ownerAddress = reader.getNextStringLong();
        int length = reader.getNextInt();
        this.pngBytes = reader.getNextBytes(length);
    }

    public PacketColorMenuVariantContentUpload(String variantName, String ownerAddress, byte[] pngBytes) {
        this.variantName = variantName;
        this.ownerAddress = ownerAddress;
        this.pngBytes = pngBytes;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextStringLong(variantName);
        writer.putNextStringLong(ownerAddress);
        writer.putNextInt(pngBytes.length);
        writer.putNextBytes(pngBytes);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        RegionVariantSyncManager.onUpload(server, client, this.variantName, this.ownerAddress, this.pngBytes);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
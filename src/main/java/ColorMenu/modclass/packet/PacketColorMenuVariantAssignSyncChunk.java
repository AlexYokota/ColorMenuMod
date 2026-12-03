package ColorMenu.modclass.packet;

import java.util.ArrayList;
import java.util.List;
import ColorMenu.modclass.color.PieceVariantAssignmentStore;
import ColorMenu.modclass.color.PixelPieceKey;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuVariantAssignSyncChunk extends Packet {

    public final long deliveryID;
    public final List<String> pieceAddresses;
    public final List<String> variantNames;

    public PacketColorMenuVariantAssignSyncChunk(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.deliveryID = reader.getNextLong();
        int count = reader.getNextShortUnsigned();
        this.pieceAddresses = new ArrayList<>(count);
        this.variantNames = new ArrayList<>(count);
        for (int i = 0; i < count; ++i) {
            this.pieceAddresses.add(reader.getNextStringLong());
            this.variantNames.add(reader.getNextStringLong());
        }
    }

    public PacketColorMenuVariantAssignSyncChunk(long deliveryID, List<String> pieceAddresses, List<String> variantNames) {
        this.deliveryID = deliveryID;
        this.pieceAddresses = pieceAddresses;
        this.variantNames = variantNames;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextLong(deliveryID);
        writer.putNextShortUnsigned(pieceAddresses.size());
        for (int i = 0; i < pieceAddresses.size(); ++i) {
            writer.putNextStringLong(pieceAddresses.get(i));
            writer.putNextStringLong(variantNames.get(i));
        }
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
        for (int i = 0; i < this.pieceAddresses.size(); ++i) {
            PixelPieceKey key = PixelPieceKey.fromAddressString(this.pieceAddresses.get(i));
            if (key == null) {
                continue;
            }
            String variantName = this.variantNames.get(i);
            if (variantName.isEmpty()) {
                PieceVariantAssignmentStore.remove(key);
            } else {
                PieceVariantAssignmentStore.set(key, variantName);
            }
        }
        client.network.sendPacket(new PacketColorMenuDeliveryAck(this.deliveryID));
    }
}
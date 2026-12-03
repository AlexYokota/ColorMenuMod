package ColorMenu.modclass.packet;

import ColorMenu.modclass.color.PieceVariantAssignmentStore;
import ColorMenu.modclass.color.PixelPieceKey;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuVariantAssignPush extends Packet {

    public final long deliveryID;
    public final String pieceAddress;
    public final String variantName;

    public PacketColorMenuVariantAssignPush(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.deliveryID = reader.getNextLong();
        this.pieceAddress = reader.getNextStringLong();
        this.variantName = reader.getNextStringLong();
    }

    public PacketColorMenuVariantAssignPush(long deliveryID, String pieceAddress, String variantName) {
        this.deliveryID = deliveryID;
        this.pieceAddress = pieceAddress;
        this.variantName = variantName;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextLong(deliveryID);
        writer.putNextStringLong(pieceAddress);
        writer.putNextStringLong(variantName);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
        PixelPieceKey key = PixelPieceKey.fromAddressString(this.pieceAddress);
        if (key != null) {
            if (this.variantName.isEmpty()) {
                PieceVariantAssignmentStore.remove(key);
            } else {
                PieceVariantAssignmentStore.set(key, this.variantName);
            }
        }
        client.network.sendPacket(new PacketColorMenuDeliveryAck(this.deliveryID));
    }
}
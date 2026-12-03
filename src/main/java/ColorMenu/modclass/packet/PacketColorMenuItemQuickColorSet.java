package ColorMenu.modclass.packet;

import java.awt.Color;
import ColorMenu.modclass.sync.ColorMenuItemSyncManager;
import ColorMenu.modclass.sync.ColorMenuPacketCodec;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuItemQuickColorSet extends Packet {

    public final int inventoryID;
    public final int slot;
    public final String role;
    public final Color[] colors;

    public PacketColorMenuItemQuickColorSet(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.inventoryID = reader.getNextShortUnsigned();
        this.slot = reader.getNextShortUnsigned();
        this.role = reader.getNextStringLong();
        this.colors = ColorMenuPacketCodec.readColors(reader);
    }

    public PacketColorMenuItemQuickColorSet(int inventoryID, int slot, String role, Color[] colors) {
        this.inventoryID = inventoryID;
        this.slot = slot;
        this.role = role;
        this.colors = colors;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextShortUnsigned(inventoryID);
        writer.putNextShortUnsigned(slot);
        writer.putNextStringLong(role);
        ColorMenuPacketCodec.writeColors(writer, colors);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuItemSyncManager.onQuickColorSet(client, this.inventoryID, this.slot, this.role, this.colors);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
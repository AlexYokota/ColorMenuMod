package ColorMenu.modclass.packet;

import ColorMenu.modclass.sync.ColorMenuItemSyncManager;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

public class PacketColorMenuItemRevert extends Packet {

    public final int inventoryID;
    public final int slot;
    public final String role;

    public PacketColorMenuItemRevert(byte[] data) {
        super(data);
        PacketReader reader = new PacketReader(this);
        this.inventoryID = reader.getNextShortUnsigned();
        this.slot = reader.getNextShortUnsigned();
        this.role = reader.getNextStringLong();
    }

    public PacketColorMenuItemRevert(int inventoryID, int slot, String role) {
        this.inventoryID = inventoryID;
        this.slot = slot;
        this.role = role;
        PacketWriter writer = new PacketWriter(this);
        writer.putNextShortUnsigned(inventoryID);
        writer.putNextShortUnsigned(slot);
        writer.putNextStringLong(role);
    }

    @Override
    public void processServer(NetworkPacket packet, Server server, ServerClient client) {
        ColorMenuItemSyncManager.onRevert(client, this.inventoryID, this.slot, this.role);
    }

    @Override
    public void processClient(NetworkPacket packet, Client client) {
    }
}
package com.kragnoth.hallmarked.network;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.gamble.Parcel;
import com.kragnoth.hallmarked.gamble.ParcelSale;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> client: the Mountebank's parcels and how they are sold, for the JEI pages. Optional, like {@link SyncAltarPayload}. */
public record SyncParcelsPayload(List<String> parcels, List<ParcelSale> sales) implements CustomPacketPayload {
    public static final Type<SyncParcelsPayload> TYPE = new Type<>(Hallmarked.id("sync_parcels"));
    public static final StreamCodec<FriendlyByteBuf, SyncParcelsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(1 << 20).apply(ByteBufCodecs.list()), SyncParcelsPayload::parcels,
            ByteBufCodecs.fromCodec(ParcelSale.CODEC.listOf()), SyncParcelsPayload::sales, SyncParcelsPayload::new);

    public static SyncParcelsPayload snapshot(MinecraftServer server) {
        ParcelSale.known = ParcelSale.read(server);
        return new SyncParcelsPayload(Parcel.STORE.toWire(), ParcelSale.known);
    }

    @Override
    public Type<SyncParcelsPayload> type() {
        return TYPE;
    }

    public static void handle(SyncParcelsPayload msg, IPayloadContext ctx) {
        // Singleplayer/LAN host: same store as the server, already loaded (see SyncQualitiesPayload).
        if (net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer() != null) return;
        ctx.enqueueWork(() -> {
            Parcel.STORE.fromWire(msg.parcels());
            ParcelSale.known = msg.sales();
        });
    }
}

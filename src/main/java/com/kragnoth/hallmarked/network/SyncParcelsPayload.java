package com.kragnoth.hallmarked.network;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.gamble.Parcel;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> client: the Mountebank's parcels, for the JEI pages. Optional, like {@link SyncAltarPayload}. */
public record SyncParcelsPayload(List<String> parcels) implements CustomPacketPayload {
    public static final Type<SyncParcelsPayload> TYPE = new Type<>(Hallmarked.id("sync_parcels"));
    public static final StreamCodec<FriendlyByteBuf, SyncParcelsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(1 << 20).apply(ByteBufCodecs.list()), SyncParcelsPayload::parcels, SyncParcelsPayload::new);

    public static SyncParcelsPayload snapshot() {
        return new SyncParcelsPayload(Parcel.STORE.toWire());
    }

    @Override
    public Type<SyncParcelsPayload> type() {
        return TYPE;
    }

    public static void handle(SyncParcelsPayload msg, IPayloadContext ctx) {
        // Singleplayer/LAN host: same store as the server, already loaded (see SyncQualitiesPayload).
        if (net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer() != null) return;
        ctx.enqueueWork(() -> Parcel.STORE.fromWire(msg.parcels()));
    }
}

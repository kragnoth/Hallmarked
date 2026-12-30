package com.kragnoth.hallmarked.network;

import com.kragnoth.hallmarked.Hallmarked;
import com.kragnoth.hallmarked.tempering.Tempering;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server -> client: the Ashen Altar's offerings and outcomes, for the tooltip and the JEI page. Optional and apart from
 * {@link SyncQualitiesPayload}, so older clients and servers can still connect to newer ones.
 */
public record SyncAltarPayload(List<String> offerings, List<String> outcomes) implements CustomPacketPayload {
    public static final Type<SyncAltarPayload> TYPE = new Type<>(Hallmarked.id("sync_altar"));
    private static final StreamCodec<io.netty.buffer.ByteBuf, List<String>> STRINGS =
            ByteBufCodecs.stringUtf8(1 << 20).apply(ByteBufCodecs.list());
    public static final StreamCodec<FriendlyByteBuf, SyncAltarPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                STRINGS.encode(buf, p.offerings());
                STRINGS.encode(buf, p.outcomes());
            },
            buf -> new SyncAltarPayload(STRINGS.decode(buf), STRINGS.decode(buf)));

    public static SyncAltarPayload snapshot() {
        return new SyncAltarPayload(Tempering.OFFERINGS.toWire(), Tempering.OUTCOMES.toWire());
    }

    @Override
    public Type<SyncAltarPayload> type() {
        return TYPE;
    }

    public static void handle(SyncAltarPayload msg, IPayloadContext ctx) {
        // Singleplayer/LAN host: same stores as the server, already loaded (see SyncQualitiesPayload).
        if (net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer() != null) return;
        ctx.enqueueWork(() -> {
            Tempering.OFFERINGS.fromWire(msg.offerings());
            Tempering.OUTCOMES.fromWire(msg.outcomes());
        });
    }
}

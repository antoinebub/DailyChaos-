package fr.dailychaos;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record WheelPayload(String prizes, int selected, int durationTicks) implements CustomPacketPayload {
    public static final Type<WheelPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("dailychaos", "wheel"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WheelPayload> CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, WheelPayload::prizes,
        ByteBufCodecs.VAR_INT, WheelPayload::selected,
        ByteBufCodecs.VAR_INT, WheelPayload::durationTicks,
        WheelPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

package net.aaron.justpowers.network;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.data.PowerData;
import net.aaron.justpowers.power.Power;
import net.aaron.justpowers.skill.CastTimeline;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class PowerNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(JustPowers.ID, "powers"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static final Map<Connection, Long> LAST_REQUEST = new WeakHashMap<>();
    // The physical client installs this callback during client setup.
    public static Consumer<CompoundTag> receiveState;
    public static Consumer<Effect> receiveEffect;

    public record Select(ResourceLocation id) {}
    public record Cast(ResourceLocation power, ResourceLocation skill) {}
    private record State(CompoundTag data) {}

    public static void register() {
        CHANNEL.messageBuilder(Effect.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Effect::write).decoder(Effect::read)
                .consumerMainThread((msg, ctx) -> {
                    if (receiveEffect != null) receiveEffect.accept(msg);
                }).add();
        CHANNEL.messageBuilder(Cast.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((msg, buf) -> buf.writeResourceLocation(msg.power()).writeResourceLocation(msg.skill()))
                .decoder(buf -> new Cast(readId(buf), readId(buf)))
                .consumerNetworkThread((Cast msg, Supplier<NetworkEvent.Context> ctx) -> {
                    request(ctx.get(), player -> {
                        PowerData data = PowerData.of(player);
                        Power power = data.power();
                        if (power != null && power.id().equals(msg.power()) && data.activate(player, msg.skill()))
                            sync(player);
                    });
                }).add();
        CHANNEL.messageBuilder(Select.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((msg, buf) -> buf.writeResourceLocation(msg.id()))
                .decoder(buf -> new Select(readId(buf)))
                .consumerNetworkThread((Select msg, Supplier<NetworkEvent.Context> ctx) -> {
                    request(ctx.get(), player -> JustPowers.POWERS.find(msg.id()).ifPresent(power -> equip(player, power)));
                }).add();
        CHANNEL.messageBuilder(State.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buf) -> buf.writeNbt(msg.data()))
                .decoder(buf -> new State(buf.readNbt()))
                .consumerMainThread((msg, ctx) -> receiveState.accept(msg.data())).add();
    }

    private static ResourceLocation readId(FriendlyByteBuf buf) {
        return ResourceLocation.parse(buf.readUtf(256));
    }

    // Limit before enqueuing work. Only the sending connection can act and only on its own player.
    private static void request(NetworkEvent.Context ctx, Consumer<ServerPlayer> action) {
        ctx.setPacketHandled(true);
        Connection connection = ctx.getNetworkManager();
        synchronized (LAST_REQUEST) {
            long now = System.nanoTime();
            Long last = LAST_REQUEST.get(connection);
            if (last != null && now - last < 50_000_000L) return;
            LAST_REQUEST.put(connection, now);
        }
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null && connection.isConnected() && player.isAlive() && !player.isSpectator()
                    && player.containerMenu == player.inventoryMenu) action.accept(player);
        });
    }

    public static void equip(ServerPlayer player, Power power) {
        PowerData data = PowerData.of(player);
        if (data.power() != power) CastTimeline.cancel(player);
        data.equip(power);
        sync(player);
    }

    public static void sync(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new State(PowerData.of(player).snapshot(player.serverLevel().getGameTime())));
    }
}

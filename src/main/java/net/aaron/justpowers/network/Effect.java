package net.aaron.justpowers.network;

import java.util.UUID;
import net.aaron.justpowers.JustPowers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

/** Server-authored visual cue. All geometry and animation remain on the client. */
public record Effect(ResourceLocation id, UUID owner, Vec3 origin, Vec3 direction, float radius, int ticks) {
    public static void emit(ServerPlayer player, ResourceLocation id, Vec3 at, Vec3 dir, double radius, int ticks) {
        var cue = new Effect(id, player.getUUID(), at, dir, (float)radius, ticks);
        for (ServerPlayer viewer : player.serverLevel().players()) {
            if (viewer == player || viewer.distanceToSqr(at) < 112*112)
                PowerNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), cue);
        }
    }

    public static void clear(ServerPlayer player) {
        PowerNetwork.CHANNEL.send(PacketDistributor.ALL.noArg(), new Effect(
                ResourceLocation.fromNamespaceAndPath(JustPowers.ID, "clear"), player.getUUID(),
                Vec3.ZERO, Vec3.ZERO, 0, 0));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(id).writeUUID(owner);
        buf.writeDouble(origin.x).writeDouble(origin.y).writeDouble(origin.z);
        buf.writeFloat((float)direction.x).writeFloat((float)direction.y).writeFloat((float)direction.z);
        buf.writeFloat(radius);
        buf.writeVarInt(ticks);
    }

    public static Effect read(FriendlyByteBuf buf) {
        return new Effect(buf.readResourceLocation(), buf.readUUID(),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
                new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readFloat(), buf.readVarInt());
    }
}

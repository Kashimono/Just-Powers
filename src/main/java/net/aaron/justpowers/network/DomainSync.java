package net.aaron.justpowers.network;

import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Each update can also initialize a newly arrived observer. A zero duration cancels this session. */
public record DomainSync(UUID session, UUID caster, ResourceLocation dimension, Vec3 center, float yaw,
                         int radius, int level, long duration, long elapsed, long firstHit,
                         int transitMillis, float intensity) {
    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(session).writeUUID(caster).writeResourceLocation(dimension);
        buf.writeDouble(center.x).writeDouble(center.y).writeDouble(center.z);
        buf.writeFloat(yaw);
        buf.writeVarInt(radius).writeVarInt(level);
        buf.writeLong(duration).writeLong(elapsed).writeLong(firstHit);
        buf.writeVarInt(transitMillis).writeFloat(intensity);
    }

    public static DomainSync read(FriendlyByteBuf buf) {
        return new DomainSync(buf.readUUID(),buf.readUUID(),buf.readResourceLocation(),
                new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble()),buf.readFloat(),
                buf.readVarInt(),buf.readVarInt(),buf.readLong(),buf.readLong(),buf.readLong(),
                buf.readVarInt(),buf.readFloat());
    }
}

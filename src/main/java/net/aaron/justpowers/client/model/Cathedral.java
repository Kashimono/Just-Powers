package net.aaron.justpowers.client.model;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.aaron.justpowers.JustPowers;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.GeckoLibCache;

/** Static GeckoLib cubes with emissive material colors, animated as a single rising facade. */
public final class Cathedral {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            JustPowers.ID,"geo/cathedral.geo.json");

    public static void draw(BufferBuilder buffer, Matrix4f pose, Vec3 center, Vec3 forward,
                            float age, float radius, float alpha) {
        var model = GeckoLibCache.getBakedModels().get(MODEL);
        if (model==null) return;
        float scale = Math.min(1,radius/22);
        Vec3 base = center.subtract(forward.scale(radius*0.46));
        float lift = Math.min(1,age/40);
        Matrix4f local = new Matrix4f(pose).translate((float)base.x,(float)base.y,(float)base.z)
                .rotateY((float)Math.atan2(forward.x,forward.z)).scale(scale,scale*lift,scale);
        for (var bone : model.topLevelBones()) {
            int rgb = switch (bone.getName()) {
                case "stone" -> 0x672337;
                case "copper" -> 0xff7354;
                case "glass" -> 0xeb1037;
                case "embers" -> 0xffe4a8;
                default -> 0x1c091b;
            };
            int opacity = (int)(alpha*(bone.getName().equals("glass") ? 185+55*Math.sin(age*0.16) : 220));
            for (var cube : bone.getCubes()) {
                for (var quad : cube.quads()) {
                    if (quad==null) continue;
                    for (var v : quad.vertices()) {
                        var p = v.position();
                        buffer.vertex(local,p.x(),p.y(),p.z()).color(rgb | opacity<<24).endVertex();
                    }
                }
            }
        }
    }
}

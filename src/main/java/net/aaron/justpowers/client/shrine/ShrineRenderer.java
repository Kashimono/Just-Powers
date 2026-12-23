package net.aaron.justpowers.client.shrine;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.model.Cathedral;
import net.aaron.justpowers.config.EffectConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/** One translucent batch per frame. All positions are relative to the camera before float conversion. */
@Mod.EventBusSubscriber(modid = JustPowers.ID, value = Dist.CLIENT)
public final class ShrineRenderer {
    private static final double TAU = Math.PI*2;
    private static final Vec3 UP = new Vec3(0,1,0);
    private final BufferBuilder buffer = Tesselator.getInstance().getBuilder();
    private final Matrix4f pose;
    private final Vec3 camera;
    private final boolean reduced = EffectConfig.REDUCED.get();
    private float fade;

    private ShrineRenderer(RenderLevelStageEvent event) {
        pose = event.getPoseStack().last().pose();
        camera = event.getCamera().getPosition();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || ShrineEffects.ACTIVE.isEmpty()
                || EffectConfig.INTENSITY.get()==0) return;
        new ShrineRenderer(event).draw(event.getPartialTick());
    }

    private void draw(float partial) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1,1,1,1);
        buffer.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        try {
            for (var cue : ShrineEffects.ACTIVE) {
                if (camera.distanceToSqr(cue.effect.origin()) <= (reduced ? 64*64 : 112*112)) {
                    renderCue(cue,partial);
                }
            }
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private void renderCue(ShrineEffects.Cue cue, float partial) {
        var e = cue.effect;
        Vec3 at = e.origin().subtract(camera);
        Vec3 dir = e.direction();
        float t = cue.age+partial;
        float progress = Math.min(1,t/e.ticks());
        fade = EffectConfig.INTENSITY.get().floatValue()*Math.max(0, Math.min(1,
                (e.ticks()-t)/Math.min(16,e.ticks()*0.6F)));
        switch (cue.name) {
            case "wave" -> slash(at.add(dir.scale(Math.min(1,t))),dir,1.65,0.17,0xff1f40);
            case "edge" -> {
                slash(at,dir,1.7,0.76,0xff3355);
                slash(at,dir,1.7,-0.76,0xff3355);
            }
            case "slice" -> {
                Vec3 right = side(dir);
                Vec3 point = at.add(dir.scale(e.radius()*(0.17+progress*0.55)))
                        .add(right.scale(1.6*Math.sin(cue.angle*4)));
                slash(point,dir,e.radius()*0.31,cue.angle,0xc71b42);
            }
            case "impact" -> slash(at,dir,0.4+progress*0.45,cue.angle,0xff7049);
            case "lance" -> {
                var owner = Minecraft.getInstance().level.getPlayerByUUID(e.owner());
                if (owner==null) return;
                Vec3 aim = owner.getViewVector(partial);
                Vec3 hand = owner.getEyePosition(partial).subtract(camera).add(aim.scale(1.4))
                        .add(side(aim).scale(0.4)).add(0,-0.34,0);
                ring(hand,0.11+progress*0.32,0.08,0xff882d,t*0.2,false);
                slash(hand,aim,0.16+0.28*progress,t*0.21,0xff7c16);
            }
            case "bolt" -> {
                Vec3 head = at.add(dir.scale(Math.min(t,1)));
                slash(head,dir,0.49,t*0.39,0xff7800);
                Vec3 wing = side(dir).scale(0.24);
                quad(head.add(wing),head.subtract(wing),at.subtract(wing.scale(0.2)),at.add(wing.scale(0.2)),0xff8719,218);
                quad(head.add(UP.scale(0.22)),head.subtract(UP.scale(0.22)),at,at,0xffdb59,235);
            }
            case "blast" -> {
                ring(at,e.radius()*Math.sqrt(progress),0.5*(1-progress),0xff7b18,0,false);
                for (int i=0;i<6;i++) slash(at,new Vec3(Math.sin(i),0,Math.cos(i)),
                        e.radius()*progress, i+t*0.1,0xff8b1c);
            }
            case "field", "cathedral" -> arena(cue,at,dir,t);
        }
    }

    private void arena(ShrineEffects.Cue cue, Vec3 at, Vec3 dir, float t) {
        boolean cathedral = cue.name.equals("cathedral");
        float radius = cue.effect.radius();
        float opening = Math.min(1,t/(cathedral?40:9));
        double r = radius*(1-Math.pow(1-opening,3));
        Vec3 floor = at.add(0,0.06,0);
        if (cathedral) {
            Cathedral.draw(buffer,pose,at,dir,t,radius,fade*opening);
            ring(floor,r,0.21,0xe21b3b,t*0.01,true);
            ring(floor.add(0,1.1+0.16*Math.sin(t*0.08),0),r,0.1,0xf53b56,-t*0.012,false);
        }
        ring(floor,r,0.18,0xe51035,t*0.015,false);
        ring(floor,r*0.92,0.07,0xff6547,-t*0.01,false);
        ring(floor,r*0.35,0.08,0xff3451,t*0.02,false);
        int count = reduced ? 10 : cathedral ? 42 : 22;
        for (int i=0;i<count;i++) {
            double a = i*TAU/count + t*0.004;
            Vec3 radial = radial(a);
            Vec3 point = floor.add(radial.scale(r*(0.35+0.55*Math.abs(Math.cos(39*i)))));
            Vec3 base = floor.add(radial.scale(r));
            Vec3 inset = floor.add(radial.scale(r*0.85));
            Vec3 w = radial(a+Math.PI/2).scale(0.085);
            quad(inset.subtract(w),inset.add(w),base.add(w),base.subtract(w),0xff5b4c,175);
            double h = (cathedral ? 1.7 : 0.55) + Math.sin(t*0.09+i)*0.32;
            Vec3 shard = point.add(0,h,0);
            quad(shard.add(UP.scale(0.24)),shard.add(w),shard.subtract(UP.scale(0.18)),shard.subtract(w),0xa62b46,207);
            if ((cue.age+i*7)%24<4 && opening>=1)
                slash(shard,radial,cathedral ? 3.2 : 1.45,i+t*0.04,0xff1237);
        }
    }

    private static Vec3 radial(double angle) {
        return new Vec3(Math.sin(angle),0,Math.cos(angle));
    }

    private void ring(Vec3 center, double r, double width, int color, double phase, boolean wall) {
        int segments = reduced ? 32 : 96;
        for (int i=0;i<segments;i++) {
            double angle = phase+i*TAU/segments;
            Vec3 a = radial(angle), b = radial(angle+TAU/segments);
            Vec3 p = center.add(a.scale(r)), q = center.add(b.scale(r));
            if (wall) {
                double height = 2.4+0.9*Math.sin(9*angle+phase*10);
                quad(p,q,q.add(0,height,0),p.add(0,height,0),color,42);
            } else {
                quad(p,q,q.subtract(b.scale(width)),p.subtract(a.scale(width)),color,205);
            }
        }
    }

    private static Vec3 side(Vec3 direction) {
        Vec3 right = direction.cross(UP);
        return right.lengthSqr()<0.001 ? new Vec3(1,0,0) : right.normalize();
    }

    private void slash(Vec3 center, Vec3 dir, double size, double angle, int rgb) {
        Vec3 forward = dir.normalize(), right = side(forward);
        Vec3 up = right.cross(forward);
        Vec3 axis = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
        Vec3 normal = up.scale(Math.cos(angle)).subtract(right.scale(Math.sin(angle)));
        int steps = reduced ? 6 : 14;
        Vec3 last = null;
        double prev = 0;
        for (int i=0;i<=steps;i++) {
            double f = i*2D/steps-1;
            Vec3 p = center.add(axis.scale(size*f)).subtract(forward.scale(f*f*size*0.37));
            double w = (1-f*f)*Math.min(0.23,size*0.11);
            if (last!=null) {
                quad(last.subtract(normal.scale(prev)),p.subtract(normal.scale(w)),p.add(normal.scale(w)),
                        last.add(normal.scale(prev)),rgb,166);
                quad(last,p,p.add(normal.scale(w*0.32)),last.add(normal.scale(prev*0.32)),0xffefcb,245);
            }
            last = p;
            prev = w;
        }
    }

    private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, int alpha) {
        int argb = color | ((int)(alpha*fade)<<24);
        vertex(a,argb); vertex(b,argb); vertex(c,argb); vertex(d,argb);
    }

    private void vertex(Vec3 v, int color) {
        buffer.vertex(pose,(float)v.x,(float)v.y,(float)v.z).color(color).endVertex();
    }
}

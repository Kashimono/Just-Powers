package net.aaron.justpowers.client.shrine;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.model.MalevolentShrine;
import net.aaron.justpowers.power.shrine.DomainTime;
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
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || (ShrineEffects.ACTIVE.isEmpty() && DomainClient.scenes().isEmpty())
                || EffectConfig.INTENSITY.get()==0) return;
        new ShrineRenderer(event).draw(event.getPartialTick());
    }

    private void draw(float partial) {
        for (var scene:DomainClient.scenes()) {
            if (scene.structure.distanceToSqr(camera)<224*224)
                MalevolentShrine.draw(pose,scene.structure.subtract(camera),scene.forward,
                        scene.seconds(),scene.length(),scene.state.intensity());
        }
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
            for (var scene:DomainClient.scenes()) domain(scene);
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
            case "arc", "dismantle_hit" -> {
                if (cue.renderedFrames>=4) return;
                int frame=cue.renderedFrames++;
                Vec3 point=at;
                double span=e.radius();
                if (cue.name.equals("arc") && frame<2) {
                    var owner=Minecraft.getInstance().level.getPlayerByUUID(e.owner());
                    double progressToTarget=frame==0 ? 0.28 : 0.73;
                    if (owner!=null) point=owner.getEyePosition(partial).subtract(camera).lerp(at,progressToTarget);
                    span*=progressToTarget;
                }
                needle(point,dir,span,new DomainSlash(0,frame,4),0.01);
            }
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
            case "domain_hit" -> {
                int slot=cue.angle>1.57F ? 1 : 0;
                if (cue.renderedFrames>=3+slot) return;
                var strike=DomainSlash.sample(Float.floatToIntBits(cue.angle),slot,cue.renderedFrames++);
                Vec3 axis=side(at.normalize()).scale(Math.cos(cue.angle)).add(UP.scale(Math.sin(cue.angle)));
                needle(at,axis,0.8+strike.length(4)*0.35,strike);
            }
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
            case "field" -> arena(cue,at,dir,t);
        }
    }

    private void arena(ShrineEffects.Cue cue, Vec3 at, Vec3 dir, float t) {
        float radius = cue.effect.radius();
        float opening = Math.min(1,t/9);
        double r = radius*(1-Math.pow(1-opening,3));
        Vec3 floor = at.add(0,0.06,0);
        ring(floor,r,0.18,0xe51035,t*0.015,false);
        ring(floor,r*0.92,0.07,0xff6547,-t*0.01,false);
        ring(floor,r*0.35,0.08,0xff3451,t*0.02,false);
        int count = reduced ? 10 : 22;
        for (int i=0;i<count;i++) {
            double a = i*TAU/count + t*0.004;
            Vec3 radial = radial(a);
            Vec3 point = floor.add(radial.scale(r*(0.35+0.55*Math.abs(Math.cos(39*i)))));
            Vec3 base = floor.add(radial.scale(r));
            Vec3 inset = floor.add(radial.scale(r*0.85));
            Vec3 w = radial(a+Math.PI/2).scale(0.085);
            quad(inset.subtract(w),inset.add(w),base.add(w),base.subtract(w),0xff5b4c,175);
            double h = 0.55 + Math.sin(t*0.09+i)*0.32;
            Vec3 shard = point.add(0,h,0);
            quad(shard.add(UP.scale(0.24)),shard.add(w),shard.subtract(UP.scale(0.18)),shard.subtract(w),0xa62b46,207);
            if ((cue.age+i*7)%24<4 && opening>=1)
                slash(shard,radial,1.45,i+t*0.04,0xff1237);
        }
    }

    private void domain(DomainClient.Scene scene) {
        long age=scene.age(), length=scene.state.duration();
        if (age>=length) return;
        double t=age/1e9;
        Vec3 base=scene.state.center().subtract(camera).add(0,0.08,0);
        double radius=scene.state.radius();
        fade=scene.state.intensity()*EffectConfig.INTENSITY.get().floatValue();
        if (age<DomainTime.FIRST) {
            // Pressure only. No cutting trajectories during the reveal.
            float pressure=DomainTime.ramp(t,0,8);
            for (int j=0;j<3;j++) {
                double wave=(Math.min(t,9.5)*0.57+j/3D)%1;
                ring(base.add(0,wave*0.36,0),wave*(1.4+pressure*4),0.056,0xb41129,0,false);
            }
            ring(base,Math.max(0.1,radius*DomainTime.ramp(t,7,10)),0.1,0xff2020,t*0.08,false);
            return;
        }
        double since=t-10;
        double finish=t-scene.length()+2;
        double shock=finish>=0 ? finish : since;
        if (shock<1.4) {
            ring(base.add(0,0.8,0),radius*Math.sqrt(shock/1.4),0.4,0xffc2aa,0,true);
            ring(base,radius*Math.sqrt(shock/1.4),0.85,0xffede3,0,false);
        }
        ring(base,radius,0.24,0xe51a2a,t*0.014,true);
        ring(base,radius*0.99,0.16,0xff2020,t*0.014,false);
        boolean heavy=DomainTime.heavy(age,length);
        int count=(int)((reduced ? (heavy ? 74 : 32) : heavy ? 360 : 128)*fade);
        if (count>0) scene.firstDraw(age);
        long frame=scene.nextSlashFrame(age);
        long seed=scene.state.session().getLeastSignificantBits();
        // Retain a close layer of strokes at large radii without scaling the mesh by area.
        Vec3 focus=new Vec3(8*Math.rint(-base.x/8),0,8*Math.rint(-base.z/8));
        if (focus.lengthSqr()>radius*radius) focus=focus.normalize().scale(radius);
        for (int i=0;i<count;i++) {
            DomainSlash slash=DomainSlash.sample(seed,i,frame);
            long bits=slash.bits();
            boolean near=radius>32 && i%3==0;
            double a=(bits&65535)*TAU/65536;
            double r=(near ? 28 : radius)*Math.sqrt((bits>>>16&65535)/65536.0);
            double h=(bits>>>32&255)/255D*Math.min(radius,near ? 7 : 16);
            Vec3 offset=(near ? focus : Vec3.ZERO).add(r*Math.sin(a),h,r*Math.cos(a));
            if (offset.lengthSqr()>radius*radius) continue;
            Vec3 point=base.add(offset);
            double tilt=(bits>>>40&255)*TAU/256;
            double slope=((bits>>>61&3)-1.5)*0.45;
            Vec3 axis=radial(tilt).add(0,slope,0).normalize();
            double span=slash.length(near ? 18 : radius)/2;
            needle(point,axis,span,slash);
        }
    }

    private void needle(Vec3 point, Vec3 axis, double span, DomainSlash slash) {
        needle(point,axis,span,slash,1.5);
    }

    private void needle(Vec3 point, Vec3 axis, double span, DomainSlash slash, double minDistanceSqr) {
        // Face the narrow edge toward the camera so it stays legible at a distance.
        Vec3 normal=axis.cross(point);
        if (normal.lengthSqr()<minDistanceSqr) return;
        Vec3 tail=point.add(axis.scale(span*slash.tail()));
        Vec3 tip=point.add(axis.scale(span*slash.tip()));
        Vec3 mid=tail.lerp(tip,0.5);
        double halfWidth=Math.max(0.008,Math.min(0.085,mid.length()*0.0013));
        Vec3 width=normal.normalize().scale(halfWidth);
        Vec3 seam=mid.add(width.scale(0.42));
        quad(tail,mid.subtract(width),tip,seam,slash.color(),slash.opacity());
        quad(mid.add(width),tip,seam,tail,slash.edge(),slash.opacity());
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

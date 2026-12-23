package net.aaron.justpowers.client.shrine;

import java.lang.reflect.Method;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.config.EffectConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import static net.aaron.justpowers.power.shrine.DomainTime.ramp;

@Mod.EventBusSubscriber(modid=JustPowers.ID,value=Dist.CLIENT)
public final class DomainCamera {
    private static CameraType original;
    private static Method move;
    private static boolean unsupported;
    private static final Minecraft MC=Minecraft.getInstance();

    static boolean controlling() { return original!=null; }

    static void update(DomainClient.Scene scene) {
        if (!scene.local || scene.seconds()>=10 || !EffectConfig.CAMERA.get() || unsupported
                || MC.player==null || !MC.player.isAlive() || MC.getCameraEntity()!=MC.player) {
            restore();
            return;
        }
        if (original==null) {
            try {
                // Forge exposes angles but not translation. Use its mapping-aware resolver.
                move=ObfuscationReflectionHelper.findMethod(Camera.class,"m_90581_",Vec3.class);
            } catch (RuntimeException ex) {
                unsupported=true;
                return;
            }
            original=MC.options.getCameraType();
        }
        if (MC.options.getCameraType()!=CameraType.THIRD_PERSON_FRONT)
            MC.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
    }

    static void restore() {
        if (original!=null) MC.options.setCameraType(original);
        original=null;
    }

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!controlling() || event.getEntity()!=MC.player) return;
        var input=event.getInput();
        input.forwardImpulse=input.leftImpulse=0;
        input.up=input.down=input.left=input.right=input.shiftKeyDown=input.jumping=false;
    }

    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (controlling()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void camera(ViewportEvent.ComputeCameraAngles event) {
        var s=DomainClient.current();
        if (s==null || !s.local || MC.player==null || MC.getCameraEntity()!=MC.player) return;
        double t=s.seconds();
        if (controlling() && t<10) {
            var camera=event.getCamera();
            Vec3 eye=MC.player.getEyePosition((float)event.getPartialTick());
            double orbit=-0.22+0.78*ramp(t,2,5)-0.56*ramp(t,5,8);
            double distance=5.4-2.4*ramp(t,0,2)+12*ramp(t,5,8);
            Vec3 forward=s.forward.yRot((float)orbit);
            Vec3 target=eye.add(forward.scale(distance)).add(0,0.4+1.1*ramp(t,5,8),0);
            Vec3 normal=original.isFirstPerson()?eye:original.isMirrored()?camera.getPosition():
                    eye.subtract(MC.player.getViewVector((float)event.getPartialTick()).scale(4));
            float focus=ramp(t,0,0.45)*(1-ramp(t,9.5,10));
            Vec3 position=normal.lerp(target,focus);
            if (position.distanceToSqr(eye)>0.01) {
                var block=MC.level.clip(new ClipContext(eye,position,ClipContext.Block.VISUAL,
                        ClipContext.Fluid.NONE,MC.player));
                if (block.getType()!=HitResult.Type.MISS)
                    position=block.getLocation().lerp(eye,0.08);
            }
            Vec3 view=eye.add(0,-0.24+6.7*ramp(t,5,8),0).subtract(target);
            float yaw=(float)Math.toDegrees(Math.atan2(-view.x,view.z));
            float pitch=(float)-Math.toDegrees(Math.atan2(view.y,view.horizontalDistance()));
            try {
                move.invoke(camera,position);
                event.setYaw(Mth.rotLerp(focus,MC.player.getYRot()+(original.isMirrored()?180:0),yaw));
                event.setPitch(Mth.lerp(focus,MC.player.getXRot()*(original.isMirrored()?-1:1),pitch));
            } catch (ReflectiveOperationException | RuntimeException failure) {
                unsupported=true;
                restore();
            }
        }
        double power=Math.max(envelope(t-10),envelope(t-s.length()+2))*s.influence()*EffectConfig.SHAKE.get();
        event.setRoll(event.getRoll()+(float)(Math.sin(t*78)*power*5));
        event.setPitch(event.getPitch()+(float)(Math.cos(t*91)*power*3));
    }

    private static double envelope(double t) { return t<0 ? 0 : 1-ramp(t,0,0.52); }

    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov e) {
        var s=DomainClient.current();
        if (s==null || !s.local || MC.getCameraEntity()!=MC.player || !e.usedConfiguredFov()) return;
        double t=s.seconds();
        double reveal=controlling() ? 1+0.15*ramp(t,4,8)*(1-ramp(t,9.5,10)) : 1;
        double pulse=EffectConfig.REDUCED.get()?0:Math.sin(t*3.1)*0.024*EffectConfig.SHAKE.get()
                *DomainClient.atmosphere()*(t>9.5 && t<10 ? 0 : 1);
        e.setFOV(e.getFOV()*(reveal+pulse));
    }
}

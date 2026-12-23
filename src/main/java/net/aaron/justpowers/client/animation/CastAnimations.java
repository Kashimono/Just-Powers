package net.aaron.justpowers.client.animation;

import com.mojang.math.Axis;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.shrine.ShrineEffects;
import net.aaron.justpowers.client.shrine.DomainClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Use Forge's vanilla arm-pose extension so skins, sleeves and armor stay on the player. */
@Mod.EventBusSubscriber(modid = JustPowers.ID, value = Dist.CLIENT)
public final class CastAnimations {
    private static HumanoidModel.ArmPose casting;

    public static void register() {
        casting = HumanoidModel.ArmPose.create("JUSTPOWERS_CAST", true, CastAnimations::transform);
    }

    private record Motion(float lift, float sweep, float spread) {}

    private static Motion sample(ShrineEffects.Cue cue, float partial) {
        float t = Math.min(1, (cue.age+partial)/cue.motionTicks);
        float ease = (float)Math.sin(Math.PI*t);
        return switch (cue.name) {
            case "lance" -> new Motion(1.6F*Math.min(1,t*4),-0.25F,0.5F-t);
            case "release" -> new Motion(1.7F*(1-t),0,0.25F);
            case "field" -> new Motion((1-t)*2.1F,0,ease*0.9F);
            case "barrage" -> new Motion(1.35F*ease,(float)Math.sin(t*8*Math.PI)*ease,0.3F);
            default -> new Motion(ease*1.55F,(float)Math.sin(t*2*Math.PI),0.12F);
        };
    }

    @SubscribeEvent
    public static void player(RenderPlayerEvent.Pre event) {
        var player=event.getEntity().getUUID();
        if (casting==null || (ShrineEffects.pose(player)==null && DomainClient.pose(player)<0)) return;
        var model = event.getRenderer().getModel();
        model.leftArmPose = casting;
        model.rightArmPose = casting;
    }

    private static void transform(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        Motion motion = motion(entity,Minecraft.getInstance().getFrameTime());
        if (motion==null) return;
        var limb = arm==HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        int sign = arm==HumanoidArm.RIGHT ? 1 : -1;
        limb.xRot = -motion.lift + entity.getXRot()*0.009F;
        limb.yRot = motion.sweep*sign;
        limb.zRot = motion.spread*sign;
    }

    private static Motion motion(LivingEntity player,float partial) {
        float t=DomainClient.pose(player.getUUID());
        if (t>=0) {
            float lift=net.aaron.justpowers.power.shrine.DomainTime.ramp(t,0,0.33);
            float open=net.aaron.justpowers.power.shrine.DomainTime.ramp(t,0.42,0.8);
            return new Motion(lift*(1.63F+0.64F*open),lift*(-0.34F+0.5F*open),lift*(-0.3F+1.15F*open));
        }
        var cue = ShrineEffects.pose(player.getUUID());
        return cue==null ? null : sample(cue,partial);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player==null || event.getHand()!=InteractionHand.MAIN_HAND) return;
        Motion motion = motion(player,event.getPartialTick());
        if (motion==null) return;
        var matrix = event.getPoseStack();
        int sign = player.getMainArm()==HumanoidArm.RIGHT ? 1 : -1;
        matrix.translate(-sign*motion.lift*0.065, motion.lift*0.09, motion.spread*0.06);
        matrix.mulPose(Axis.ZP.rotationDegrees(sign*motion.sweep*25));
        matrix.mulPose(Axis.XP.rotationDegrees(-motion.lift*7));
    }
}

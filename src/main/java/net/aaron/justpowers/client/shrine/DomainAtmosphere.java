package net.aaron.justpowers.client.shrine;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Locale;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.sound.DomainMusic;
import net.aaron.justpowers.config.EffectConfig;
import net.aaron.justpowers.power.shrine.DomainTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid=JustPowers.ID,value=Dist.CLIENT)
public final class DomainAtmosphere {
    private static final Minecraft MC=Minecraft.getInstance();

    @SubscribeEvent public static void tint(ViewportEvent.ComputeFogColor event) {
        float f=DomainClient.atmosphere();
        if (f==0 || event.getCamera().getFluidInCamera()!=FogType.NONE) return;
        event.setRed(Mth.lerp(f,event.getRed(),0.34F));
        event.setGreen(Mth.lerp(f,event.getGreen(),0.014F));
        event.setBlue(Mth.lerp(f,event.getBlue(),0.022F));
    }

    @SubscribeEvent public static void fog(ViewportEvent.RenderFog event) {
        float f=DomainClient.atmosphere();
        if (f==0 || event.getCamera().getFluidInCamera()!=FogType.NONE) return;
        float far=event.getFarPlaneDistance();
        if (far<70) return;
        event.setFarPlaneDistance(Mth.lerp(f,far,Math.min(far,112)));
        event.setNearPlaneDistance(Mth.lerp(f,event.getNearPlaneDistance(),32));
        event.setCanceled(true);
    }

    @SubscribeEvent public static void sky(RenderLevelStageEvent event) {
        float f=DomainClient.atmosphere();
        if (f==0 || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY ||
                event.getCamera().getFluidInCamera()!=FogType.NONE) return;
        var pose=event.getPoseStack().last().pose();
        var b=Tesselator.getInstance().getBuilder();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1,1,1,1);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        double t=System.nanoTime()/1e9;
        int steps=EffectConfig.REDUCED.get()?40:80;
        for (int i=0;i<steps;i++) {
            double a=i*Math.PI*2/steps, z=(i+1)*Math.PI*2/steps;
            int alpha=(int)(f*242)<<24;
            band(b,pose,a,z,45,-8,-8,45,13,13,alpha|0x650000,alpha|0x8b0000);
            band(b,pose,a,z,45,13,13,0,48,48,alpha|0x8b0000,alpha|0x100505);
            for (int j=0;j<4;j++) {
                double u=a+t*0.022*(j+1), v=z+t*0.022*(j+1);
                float base=4+j*6;
                float h1=(float)(base+Math.sin(u*7)*2+Math.cos(u*12)*1.4);
                float h2=(float)(base+Math.sin(v*7)*2+Math.cos(v*12)*1.4);
                band(b,pose,a,z,31,h1,h2,28,h1+2.8F,h2+2.8F,(int)(f*153)<<24|0x100505,0x00320000);
            }
        }
        BufferUploader.drawWithShader(b.end());
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void band(BufferBuilder b,Matrix4f pose,double a,double z,float r,float y1,float y2,
                             float out,float top1,float top2,int color,int top) {
        float x1=(float)Math.sin(a), z1=(float)Math.cos(a),x2=(float)Math.sin(z),z2=(float)Math.cos(z);
        b.vertex(pose,r*x1,y1,r*z1).color(color).endVertex();
        b.vertex(pose,r*x2,y2,r*z2).color(color).endVertex();
        b.vertex(pose,out*x2,top2,out*z2).color(top).endVertex();
        b.vertex(pose,out*x1,top1,out*z1).color(top).endVertex();
    }

    @SubscribeEvent public static void hide(RenderGuiOverlayEvent.Pre event) {
        if (DomainCamera.controlling()) event.setCanceled(true);
    }

    @SubscribeEvent public static void grade(RenderGuiEvent.Pre event) {
        float strength=DomainClient.atmosphere();
        if (strength<=0) return;
        GuiGraphics g=event.getGuiGraphics();
        int w=g.guiWidth(), h=g.guiHeight();
        g.fillGradient(0,0,w,h,(int)(strength*76)<<24|0x220000,(int)(strength*87)<<24|0x320000);
        var s=DomainClient.current();
        if (s==null || EffectConfig.REDUCED.get()) return;
        double t=s.seconds();
        double pulse=t>=s.length()-2 ? t-(s.length()-2) : t>=10 ? (t-10)%6 : 1;
        float flash=(1-DomainTime.ramp(pulse,0,0.18))*EffectConfig.FLASH.get().floatValue()*strength;
        if (flash>0) g.fill(0,0,w,h,(int)(flash*132)<<24|0xff684d);
    }

    @SubscribeEvent public static void titles(RenderGuiEvent.Post event) {
        var scene=DomainClient.current();
        if (scene==null || MC.options.hideGui) return;
        double t=scene.seconds();
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()/2;
        if (DomainCamera.controlling()) {
            int bars=(int)(g.guiHeight()*0.087*DomainTime.ramp(t,0,1)*(1-DomainTime.ramp(t,9.5,10)));
            g.fill(0,0,2*x+1,bars,0xee090406);
            g.fill(0,g.guiHeight()-bars,2*x+1,g.guiHeight(),0xee090406);
        }
        if (scene.local && t>=8 && t<10) {
            int alpha=(int)(255*DomainTime.ramp(t,8,8.3)*(1-DomainTime.ramp(t,9.55,10)));
            if (alpha>3) {
                int baseline=(int)(g.guiHeight()*0.68);
                g.fillGradient(x-140,baseline-8,x+140,baseline+32,0x00100405,(alpha/2)<<24|0x100405);
                g.drawCenteredString(MC.font,Component.translatable("domain.justpowers.title"),
                        x,baseline,(alpha<<24)|0xff6b68);
                g.pose().pushPose();
                g.pose().translate(x,baseline+12,0);
                g.pose().scale(1.85F,1.85F,1);
                g.drawCenteredString(MC.font,Component.translatable("domain.justpowers.name"),0,0,(alpha<<24)|0xffede6);
                g.pose().popPose();
            }
        } else if (t>=10 && (scene.local || scene.influence()>0)) {
            int seconds=Math.max(0,(int)Math.ceil(scene.length()-t));
            g.drawCenteredString(MC.font,Component.translatable("hud.justpowers.duration",
                    Component.translatable("skill.justpowers.shrine.cathedral"), seconds),x,10,0xffffb5a6);
        }
        if (EffectConfig.DEBUG.get()) {
            long age=scene.age(), track=DomainMusic.timestamp(), hit=scene.state.firstHit();
            String[] rows={
                "Music "+millis(track)+"   timeline "+millis(age),
                DomainTime.stage(age,scene.state.duration()).name()+"   server hit "+millis(hit),
                "First slash "+millis(scene.slashAge)+"   audio "+millis(scene.slashCursor),
                "Audio at slash - 10s  "+(scene.slashCursor<0 ? "--" : ms(scene.slashCursor-DomainTime.FIRST))
            };
            for (int i=0;i<rows.length;i++) {
                g.fill(3,25+i*11,10+MC.font.width(rows[i]),36+i*11,0xb8070509);
                g.drawString(MC.font,rows[i],6,27+i*11,0xffffffff);
            }
        }
    }

    private static String ms(long time) { return String.format(Locale.ROOT,"%.1f ms",time/1e6); }
    private static String millis(long time) { return time<0?"--":ms(time); }
}

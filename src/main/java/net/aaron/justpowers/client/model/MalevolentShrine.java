package net.aaron.justpowers.client.model;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.config.EffectConfig;
import net.aaron.justpowers.config.ShrineConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.GeckoLibCache;
import static net.aaron.justpowers.power.shrine.DomainTime.ramp;

@Mod.EventBusSubscriber(modid=JustPowers.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class MalevolentShrine {
    private static final ResourceLocation GEO=ResourceLocation.fromNamespaceAndPath(JustPowers.ID,
            "geo/malevolent_shrine.geo.json");
    private static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath(JustPowers.ID,
            "textures/entity/malevolent_shrine.png");

    @SubscribeEvent public static void preload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager ->
                Minecraft.getInstance().getTextureManager().getTexture(TEXTURE));
    }

    /** Bone transforms are local to this instance. Never mutate the shared GeckoLib cache. */
    public static void draw(Matrix4f pose,Vec3 at,Vec3 forward,double time,double length,float intensity) {
        var model=GeckoLibCache.getBakedModels().get(GEO);
        if (model==null || time<5 || time>=length) return;
        float reveal=ramp(time,5,8), decay=ramp(time,length-2,length);
        float tremor=ramp(time,length-5,length);
        float breath=(float)Math.sin(time*2.05)*(1+2*tremor);
        double height=ShrineConfig.HEIGHT.get();
        Matrix4f root=new Matrix4f(pose)
                .translate((float)at.x,(float)(at.y-height*(1-reveal)),(float)at.z)
                .rotateY((float)Math.atan2(forward.x,forward.z))
                .scale(ShrineConfig.WIDTH.get().floatValue()/10F,(float)(height/7.5),
                        ShrineConfig.DEPTH.get().floatValue()/6F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0,TEXTURE);
        RenderSystem.setShaderColor(1,1,1,1);
        var buffer=Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        try {
            for (var bone : model.topLevelBones()) {
                String name=bone.getName();
                boolean lit=name.equals("flame") || name.equals("lantern_core") || name.equals("lattice");
                if (EffectConfig.REDUCED.get() && at.lengthSqr()>3600 && (name.equals("trees") || name.equals("roots"))) continue;
                Matrix4f local=new Matrix4f(root);
                float wave=(float)Math.sin(time*12+name.hashCode()%17);
                if (tremor>0) local.translate(wave*0.038F*tremor,0.28F*decay*wave,0);
                switch (name) {
                    case "roof","tiles","gable","roof_trim","crest","rafters" ->
                            local.translate(0,0.035F*breath+0.6F*(1-reveal),0);
                    case "horns","bone_spurs" -> local.translate(0,0.11F*breath,0);
                    case "jaw" -> local.translate(0,0.9F*(1-reveal)-0.07F*breath,0);
                    case "teeth" -> local.translate(0,-0.56F*(1-reveal)+0.05F*breath,0);
                }
                int alpha=(int)(255*ramp(time,5,5.4)*(1-decay));
                int index=0;
                for (var cube:bone.getCubes()) {
                    if (decay>0 && Math.floorMod(++index*73+name.hashCode(),100)<decay*96) continue;
                    for (var quad:cube.quads()) {
                        if (quad==null) continue;
                        float light=lit ? 1.12F+wave*0.12F :
                                Mth.clamp(0.75F+quad.normal().y()*0.21F+quad.normal().x()*0.12F,0.5F,1);
                        int red=Math.min(255,(int)(light*255*(1+0.13F*intensity)));
                        int green=Math.min(255,(int)(light*245));
                        int blue=Math.min(255,(int)(light*236));
                        for (var v:quad.vertices()) {
                            var pos=v.position();
                            buffer.vertex(local,pos.x(),pos.y(),pos.z()).uv(v.texU(),v.texV())
                                    .color(red,green,blue,alpha).endVertex();
                        }
                    }
                }
            }
            BufferUploader.drawWithShader(buffer.end());
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }
}

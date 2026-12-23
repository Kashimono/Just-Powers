package net.aaron.justpowers.client.hud;

import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.ClientState;
import net.aaron.justpowers.client.KeyBindings;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.aaron.justpowers.power.Power;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = JustPowers.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PowerHud {
    private static long lastFrame;
    private static float fill;
    private static Power previous;
    private static int reserved;

    @Mod.EventBusSubscriber(modid = JustPowers.ID, value = Dist.CLIENT)
    public static final class ChatLayout {
        @SubscribeEvent
        public static void chat(CustomizeGuiOverlayEvent.Chat event) {
            if (reserved>0 && Minecraft.getInstance().screen==null)
                event.setPosY(event.getPosY()-reserved);
        }
    }

    @SubscribeEvent
    public static void register(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.EXPERIENCE_BAR.id(), "powers", PowerHud::render);
    }

    private static void render(ForgeGui gui, GuiGraphics g, float partial, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        reserved = 0;
        Power power = ClientState.equipped;
        if (power == null || mc.options.hideGui || mc.player == null || mc.player.isSpectator()
                || !mc.player.isAlive() || mc.screen != null) return;
        int below = Math.max(gui.leftHeight, gui.rightHeight);
        int x = width/2-91, y = height-below-18;
        boolean wings = width >= 378;
        var timer = ClientState.timer();
        int extra = wings ? 20 : 50;
        if (timer!=null) {
            g.drawCenteredString(mc.font,timer,width/2,y-(wings ? 12 : 42),0xffffa398);
            extra += 12;
        }
        gui.leftHeight = gui.rightHeight = below+extra;
        reserved = Math.max(0,below+extra-38);
        long now = Util.getMillis();
        float target = (float) ClientState.energy / Math.max(1, ClientState.maximum);
        fill = previous != power ? target : target + (fill-target)*(float)Math.exp(-(now-lastFrame)/110.0);
        lastFrame = now;
        previous = power;
        int length = Math.round(162*fill);
        int color = 0xff000000 | power.accentColor();
        g.fill(x,y,x+182,y+17,0xe00c0a13);
        g.blit(power.icon(),x+1,y,16,16,0,0,32,32,32,32);
        String amount = ClientState.energy + " / " + ClientState.maximum;
        g.drawString(mc.font,mc.font.plainSubstrByWidth(power.displayName().getString(),
                158-mc.font.width(amount)),x+18,y+2,0xffffede4);
        g.drawString(mc.font,amount,x+180-mc.font.width(amount),y+2,0xfff6eced);
        g.fill(x+18,y+12,x+180,y+15,0xff392532);
        g.fillGradient(x+18,y+12,x+18+length,y+15,color,0xff000000 | (color & 0xfefefe) >> 1);
        for (int i = (int)(now/25%26); i<length; i+=26)
            g.fill(x+18+i,y+12,x+18+Math.min(i+6,length),y+13,0x55ffeded);
        for (int i = 0; i < KeyBindings.SKILLS.length; i++) {
            int sx = wings ? (i<3 ? x-93 : x+188)+(i%3)*30 : x+2+i*30;
            int sy = wings ? height-63 : y-30;
            var skill = power.skills().manual(i);
            int left = ClientState.remaining(i);
            boolean enough = ClientState.energy >= skill.energyCost();
            g.fill(sx,sy,sx+27,sy+28, i==5 ? 0xffe3ae68 : color);
            g.fill(sx+1,sy+1,sx+26,sy+27,0xff16121d);
            g.blit(skill.icon(),sx+4,sy+1,19,19,0,0,32,32,32,32);
            if (!enough) g.fill(sx+1,sy+1,sx+26,sy+27,0xb5110d18);
            if (left > 0) {
                float ratio = Math.min(1, (left-partial)/Math.max(1,skill.cooldownTicks()));
                g.fill(sx+1,sy+27-Math.round(26*ratio),sx+26,sy+27,0xc9090710);
                g.drawCenteredString(mc.font,Integer.toString((left+19)/20),sx+13,sy+6,0xffffffff);
            }
            if (ClientState.flash(i)>0) g.fill(sx,sy,sx+27,sy+28,(ClientState.flash(i)*16<<24)|0xffedb0);
            String label = KeyBindings.SKILLS[i].getTranslatedKeyMessage().getString();
            float scale = Math.min(0.8F, 24F/Math.max(1,mc.font.width(label)));
            g.pose().pushPose();
            g.pose().translate(sx+13,sy+19,0);
            g.pose().scale(scale,scale,1);
            g.drawCenteredString(mc.font,label,0,0,enough ? 0xfffff6e6 : 0xff9b8b94);
            g.pose().popPose();
        }
    }
}

package net.aaron.justpowers.client.gui;

import java.util.ArrayList;
import java.util.List;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.ClientState;
import net.aaron.justpowers.network.PowerNetwork;
import net.aaron.justpowers.power.Power;
import net.aaron.justpowers.skill.Skill;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public final class PowerScreen extends Screen {
    private static final int WHITE = 0xfffaf3ed, MUTED = 0xffb7b2bc;
    private final List<Power> powers = List.copyOf(JustPowers.POWERS.all());
    private Power selected;
    private int x, y, w, h, split, offset, scroll, maxScroll;
    private long changed = Util.getMillis();

    public PowerScreen() {
        super(text("title"));
        selected = ClientState.equipped == null ? powers.get(0) : ClientState.equipped;
    }

    private static Component text(String key) {
        return Component.translatable("gui.justpowers." + key);
    }

    @Override
    protected void init() {
        w = Math.min(482, width - 16);
        h = Math.min(298, height - 16);
        x = (width - w) / 2;
        y = (height - h) / 2;
        split = x + Math.min(140, w / 3);
        offset = Mth.clamp(powers.indexOf(selected), 0, Math.max(0, powers.size() - rows()));
    }

    private int rows() { return (h - 38) / 34; }
    private boolean confirm(double mx, double my) {
        return mx >= split + 10 && mx < x+w-10 && my >= y+h-30 && my < y+h-8;
    }

    private void select(int index) {
        if (index < 0 || index >= powers.size()) return;
        selected = powers.get(index);
        offset = Mth.clamp(offset, Math.max(0, index - rows() + 1), index);
        scroll = 0;
        changed = Util.getMillis();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
    }

    private void equip() {
        if (selected != ClientState.equipped)
            PowerNetwork.CHANNEL.sendToServer(new PowerNetwork.Select(selected.id()));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && confirm(mx,my)) {
            equip();
            return true;
        }
        if (button == 0 && mx >= x && mx < split && my >= y+30 && my < y+30+34*rows()) {
            select(offset + (int)(my-y-30)/34);
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        int delta = (int) -Math.signum(amount);
        if (mx < split) offset = Mth.clamp(offset+delta, 0, Math.max(0,powers.size()-rows()));
        else scroll = Mth.clamp(scroll+delta*20, 0, maxScroll);
        return true;
    }

    @Override
    public boolean keyPressed(int code, int scan, int modifiers) {
        switch (code) {
            case GLFW.GLFW_KEY_UP -> select(powers.indexOf(selected)-1);
            case GLFW.GLFW_KEY_DOWN -> select(powers.indexOf(selected)+1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> equip();
            default -> { return super.keyPressed(code,scan,modifiers); }
        }
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        int accent = 0xff000000 | selected.accentColor();
        int right = x+w, bottom = y+h;
        g.fillGradient(0,0,width,height,0x9904070e,0xbb09030d);
        g.fill(x-1,y-1,right+1,bottom+1,0xff4b3b49);
        g.fill(x,y,right,bottom,0xf511111b);
        g.fill(x,y,split,bottom,0xef090910);
        g.fill(x,y,right,y+2,accent);
        g.drawString(font, title, x+9,y+11,WHITE);
        g.drawString(font, "" + powers.size(), split-16,y+11,MUTED);
        for (int i=0; i<rows() && i+offset<powers.size(); i++) {
            Power p = powers.get(i+offset);
            int top = y+30+i*34;
            boolean hover = mx>=x && mx<split && my>=top && my<top+32;
            g.fill(x+4,top,split-4,top+31,p==selected ? 0x55000000|p.accentColor() : hover ? 0xff292934 : 0xff15151e);
            if (p==selected || hover) g.fill(x+4,top,x+6,top+31,0xff000000|p.accentColor());
            g.blit(p.icon(),x+8,top+4,23,23,0,0,32,32,32,32);
            g.drawString(font,font.plainSubstrByWidth(p.displayName().getString(),split-x-40),x+34,top+11,WHITE);
            if (p==ClientState.equipped) g.fill(split-10,top+4,split-7,top+7,0xff89eab4);
        }

        int left = split+10;
        int available = right-left-10;
        int top = y+10, end = bottom-36;
        g.enableScissor(split,top,right,end);
        int rise = (int)(8*Math.pow(Math.max(0,1-(Util.getMillis()-changed)/180.0),3));
        int cy = top-scroll+rise;
        g.blit(selected.icon(),left,cy,32,32,0,0,32,32,32,32);
        g.drawString(font,selected.displayName(),left+38,cy+5,WHITE);
        g.drawString(font,selected.energyName(),left+38,cy+18,0xffff9796);
        cy+=36;
        for (var line : font.split(selected.description(),available)) {
            g.drawString(font,line,left,cy,MUTED);
            cy+=10;
        }
        cy+=6;
        var set = selected.skills();
        List<Skill> skills = new ArrayList<>(set.active());
        skills.add(set.ultimate());
        skills.addAll(set.passives());
        int row = Mth.clamp((end-cy-scroll+rise)/skills.size(), 16, 21);
        int icon = row-3;
        Skill tooltip = null;
        for (int i=0; i<skills.size(); i++) {
            Skill skill = skills.get(i);
            boolean over = mx>=left && mx<right-10 && my>=top && my<end && my>=cy && my<cy+row;
            if (over) tooltip = skill;
            g.fill(left,cy,right-10,cy+row-1,over ? 0xff41303c : 0xff201e29);
            g.blit(skill.icon(),left+2,cy+1,icon,icon,0,0,32,32,32,32);
            String slot = i<set.active().size() ? String.valueOf(i+1)
                    : text(skill==set.ultimate() ? "ultimate" : "passive").getString();
            int baseline = cy+(row-9)/2;
            g.drawString(font,slot,right-15-font.width(slot),baseline,0xffffa59c);
            g.drawString(font,font.plainSubstrByWidth(skill.displayName().getString(),available-31-font.width(slot)),
                    left+22,baseline,WHITE);
            cy+=row;
        }
        g.disableScissor();
        maxScroll = Math.max(0,cy+scroll-rise-end);
        scroll = Math.min(scroll,maxScroll);
        if (maxScroll>0) {
            int thumb = top+(end-top-16)*scroll/maxScroll;
            g.fill(right-6,thumb,right-4,thumb+16,accent);
        }
        boolean current = selected==ClientState.equipped;
        g.fill(left,bottom-30,right-10,bottom-8,current ? 0xff32333f : accent);
        if (confirm(mx,my)) g.fill(left,bottom-30,right-10,bottom-8,0x34ffffff);
        g.drawCenteredString(font,text(current ? "equipped" : "equip"),(left+right-10)/2,bottom-23,WHITE);
        if (tooltip != null) {
            var lines = new ArrayList<>(font.split(tooltip.description(), Math.min(205,width/2-12)));
            if (!set.passives().contains(tooltip)) lines.add(Component.translatable("gui.justpowers.stats",
                    tooltip.energyCost(), tooltip.cooldownTicks()/20.0).getVisualOrderText());
            g.renderTooltip(font,lines,mx,my);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

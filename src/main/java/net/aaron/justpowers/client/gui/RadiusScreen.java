package net.aaron.justpowers.client.gui;

import net.aaron.justpowers.client.ClientState;
import net.aaron.justpowers.network.PowerNetwork;
import net.aaron.justpowers.power.Power;
import net.aaron.justpowers.skill.Skill;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class RadiusScreen extends Screen {
    private final Power power;
    private final Skill skill;
    private int radius;
    private boolean sent;

    public RadiusScreen(Power power, Skill skill) {
        super(skill.displayName());
        this.power = power;
        this.skill = skill;
        radius = skill.defaultRadius();
    }

    @Override protected void init() {
        int x=width/2-124, y=height/2;
        int max=skill.radiusLimit();
        addRenderableWidget(new AbstractSliderButton(x,y-34,248,20,label(),(radius-1D)/Math.max(1,max-1)) {
            @Override protected void updateMessage() { setMessage(label()); }
            @Override protected void applyValue() { radius=1+(int)Math.round(value*(max-1)); }
        });
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL,b->onClose()).bounds(x,y+37,112,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.justpowers.expand"),b->{
            if (!sent && ClientState.equipped==power) {
                sent=true;
                PowerNetwork.CHANNEL.sendToServer(new PowerNetwork.Cast(power.id(),skill.id(),radius));
            }
            onClose();
        }).bounds(x+118,y+37,130,20).build());
    }

    private Component label() {
        return Component.translatable("gui.justpowers.radius",radius);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fillGradient(0,0,width,height,0x8f080008,0xcc19020a);
        int x=width/2, y=height/2;
        g.fill(x-135,y-70,x+135,y+68,0xf9161019);
        g.fill(x-135,y-70,x+135,y-68,0xff000000|power.accentColor());
        g.drawCenteredString(font,title,x,y-56,0xffffe9da);
        int top = y-5;
        for (var line : font.split(Component.translatable(skill.damagesTerrain() ?
                "gui.justpowers.damage" : "gui.justpowers.safe",skill.energyCost()),248)) {
            g.drawCenteredString(font,line,x,top,0xffffad9c);
            top+=11;
        }
        super.render(g,mx,my,partial);
    }

    @Override public boolean isPauseScreen() { return false; }
}

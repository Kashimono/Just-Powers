package net.aaron.justpowers.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.client.gui.PowerScreen;
import net.aaron.justpowers.client.gui.RadiusScreen;
import net.aaron.justpowers.client.shrine.DomainClient;
import net.aaron.justpowers.client.animation.CastAnimations;
import net.aaron.justpowers.client.shrine.ShrineEffects;
import net.aaron.justpowers.network.PowerNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = JustPowers.ID, value = Dist.CLIENT)
public final class KeyBindings {
    private static final KeyMapping MENU = key("select", GLFW.GLFW_KEY_M);
    public static final KeyMapping[] SKILLS = {
            key("one", GLFW.GLFW_KEY_Z), key("two", GLFW.GLFW_KEY_X),
            key("three", GLFW.GLFW_KEY_C), key("four", GLFW.GLFW_KEY_V),
            key("five", GLFW.GLFW_KEY_B), key("ultimate", GLFW.GLFW_KEY_R)
    };
    private static final boolean[] held = new boolean[SKILLS.length];

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.justpowers." + name, KeyConflictContext.IN_GAME,
                InputConstants.Type.KEYSYM, code, "key.categories.justpowers");
    }

    @Mod.EventBusSubscriber(modid = JustPowers.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(MENU);
            for (var key : SKILLS) event.register(key);
        }

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            PowerNetwork.receiveState = ClientState::update;
            PowerNetwork.receiveEffect = ShrineEffects::receive;
            PowerNetwork.receiveDomain = DomainClient::receive;
            event.enqueueWork(CastAnimations::register);
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.update(new CompoundTag());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isPaused()) ClientState.tick();
        while (MENU.consumeClick()) {
            if (!DomainClient.casting() && mc.screen == null && mc.player != null && !mc.player.isSpectator() && mc.player.isAlive())
                mc.setScreen(new PowerScreen());
        }
        boolean allowed = !DomainClient.casting() && mc.screen == null && mc.getOverlay() == null && mc.player != null
                && !mc.player.isSpectator() && mc.player.isAlive() && ClientState.equipped != null;
        for (int i = 0; i < SKILLS.length; i++) {
            KeyMapping key = SKILLS[i];
            boolean pressed = key.consumeClick();
            while (key.consumeClick()) { /* discard OS key repeats */ }
            if (allowed && pressed && !held[i]) {
                var power = ClientState.equipped;
                var skill = power.skills().manual(i);
                if (ClientState.remaining(i) == 0) {
                    if (skill.radiusLimit()>0 && ClientState.energy>=skill.energyCost())
                        mc.setScreen(new RadiusScreen(power,skill));
                    else PowerNetwork.CHANNEL.sendToServer(new PowerNetwork.Cast(power.id(),skill.id(),0));
                    allowed = false;
                }
            }
            held[i] = key.isDown();
        }
    }
}

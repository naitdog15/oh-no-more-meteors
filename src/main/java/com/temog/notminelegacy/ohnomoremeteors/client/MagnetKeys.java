package com.temog.notminelegacy.ohnomoremeteors.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * Client only: the armour magnet picker key (default G, unbound in vanilla; Controls > Oh No, More Meteors!).
 * Pressing it in game opens {@link MagnetPickerScreen}. Nothing happens while magnetism is turned off in this
 * client's config.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MagnetKeys {

    public static final KeyMapping PICKER = new KeyMapping("key.ohnomoremeteors.magnet_picker", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.ohnomoremeteors");

    private MagnetKeys() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterKeyMappingsEvent event) {
        event.register(PICKER);
    }

    /** Reads the key once per client tick (FORGE bus). */
    @Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class Presses {

        private Presses() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.END) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            while (PICKER.consumeClick()) {
                if (mc.screen == null && mc.player != null && mc.level != null && !mc.player.isSpectator() && enabled()) {
                    mc.setScreen(new MagnetPickerScreen());
                }
            }
        }

        private static boolean enabled() {
            try {
                return Config.MAGNETISM_ENABLED.get();
            } catch (IllegalStateException e) {
                return false;
            }
        }
    }
}

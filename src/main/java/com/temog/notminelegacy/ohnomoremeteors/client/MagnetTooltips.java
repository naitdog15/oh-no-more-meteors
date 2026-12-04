package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client only: "Magnet: Off / Pull / Push" (tooltip.ohnomoremeteors.magnet_mode) on every magnet-capable piece
 * (Meteoric gear and gear with Magnetism), under the name. Pull and Push are aqua, Off grey. Hidden while magnetism
 * is turned off in this client's config.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class MagnetTooltips {

    private MagnetTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!MagnetSource.capable(stack) || !enabled()) {
            return;
        }
        MagnetMode mode = MagnetMode.of(stack);
        Component line = Component.translatable("tooltip." + OhNoMoreMeteors.MODID + ".magnet_mode",
                Component.translatable(mode.langKey())).withStyle(mode == MagnetMode.OFF ? ChatFormatting.GRAY : ChatFormatting.AQUA);
        event.getToolTip().add(Math.min(1, event.getToolTip().size()), line);
    }

    private static boolean enabled() {
        try {
            return Config.MAGNETISM_ENABLED.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }
}

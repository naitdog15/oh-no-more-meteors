package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Tooltip line "Meteoric imprint I-III" (lang key tooltip.ohnomoremeteors.imprint, aqua) on an imprinted material,
 * right under its name. Hidden when imprinting is turned off in the config.
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class ImprintTooltips {

    private ImprintTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        int level = Imprint.level(event.getItemStack());
        if (level <= 0 || !enabled()) {
            return;
        }
        Component line = Component.translatable("tooltip." + OhNoMoreMeteors.MODID + ".imprint",
                Component.translatable("enchantment.level." + level)).withStyle(ChatFormatting.AQUA);
        event.getToolTip().add(Math.min(1, event.getToolTip().size()), line);
    }

    private static boolean enabled() {
        try {
            return Config.IMPRINT_ENABLED.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }
}

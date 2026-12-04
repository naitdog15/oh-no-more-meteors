package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.gear.MagnetismEnchantment;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.IItemDecorator;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Client only: the small mode icon (pull / push / off, 8x8 PLACEHOLDER art) drawn on a slot's top-left corner for
 * {@link #ICON_TICKS 30 ticks} after one of your own pieces switched mode.
 *
 * Keyed by (equipment slot, item, new mode, expiry), not by stack instance: message 5 arrives before the slot sync,
 * and the sync replaces the client's ItemStack. The icon shows once the synced stack in that equipment slot has the
 * new mode, and only on that very stack (so other copies of the item in the inventory get no icon).
 *
 * Registered for every item a magnet can be on (tiered items and armour, via the Magnetism category).
 */
@Mod.EventBusSubscriber(modid = OhNoMoreMeteors.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MagnetSlotDecorator implements IItemDecorator {

    static final int ICON_TICKS = 30;
    private static final ResourceLocation PULL = OhNoMoreMeteors.id("textures/gui/magnet_pull.png");
    private static final ResourceLocation PUSH = OhNoMoreMeteors.id("textures/gui/magnet_push.png");
    private static final ResourceLocation OFF = OhNoMoreMeteors.id("textures/gui/magnet_off.png");

    private static final MagnetSlotDecorator INSTANCE = new MagnetSlotDecorator();
    private static final Mark[] MARKS = new Mark[EquipmentSlot.values().length];

    private record Mark(EquipmentSlot slot, Item item, MagnetMode mode, long until) {
    }

    @SubscribeEvent
    public static void onRegister(RegisterItemDecorationsEvent event) {
        for (Item item : ForgeRegistries.ITEMS) {
            if (MagnetismEnchantment.MAGNETISM_CATEGORY.canEnchant(item)) {
                event.register(item, INSTANCE);
            }
        }
    }

    /** Remembers a switch of the local player's own piece (called from message 5). */
    static void mark(EquipmentSlot slot, Item item, MagnetMode mode, long until) {
        MARKS[slot.ordinal()] = new Mark(slot, item, mode, until);
    }

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || stack.isEmpty()) {
            return false;
        }
        long now = mc.level.getGameTime();
        for (Mark mark : MARKS) {
            if (mark == null || now > mark.until || stack.getItem() != mark.item) {
                continue;
            }
            if (player.getItemBySlot(mark.slot) != stack || MagnetMode.of(stack) != mark.mode) {
                continue;
            }
            ResourceLocation icon = mark.mode == MagnetMode.PULL ? PULL : mark.mode == MagnetMode.PUSH ? PUSH : OFF;
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 200.0F);
            graphics.blit(icon, x, y, 0.0F, 0.0F, 8, 8, 8, 8);
            graphics.pose().popPose();
            return true;
        }
        return false;
    }
}

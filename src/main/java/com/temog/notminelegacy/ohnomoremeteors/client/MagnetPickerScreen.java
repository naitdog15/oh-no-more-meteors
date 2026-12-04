package com.temog.notminelegacy.ohnomoremeteors.client;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetMode;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetSource;
import com.temog.notminelegacy.ohnomoremeteors.magnet.MagnetSwitching;
import com.temog.notminelegacy.ohnomoremeteors.network.ModNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * Client only: the armour magnet picker (key G). Four rows, helmet to boots: the piece's icon and name and a button
 * showing its mode; a click asks the server for the next mode (Off -> Pull -> Push). Rows without a magnet piece are
 * greyed out. Esc, Done or the picker key close it; the game is not paused.
 *
 * The button shows the asked-for mode for up to half a second until the server's slot sync arrives, so a quick
 * double click cycles twice instead of sending the same request again. The server checks every request.
 */
public class MagnetPickerScreen extends Screen {

    private static final int ROW_HEIGHT = 26;
    private static final int PENDING_TICKS = 10;

    private final Button[] buttons = new Button[4];
    private final MagnetMode[] pending = new MagnetMode[4];
    private final long[] pendingUntil = new long[4];

    public MagnetPickerScreen() {
        super(Component.translatable("screen." + OhNoMoreMeteors.MODID + ".magnet_picker"));
    }

    private int top() {
        return this.height / 2 - 2 * ROW_HEIGHT - 6;
    }

    @Override
    protected void init() {
        int top = top();
        for (int i = 0; i < 4; i++) {
            final int slot = i;
            this.buttons[i] = addRenderableWidget(Button.builder(Component.empty(), b -> press(slot))
                    .bounds(this.width / 2 + 4, top + i * ROW_HEIGHT, 110, 20).build());
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(this.width / 2 - 50, top + 4 * ROW_HEIGHT + 18, 100, 20).build());
        refresh();
    }

    @Override
    public void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive()) {
            onClose();
            return;
        }
        refresh();
    }

    private ItemStack stackIn(int slot) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.getItemBySlot(MagnetSwitching.REQUEST_SLOTS[slot]);
    }

    private static boolean magnetPiece(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem && MagnetSource.capable(stack);
    }

    private long now() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }

    /** The mode to show: the asked-for one until the synced stack has it (or the wait ran out), then the real one. */
    private MagnetMode shown(int slot, ItemStack stack) {
        MagnetMode real = MagnetMode.of(stack);
        if (this.pending[slot] != null) {
            if (real == this.pending[slot] || now() > this.pendingUntil[slot]) {
                this.pending[slot] = null;
            } else {
                return this.pending[slot];
            }
        }
        return real;
    }

    private void refresh() {
        for (int i = 0; i < 4; i++) {
            if (this.buttons[i] == null) {
                continue;
            }
            ItemStack stack = stackIn(i);
            boolean capable = magnetPiece(stack);
            this.buttons[i].active = capable;
            Component label;
            if (capable) {
                label = Component.translatable("tooltip." + OhNoMoreMeteors.MODID + ".magnet_mode",
                        Component.translatable(shown(i, stack).langKey()));
            } else {
                label = Component.translatable("screen." + OhNoMoreMeteors.MODID + ".magnet_picker.none");
            }
            this.buttons[i].setMessage(label);
        }
    }

    private void press(int slot) {
        ItemStack stack = stackIn(slot);
        if (!magnetPiece(stack)) {
            return;
        }
        MagnetMode next = shown(slot, stack).next();
        this.pending[slot] = next;
        this.pendingUntil[slot] = now() + PENDING_TICKS;
        ModNetwork.requestArmourMode(slot, next.id());
        refresh();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int top = top();
        graphics.drawCenteredString(this.font, this.title, this.width / 2, top - 22, 0xFFFFFF);
        int left = this.width / 2 - 116;
        for (int i = 0; i < 4; i++) {
            ItemStack stack = stackIn(i);
            int y = top + i * ROW_HEIGHT;
            if (!stack.isEmpty()) {
                graphics.renderItem(stack, left, y + 2);
                graphics.renderItemDecorations(this.font, stack, left, y + 2);
                String name = this.font.plainSubstrByWidth(stack.getHoverName().getString(), 92);
                graphics.drawString(this.font, name, left + 20, y + 6, magnetPiece(stack) ? 0xFFFFFF : 0x808080);
            } else {
                graphics.drawString(this.font, Component.translatable("screen." + OhNoMoreMeteors.MODID + ".magnet_picker.empty")
                        .withStyle(ChatFormatting.DARK_GRAY), left + 20, y + 6, 0x808080);
            }
        }
        graphics.drawCenteredString(this.font, Component.translatable("screen." + OhNoMoreMeteors.MODID + ".magnet_picker.hint"),
                this.width / 2, top + 4 * ROW_HEIGHT + 4, 0xA0A0A0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (MagnetKeys.PICKER.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

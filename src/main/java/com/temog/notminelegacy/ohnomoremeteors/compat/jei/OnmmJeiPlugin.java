package com.temog.notminelegacy.ohnomoremeteors.compat.jei;

import com.temog.notminelegacy.ohnomoremeteors.Config;
import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.frostery.FreezingRecipe;
import com.temog.notminelegacy.ohnomoremeteors.frostery.FrosteryRepair;
import com.temog.notminelegacy.ohnomoremeteors.gear.CindriteTempering;
import com.temog.notminelegacy.ohnomoremeteors.gear.RepairValues;
import com.temog.notminelegacy.ohnomoremeteors.gear.VeyriteGear;
import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintCarry;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModEnchantments;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModFrostery;
import com.temog.notminelegacy.ohnomoremeteors.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Optional Just Enough Items support. JEI finds this class by its annotation and is the only thing that loads it, so
 * the mod runs the same without JEI (jei is an optional dependency in mods.toml, compile-only in the build).
 *
 * Adds:
 *  - a Frostery tab with every freezing recipe (the hidden Rimerite repair recipe is left out), the Frostery as its
 *    workstation and the cold fuels in the fuel slot;
 *  - info pages for the two repairs that are mechanics rather than recipes: Cindrite gear in a furnace, Rimerite gear
 *    in the Frostery, and the Frostery's cold fuel;
 *  - info pages for the meteoric imprint (on the meteoric rock of Oh My, Meteors!, an imprinted iron ingot and a plain
 *    book), the Magnetism books (I - III), Meteoric gear's magnetism and the three Veyrite abilities (tools, weapons,
 *    armour; the axe is on both the tools and the weapons page).
 *
 * Each of those pages is left out while its feature is switched off in this client's own config file, and its numbers
 * come from that file too. JEI builds its pages when a world is joined, so a config change shows on the next join.
 * An imprinted stack has no JEI subtype of its own (no subtype interpreter is registered on purpose: it would split
 * recipe lookups between plain and imprinted materials), so the imprinted iron ingot's page also shows on the plain
 * iron ingot; its text is written for that.
 */
@JeiPlugin
public class OnmmJeiPlugin implements IModPlugin {

    private static final ResourceLocation ID = new ResourceLocation(OhNoMoreMeteors.MODID, "jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new FreezingCategory(registration.getJeiHelpers().getGuiHelper(), coldFuels()));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModFrostery.FROSTERY_ITEM.get()), FreezingCategory.TYPE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            List<FreezingRecipe> recipes = level.getRecipeManager().getAllRecipesFor(ModFrostery.FREEZING.get()).stream()
                    .filter(recipe -> !recipe.isSpecial())
                    .toList();
            registration.addRecipes(FreezingCategory.TYPE, recipes);
        }

        info(registration, tagItems(CindriteTempering.CINDRITE_GEAR), "jei.ohnomoremeteors.info.cindrite_repair");
        info(registration, tagItems(FrosteryRepair.RIMERITE_GEAR), "jei.ohnomoremeteors.info.rimerite_repair");
        info(registration, List.of(new ItemStack(ModFrostery.FROSTERY_ITEM.get())), "jei.ohnomoremeteors.info.frostery");

        registerImprintPage(registration);
        registerMagnetPages(registration);
        registerVeyritePages(registration);
    }

    // ---- meteoric imprint, Magnetism and Veyrite pages (build stage S7) ----

    private static void registerImprintPage(IRecipeRegistration registration) {
        if (!on(Config.IMPRINT_ENABLED)) {
            return;
        }
        boolean books = on(Config.IMPRINT_BOOKS);
        List<ItemStack> stacks = new ArrayList<>();
        Item rock = ForgeRegistries.ITEMS.getValue(new ResourceLocation("ohmymeteors", "meteoric_rock"));
        if (rock != null && rock != Items.AIR) {
            stacks.add(new ItemStack(rock));
        }
        stacks.add(Imprint.withLevel(new ItemStack(Items.IRON_INGOT), Imprint.MAX_LEVEL));
        if (books) {
            stacks.add(new ItemStack(Items.BOOK));
        }
        List<Component> lines = new ArrayList<>();
        int seconds = Math.max(1, Math.round(intValue(Config.IMPRINT_TICKS, 100) / 20.0F));
        lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting", seconds));
        if (books) {
            lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting.books",
                    Component.translatable("enchantment.level." + intValue(Config.IMPRINT_BOOK_LEVEL, 1))));
        }
        // S7-01: only the carry paths that are switched on are named (one line per path under a header).
        boolean crafting = on(Config.IMPRINT_CARRY_CRAFTING);
        boolean furnace = on(Config.IMPRINT_CARRY_FURNACE);
        boolean smithing = on(Config.IMPRINT_CARRY_SMITHING);
        if (crafting || furnace || smithing) {
            lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting.carry"));
            if (crafting) {
                lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting.carry.crafting"));
            }
            if (furnace) {
                lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting.carry.furnace"));
            }
            if (smithing) {
                lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting.carry.smithing"));
            }
        } else {
            lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting.no_carry"));
        }
        lines.add(Component.translatable("jei.ohnomoremeteors.info.imprinting.reheat_" + reheatMode().name().toLowerCase(Locale.ROOT)));
        registration.addIngredientInfo(stacks, VanillaTypes.ITEM_STACK, lines.toArray(Component[]::new));
    }

    private static void registerMagnetPages(IRecipeRegistration registration) {
        if (!on(Config.MAGNETISM_ENABLED)) {
            return;
        }
        List<ItemStack> meteoric = new ArrayList<>();
        for (RegistryObject<Item> item : List.of(ModItems.METEORIC_SWORD, ModItems.METEORIC_PICKAXE, ModItems.METEORIC_AXE,
                ModItems.METEORIC_SHOVEL, ModItems.METEORIC_HOE)) {
            meteoric.add(new ItemStack(item.get()));
        }
        for (RegistryObject<Item> item : ModItems.METEORIC_ARMOR) {
            meteoric.add(new ItemStack(item.get()));
        }
        registration.addIngredientInfo(meteoric, VanillaTypes.ITEM_STACK,
                Component.translatable("jei.ohnomoremeteors.info.meteoric_magnetism",
                        Component.keybind("key." + OhNoMoreMeteors.MODID + ".magnet_picker")));
        if (on(Config.MAGNET_BLOCK_ENABLED)) {
            double blockRange;
            try {
                blockRange = com.temog.notminelegacy.ohnomoremeteors.magnet.MeteoricMagnetBlock.effectiveRange();
            } catch (IllegalStateException e) {
                blockRange = 4.0D;
            }
            registration.addIngredientInfo(new ItemStack(ModItems.METEORIC_MAGNET.get()), VanillaTypes.ITEM_STACK,
                    Component.translatable("jei.ohnomoremeteors.info.meteoric_magnet", String.format(Locale.ROOT, "%.0f", blockRange)));
        }

        Enchantment magnetism = ModEnchantments.MAGNETISM.isPresent() ? ModEnchantments.MAGNETISM.get() : null;
        if (magnetism == null) {
            return;
        }
        List<ItemStack> books = new ArrayList<>();
        for (int level = 1; level <= magnetism.getMaxLevel(); level++) {
            // Enchanted books have one JEI subtype per enchantment and level, so every level gets the page.
            books.add(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(magnetism, level)));
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("jei.ohnomoremeteors.info.magnetism_book"));
        lines.add(Component.translatable(on(Config.IMPRINT_ENABLED)
                ? "jei.ohnomoremeteors.info.magnetism_book.source" : "jei.ohnomoremeteors.info.magnetism_book.no_source"));
        if (!on(Config.IMPRINT_ANVIL_PROMOTION)) {
            lines.add(Component.translatable("jei.ohnomoremeteors.info.magnetism_book.no_promotion"));
        }
        registration.addIngredientInfo(books, VanillaTypes.ITEM_STACK, lines.toArray(Component[]::new));
    }

    private static void registerVeyritePages(IRecipeRegistration registration) {
        List<ItemStack> gear = new ArrayList<>();
        for (RegistryObject<Item> item : List.of(ModItems.VEYRITE_SWORD, ModItems.VEYRITE_PICKAXE, ModItems.VEYRITE_AXE,
                ModItems.VEYRITE_SHOVEL, ModItems.VEYRITE_HOE)) {
            gear.add(new ItemStack(item.get()));
        }
        for (RegistryObject<Item> item : ModItems.VEYRITE_ARMOR) {
            gear.add(new ItemStack(item.get()));
        }
        if (on(Config.VEYRITE_TOOL_ABILITIES)) {
            info(registration, filter(gear, VeyriteGear::isVeyriteTool),
                    Component.translatable("jei.ohnomoremeteors.info.veyrite_tools", intValue(Config.DECAY_MAX_BLOCKS, 64)));
        }
        if (on(Config.VEYRITE_WEAPON_ABILITIES)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("jei.ohnomoremeteors.info.veyrite_weapons", intValue(Config.RADIATION_MAX_STACKS, 5)));
            if (on(Config.IRRADIATED_DEATH_CLOUD)) {
                lines.add(Component.translatable("jei.ohnomoremeteors.info.veyrite_weapons.cloud"));
            }
            info(registration, filter(gear, VeyriteGear::isVeyriteWeapon), lines.toArray(Component[]::new));
        }
        if (on(Config.VEYRITE_ARMOUR_ABILITIES)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("jei.ohnomoremeteors.info.veyrite_armour"));
            if (on(Config.VEYRITE_FULL_SET_POISON_IMMUNITY)) {
                lines.add(Component.translatable("jei.ohnomoremeteors.info.veyrite_armour.immunity"));
            }
            info(registration, filter(gear, VeyriteGear::isVeyriteArmor), lines.toArray(Component[]::new));
        }
    }

    private static void info(IRecipeRegistration registration, List<ItemStack> stacks, Component... lines) {
        if (!stacks.isEmpty()) {
            registration.addIngredientInfo(stacks, VanillaTypes.ITEM_STACK, lines);
        }
    }

    private static List<ItemStack> filter(List<ItemStack> stacks, Predicate<ItemStack> keep) {
        return stacks.stream().filter(keep).toList();
    }

    /** This client's config value; true while the config is not loaded (JEI does not run that early in practice). */
    private static boolean on(ForgeConfigSpec.BooleanValue value) {
        return ImprintCarry.read(value, true);
    }

    private static int intValue(ForgeConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    private static Config.ReheatMode reheatMode() {
        try {
            return Config.METEORIC_ROCK_REHEAT.get();
        } catch (IllegalStateException e) {
            return Config.ReheatMode.DISABLED;
        }
    }

    private static void info(IRecipeRegistration registration, List<ItemStack> stacks, String key) {
        if (!stacks.isEmpty()) {
            registration.addIngredientInfo(stacks, VanillaTypes.ITEM_STACK, Component.translatable(key));
        }
    }

    private static List<ItemStack> tagItems(TagKey<Item> tag) {
        var tags = ForgeRegistries.ITEMS.tags();
        if (tags == null) {
            return List.of();
        }
        return tags.getTag(tag).stream().map(ItemStack::new).toList();
    }

    /** Every item the Frostery burns, shortest burn first. */
    static List<ItemStack> coldFuels() {
        List<Item> items = new ArrayList<>(RepairValues.COLD_BURN_TICKS.keySet());
        items.add(ModItems.RAW_RIMERITE.get());
        items.add(ModItems.RIMERITE.get());
        items.add(ModItems.RAW_RIMERITE_BLOCK.get());
        return items.stream()
                .map(ItemStack::new)
                .filter(stack -> FrosteryRepair.coldBurnTime(stack) > 0)
                .sorted(Comparator.comparingInt(FrosteryRepair::coldBurnTime))
                .toList();
    }
}

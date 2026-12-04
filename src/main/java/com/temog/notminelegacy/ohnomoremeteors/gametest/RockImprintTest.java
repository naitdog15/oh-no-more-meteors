package com.temog.notminelegacy.ohnomoremeteors.gametest;

import com.temog.notminelegacy.ohnomoremeteors.OhNoMoreMeteors;
import com.temog.notminelegacy.ohnomoremeteors.imprint.Imprint;
import com.temog.notminelegacy.ohnomoremeteors.imprint.ImprintCarry;
import me.emafire003.dev.ohmymeteors.blocks.MeteoricRockBlock;
import me.emafire003.dev.ohmymeteors.blocks.RockTemperature;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Imprinting on HOT meteoric rock (S2), with the default config (imprintTicks 100, checked once a second).
 *
 * A lone rock is set without neighbour updates and its scheduled cooling ticks are cleared, so Oh My, Meteors!'
 * random cooling cannot turn it MID during the wait (that would make the test flaky, not wrong). The rock still cools
 * by this mod's imprint, which is what the tests check. Written in S7; run only when the owner asks.
 */
@GameTestHolder(OhNoMoreMeteors.MODID)
@PrefixGameTestTemplate(false)
public final class RockImprintTest {

    /**
     * Own batch: the rock waits are long (up to ~150 ticks), and in the shared default batch the plots next door leave
     * water, lava, fire and items behind that can quench or move things here (FINDINGS GT-08).
     */
    static final String BATCH = "onmm_rock_imprint";

    private static final BlockPos ROCK = new BlockPos(3, 2, 3);

    private RockImprintTest() {
    }

    /** One iron ingot on HOT rock: it becomes imprinted (level III) and the rock turns NORMAL. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 300, batch = BATCH)
    public static void imprintSingleIngotOnHotRock(GameTestHelper h) {
        placeRock(h, RockTemperature.HOT);
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT));
        h.succeedWhen(() -> {
            h.assertTrue(!item.isRemoved(), "the ingot entity vanished");
            h.assertTrue(Imprint.level(item.getItem()) == Imprint.MAX_LEVEL, "the ingot is not imprinted yet: " + report(h));
            h.assertTrue(item.getItem().getCount() == 1, "count changed: " + item.getItem().getCount());
            h.assertBlockProperty(ROCK, MeteoricRockBlock.ROCK_TEMPERATURE, RockTemperature.NORMAL);
        });
    }

    /** 64 ingots on HOT rock: exactly one is imprinted, 63 stay plain in their own entity (no dupe, no loss). */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 300, batch = BATCH)
    public static void imprintTakesExactlyOneOfAStack(GameTestHelper h) {
        placeRock(h, RockTemperature.HOT);
        drop(h, new ItemStack(Items.IRON_INGOT, 64));
        h.succeedWhen(() -> {
            h.assertBlockProperty(ROCK, MeteoricRockBlock.ROCK_TEMPERATURE, RockTemperature.NORMAL);
            int imprinted = 0;
            int plain = 0;
            for (ItemEntity e : items(h)) {
                ItemStack stack = e.getItem();
                if (!stack.is(Items.IRON_INGOT)) {
                    continue;
                }
                if (Imprint.has(stack)) {
                    imprinted += stack.getCount();
                } else {
                    plain += stack.getCount();
                }
            }
            h.assertTrue(imprinted == 1, "expected 1 imprinted ingot, got " + imprinted + "; " + report(h));
            h.assertTrue(plain == 63, "expected 63 plain ingots, got " + plain);
        });
    }

    /** MID rock never imprints: after 160 ticks (longer than the 100-tick wait plus a check) the ingot is plain. */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 300, batch = BATCH)
    public static void imprintNeedsHotNotMidRock(GameTestHelper h) {
        placeRock(h, RockTemperature.MID);
        ItemEntity item = drop(h, new ItemStack(Items.IRON_INGOT));
        h.runAtTickTime(160, () -> {
            h.assertTrue(!Imprint.has(item.getItem()), "an ingot on MID rock was imprinted");
            h.assertBlockProperty(ROCK, MeteoricRockBlock.ROCK_TEMPERATURE, RockTemperature.MID);
            h.succeed();
        });
    }

    /** A plain book on HOT rock becomes an enchanted book of Magnetism (imprintBookLevel, default I). */
    @GameTest(template = GameTestSupport.TEMPLATE, timeoutTicks = 300, batch = BATCH)
    public static void imprintTurnsABookIntoMagnetism(GameTestHelper h) {
        placeRock(h, RockTemperature.HOT);
        ItemEntity item = drop(h, new ItemStack(Items.BOOK));
        h.succeedWhen(() -> {
            ItemStack stack = item.getItem();
            h.assertTrue(stack.is(Items.ENCHANTED_BOOK), "the book did not change, it is " + stack + "; " + report(h));
            h.assertTrue(ImprintCarry.magnetismLevel(stack) >= 1, "the enchanted book has no Magnetism");
        });
    }

    // ---- helpers ----

    private static void placeRock(GameTestHelper h, RockTemperature temperature) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("ohmymeteors", "meteoric_rock"));
        if (!(block instanceof MeteoricRockBlock)) {
            h.fail("Oh My, Meteors! meteoric_rock is not registered");
            return;
        }
        BlockState state = block.defaultBlockState()
                .setValue(MeteoricRockBlock.ROCK_TEMPERATURE, temperature)
                .setValue(MeteoricRockBlock.PRESERVED, false);
        seal(h);
        GameTestSupport.quietSet(h, ROCK, state);
        GameTestSupport.clearScheduledTicks(h, ROCK, ROCK);
    }

    /**
     * OI-01 (2026-12-01): stone below the rock, around the rock and around the item's cell, and a lid above the item, so
     * the item rests in a 1 x 1 cell. Nothing can push it off the rock, no gravity block can fall onto it and no fluid
     * from the terrain around the plot can reach the rock.
     */
    private static void seal(GameTestHelper h) {
        BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        GameTestSupport.quietSet(h, ROCK.below(), stone);
        for (int dy = 0; dy <= 1; dy++) {
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                GameTestSupport.quietSet(h, ROCK.relative(d).above(dy), stone);
            }
        }
        GameTestSupport.quietSet(h, ROCK.above(2), stone);
    }

    /** Failure picture: the rock, fluid next to it and the entities within 4 blocks, with ABSOLUTE positions. */
    private static String report(GameTestHelper h) {
        BlockPos abs = h.absolutePos(ROCK);
        BlockState s = h.getLevel().getBlockState(abs);
        StringBuilder b = new StringBuilder("rock=").append(s.getBlock() instanceof MeteoricRockBlock
                ? s.getValue(MeteoricRockBlock.ROCK_TEMPERATURE) : s).append(" abs ").append(abs.toShortString())
                .append(" t=").append(h.getTick()).append(" fluids:");
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            if (!h.getLevel().getFluidState(abs.relative(d)).isEmpty()) {
                b.append(' ').append(d);
            }
        }
        b.append(" entities:");
        for (net.minecraft.world.entity.Entity e : h.getLevel().getEntities((net.minecraft.world.entity.Entity) null,
                new net.minecraft.world.phys.AABB(abs).inflate(4.0D), e -> true)) {
            b.append(' ').append(EntityType.getKey(e.getType()).getPath()).append("@abs").append(e.blockPosition().toShortString());
            if (e instanceof ItemEntity ie) {
                b.append('[').append(ie.getItem().getCount()).append('x').append(ForgeRegistries.ITEMS.getKey(ie.getItem().getItem()).getPath())
                        .append(Imprint.has(ie.getItem()) ? ",imprinted" : "").append(ie.onGround() ? ",ground" : ",air").append(']');
            }
        }
        return b.toString();
    }

    /** An item entity resting still on top of the rock. */
    private static ItemEntity drop(GameTestHelper h, ItemStack stack) {
        Vec3 at = h.absoluteVec(new Vec3(ROCK.getX() + 0.5D, ROCK.getY() + 1.05D, ROCK.getZ() + 0.5D));
        ItemEntity item = new ItemEntity(h.getLevel(), at.x, at.y, at.z, stack);
        item.setDeltaMovement(Vec3.ZERO);
        item.setNoPickUpDelay();
        h.getLevel().addFreshEntity(item);
        return item;
    }

    private static List<ItemEntity> items(GameTestHelper h) {
        return h.getEntities(EntityType.ITEM, ROCK.above(), 3.0D);
    }
}

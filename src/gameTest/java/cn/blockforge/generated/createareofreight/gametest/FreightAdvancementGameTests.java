// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.GeneratedMod;
import cn.blockforge.generated.createareofreight.infrastructure.neoforge.FreightAdvancements;
import com.mojang.authlib.GameProfile;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(GeneratedMod.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FreightAdvancementGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void treeLoadsAndCriteriaAwardIndependently(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        long count = server.getAdvancements().getAllAdvancements().stream()
                .map(AdvancementHolder::id)
                .filter(id -> id.getNamespace().equals(GeneratedMod.MOD_ID) && id.getPath().startsWith("freight/"))
                .count();
        helper.assertTrue(count == 17, "Expected 17 freight advancements, found " + count);

        var root = find(helper, "root");
        var firstOrder = find(helper, "first_order");
        var standardized = find(helper, "standardized");
        var excludingReeds = find(helper, "excluding_reeds");
        var browser = new ServerPlayer(server, helper.getLevel(), new GameProfile(UUID.randomUUID(), "StationBrowser"),
                ClientInformation.createDefault());
        var crafter = new ServerPlayer(server, helper.getLevel(), new GameProfile(UUID.randomUUID(), "FreightCrafter"),
                ClientInformation.createDefault());
        try {
            FreightAdvancements.trigger(browser, FreightAdvancements.Action.BROWSE_STATION);
            helper.assertTrue(browser.getAdvancements().getOrStartProgress(root).isDone(), "Browsing did not award root");
            helper.assertFalse(browser.getAdvancements().getOrStartProgress(firstOrder).isDone(), "Browsing also awarded acceptance");
            FreightAdvancements.trigger(browser, FreightAdvancements.Action.ACCEPT_ORDER);
            helper.assertTrue(browser.getAdvancements().getOrStartProgress(firstOrder).isDone(), "Acceptance did not award first order");

            obtain(crafter, GeneratedMod.FREIGHT_CAGE_CATCHER_ITEM.get().getDefaultInstance());
            helper.assertFalse(crafter.getAdvancements().getOrStartProgress(excludingReeds).isDone(),
                    "A catcher was incorrectly accepted as a freight cage");
            obtain(crafter, GeneratedMod.FREIGHT_CAGE_ITEM.get().getDefaultInstance());
            helper.assertTrue(crafter.getAdvancements().getOrStartProgress(excludingReeds).isDone(),
                    "Obtaining one freight cage did not award Excluding Reeds");

            obtain(crafter, GeneratedMod.FREIGHT_MANIFEST.get().getDefaultInstance());
            helper.assertTrue(crafter.getAdvancements().getOrStartProgress(root).isDone(), "Manifest did not award root");
            obtain(crafter, GeneratedMod.PACKING_MACHINE_ITEM.get().getDefaultInstance());
            helper.assertFalse(crafter.getAdvancements().getOrStartProgress(standardized).isDone(), "Only the machine was required");
            obtain(crafter, GeneratedMod.PACKED_CARGO.get().getDefaultInstance());
            helper.assertTrue(crafter.getAdvancements().getOrStartProgress(standardized).isDone(), "Both items did not award Standardized");
            helper.succeed();
        } finally {
            browser.getAdvancements().stopListening();
            crafter.getAdvancements().stopListening();
        }
    }

    private static AdvancementHolder find(GameTestHelper helper, String id) {
        var advancement = helper.getLevel().getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(GeneratedMod.MOD_ID, "freight/" + id));
        helper.assertTrue(advancement != null, "Missing freight advancement " + id);
        return advancement;
    }

    private static void obtain(ServerPlayer player, ItemStack stack) {
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), stack);
    }
}

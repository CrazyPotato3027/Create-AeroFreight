// SPDX-License-Identifier: MPL-2.0

package cn.blockforge.generated.createareofreight.gametest;

import cn.blockforge.generated.createareofreight.ActiveFreightOrder;
import cn.blockforge.generated.createareofreight.FreightOrderFactory;
import cn.blockforge.generated.createareofreight.FreightOrdersConfig;
import cn.blockforge.generated.createareofreight.OrderRewardOptions;
import cn.blockforge.generated.createareofreight.StationWorldData;
import cn.blockforge.generated.createareofreight.api.CreateAeroFreightApi;
import cn.blockforge.generated.createareofreight.api.economy.OrderEconomy.*;
import cn.blockforge.generated.createareofreight.api.event.OrderTemplateSource;
import cn.blockforge.generated.createareofreight.application.order.OrderEconomyQuote;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder("create_aerofreight")
@PrefixGameTestTemplate(false)
public final class OrderEconomyGameTests {
    private OrderEconomyGameTests() {}

    @GameTest(template = "empty", batch = "order_economy", timeoutTicks = 40)
    public static void quoteSurvivesSaveAcceptAndNetwork(GameTestHelper helper) {
        var level = helper.getLevel();
        String key = "quote_" + UUID.randomUUID().toString().replace("-", "");
        var provider = ResourceLocation.fromNamespaceAndPath("aerofreight_gametest", key);
        var credit = provider.withSuffix("_credit");
        var voucher = provider.withSuffix("_voucher");
        CreateAeroFreightApi.registerEconomyProvider(provider, tx -> {
            throw new AssertionError("Generating, serializing and viewing an offer must not touch balances");
        });
        CreateAeroFreightApi.registerOrderCurrency(new Currency(credit, provider, "", "Credits", 2,
                IconKind.ITEM, ResourceLocation.withDefaultNamespace("gold_nugget")));
        CreateAeroFreightApi.registerOrderCurrency(new Currency(voucher, provider, "", "Vouchers", 0,
                IconKind.NONE, null));
        CreateAeroFreightApi.registerOrderPricing(provider, (order, quote) -> {
            quote.fee(credit.toString(), 1250);
            quote.fee(voucher.toString(), 2);
            quote.reward(credit.toString(), order.distanceBlocks() * 2L, true, true);
            quote.reward(voucher.toString(), 3, false, false);
            quote.allowSequentialFees();
        });
        CreateAeroFreightApi.bindOrderPricing(OrderTemplateSource.NORMAL, key, provider);
        var template = new FreightOrdersConfig.OrderTemplate(key, "矿物", 1, 1, 1, false,
                true, 1, 0, "default", List.of(), null, "", List.of(), null, null,
                false, false, "", "", new OrderRewardOptions(false, false, false));

        BlockPos station = helper.absolutePos(BlockPos.ZERO);
        var order = FreightOrderFactory.createPlayer(level, station, station.east(500), 1, 1, 1,
                template, OrderTemplateSource.NORMAL, "");
        var quote = order.economy();
        helper.assertValueEqual(quote.fees().getFirst().formattedAmount(), "12.50", "fee formatting uses smallest units");
        helper.assertValueEqual(quote.rewards().getFirst().settle(1.2, .8).amount(), 960L, "multipliers apply before rounding");
        helper.assertValueEqual(quote.rewards().getLast().settle(1.2, .8).amount(), 3L, "fixed rewards keep their amount");
        helper.assertTrue(quote.equals(OrderEconomyQuote.load(order.saveForData())), "offer persistence retains all currencies");
        helper.assertTrue(!OrderEconomyQuote.load(new CompoundTag()).present(), "legacy orders have no economy quote");

        var offerBuffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        var activeBuffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            order.write(offerBuffer);
            helper.assertTrue(quote.equals(StationWorldData.FreightOrder.read(offerBuffer).economy())
                    && !offerBuffer.isReadable(), "client offer codec retains the quote");
            var active = ActiveFreightOrder.accept(order, station, station, "", level.getGameTime(), level);
            var loaded = ActiveFreightOrder.load(active.save(level), level);
            helper.assertTrue(active.economySettlementId().equals(loaded.economySettlementId())
                    && quote.equals(loaded.economy()), "active order persists its quote and settlement ID");
            active.write(activeBuffer);
            helper.assertTrue(quote.equals(ActiveFreightOrder.read(activeBuffer).economy())
                    && !activeBuffer.isReadable(), "client manifest codec retains the quote");
        } finally {
            offerBuffer.release();
            activeBuffer.release();
        }
        helper.succeed();
    }
}

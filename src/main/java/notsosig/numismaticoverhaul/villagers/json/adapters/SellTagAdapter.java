package notsosig.numismaticoverhaul.villagers.json.adapters;

import com.google.gson.JsonObject;
import notsosig.numismaticoverhaul.NumismaticOverhaul;
import notsosig.numismaticoverhaul.currency.Currency;
import notsosig.numismaticoverhaul.currency.CurrencyHelper;
import notsosig.numismaticoverhaul.villagers.exceptions.DeserializationException;
import notsosig.numismaticoverhaul.villagers.json.TradeJsonAdapter;
import notsosig.numismaticoverhaul.villagers.json.VillagerJsonHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.jetbrains.annotations.NotNull;

public class SellTagAdapter extends TradeJsonAdapter {

    @Override
    @NotNull
    public VillagerTrades.ItemListing deserialize(JsonObject json) {
        loadDefaultStats(json, true);

        VillagerJsonHelper.assertJsonObject(json, "sell");

        final var sellObject = GsonHelper.getAsJsonObject(json, "sell");
        final String tagStr = GsonHelper.getAsString(sellObject, "tag");
        final ResourceLocation tag = ResourceLocation.tryParse(tagStr);
        if (tag == null) throw new DeserializationException("Invalid tag resource location: " + tagStr);
        final int count = GsonHelper.getAsInt(sellObject, "count", 1);

        int price = json.get("price").getAsInt();
        return new Factory(tag, count, price, max_uses, villager_experience, price_multiplier);
    }

    private static class Factory implements VillagerTrades.ItemListing, NumOTrade {
        private final ResourceLocation sellTag;
        private final int count;
        private final int maxUses;
        private final int experience;
        private final int price;
        private final float multiplier;

        public Factory(ResourceLocation sellTag, int count, int price, int maxUses, int experience, float multiplier) {
            this.sellTag = sellTag;
            this.count = count;
            this.maxUses = maxUses;
            this.experience = experience;
            this.price = price;
            this.multiplier = multiplier;
        }

        public MerchantOffer getOffer(Entity entity, RandomSource random) {
            final var entries = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, sellTag))
                    .orElse(null);

            if (entries == null) {
                NumismaticOverhaul.LOGGER.warn("Could not generate trade for tag '" + sellTag + "', as it does not exist");

                final var player = entity.level().getNearestPlayer(entity, 15);
                if (player != null) {
                    player.displayClientMessage(Component.literal("numismatic ")
                            .setStyle(Style.EMPTY.withColor(Currency.GOLD.getNameColor()))
                            .append(Component.literal("> there has been a problem generating trades, check the log for details")
                                    .withStyle(ChatFormatting.GRAY)), false);
                }

                return null;
            }

            final var sellStack = new ItemStack(entries.get(random.nextInt(entries.size())).value(), this.count);
            return new MerchantOffer(CurrencyHelper.getClosestItemCost(price), sellStack, this.maxUses, this.experience, multiplier);
        }
    }

}

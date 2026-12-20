package notsosig.numismaticoverhaul.event;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import net.neoforged.neoforge.event.village.WandererTradesEvent;
import notsosig.numismaticoverhaul.NumismaticOverhaul;
import notsosig.numismaticoverhaul.cap.CurrencyHolderAttacher;
import notsosig.numismaticoverhaul.config.NOConfig;
import notsosig.numismaticoverhaul.villagers.data.NumismaticVillagerTradesRegistry;
import notsosig.numismaticoverhaul.villagers.data.VillagerTradesResourceListener;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@EventBusSubscriber(modid = NumismaticOverhaul.MODID)
public class CommonForgeEvents {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onVillagerTrades(VillagerTradesEvent event) {
        VillagerProfession profession = event.getType();
        if (profession == VillagerProfession.NONE) return;

        NumismaticVillagerTradesRegistry.clearRemappedProfessionTrades(profession);

        boolean hasJson = NumismaticVillagerTradesRegistry.hasJsonTrades(profession);
        boolean wrap = NOConfig.INSTANCE.wrapModTrades.get();

        // Rescue professions registered directly into VillagerTrades.TRADES during FMLCommonSetupEvent
        // (such as More Villagers' 8 professions) if NeoForge's VillagerTradingManager snapshot missed them.
        Int2ObjectMap<VillagerTrades.ItemListing[]> initialTrades =
                hasJson ? null : NumismaticVillagerTradesRegistry.getInitialProfessionTrades(profession);

        Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> collected = new Int2ObjectOpenHashMap<>();
        event.getTrades().forEach((level, trades) -> {
            if (trades == null || trades.isEmpty()) return;
            List<VillagerTrades.ItemListing> filtered = hasJson
                    ? trades.stream()
                            .filter(Objects::nonNull)
                            .filter(trade -> !NumismaticVillagerTradesRegistry.isInitialProfessionTrade(profession, trade))
                            .toList()
                    : trades.stream().filter(Objects::nonNull).toList();
            if (!filtered.isEmpty()) {
                collected.put(level.intValue(), filtered);
            }
        });

        if (initialTrades != null) {
            initialTrades.forEach((level, factories) -> {
                if (factories == null || factories.length == 0) return;
                List<VillagerTrades.ItemListing> existing = collected.get(level.intValue());
                if (existing == null || existing.isEmpty()) {
                    List<VillagerTrades.ItemListing> restored = Arrays.stream(factories).filter(Objects::nonNull).toList();
                    if (!restored.isEmpty()) {
                        collected.put(level.intValue(), restored);
                    }
                } else {
                    Set<VillagerTrades.ItemListing> seen = Collections.newSetFromMap(new IdentityHashMap<>());
                    seen.addAll(existing);
                    List<VillagerTrades.ItemListing> combined = new ArrayList<>(existing);
                    for (VillagerTrades.ItemListing factory : factories) {
                        if (factory != null && seen.add(factory)) {
                            combined.add(factory);
                        }
                    }
                    collected.put(level.intValue(), combined);
                }
            });
        }

        collected.forEach((level, trades) -> {
            if (wrap) {
                NumismaticVillagerTradesRegistry.registerFabricVillagerTrades(profession, level, trades);
            } else {
                NumismaticVillagerTradesRegistry.registerUnwrappedVillagerTrades(profession, level, trades);
            }
        });

        // Write merged coin trades back into the event lists so VillagerTradingManager immediately
        // commits coin trades into VillagerTrades.TRADES (fixes ServerAboutToStartEvent / VillagerAPI & /reload).
        Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> merged =
                NumismaticVillagerTradesRegistry.getMergedProfessionTrades(profession);
        if (!merged.isEmpty()) {
            event.getTrades().values().forEach(List::clear);
            merged.forEach((level, listings) -> {
                List<VillagerTrades.ItemListing> target =
                        event.getTrades().computeIfAbsent(level.intValue(), k -> NonNullList.create());
                Arrays.stream(listings).filter(Objects::nonNull).forEach(target::add);
            });
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWanderingTrades(WandererTradesEvent event) {
        NumismaticVillagerTradesRegistry.clearRemappedWanderingTraderTrades();

        boolean hasJson = NumismaticVillagerTradesRegistry.hasWanderingTraderJsonTrades();
        boolean wrap = NOConfig.INSTANCE.wrapModTrades.get();

        List<VillagerTrades.ItemListing> genericModTrades = hasJson
                ? event.getGenericTrades().stream()
                        .filter(Objects::nonNull)
                        .filter(trade -> !NumismaticVillagerTradesRegistry.isVanillaWanderingTrade(trade))
                        .toList()
                : event.getGenericTrades().stream().filter(Objects::nonNull).toList();

        List<VillagerTrades.ItemListing> rareModTrades = hasJson
                ? event.getRareTrades().stream()
                        .filter(Objects::nonNull)
                        .filter(trade -> !NumismaticVillagerTradesRegistry.isVanillaWanderingTrade(trade))
                        .toList()
                : event.getRareTrades().stream().filter(Objects::nonNull).toList();

        if (wrap) {
            NumismaticVillagerTradesRegistry.registerFabricWanderingTraderTrades(1, genericModTrades);
            NumismaticVillagerTradesRegistry.registerFabricWanderingTraderTrades(2, rareModTrades);
        } else {
            NumismaticVillagerTradesRegistry.registerUnwrappedWanderingTraderTrades(1, genericModTrades);
            NumismaticVillagerTradesRegistry.registerUnwrappedWanderingTraderTrades(2, rareModTrades);
        }

        Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> merged =
                NumismaticVillagerTradesRegistry.getRegistryForLoading().getB();
        if (!merged.isEmpty()) {
            event.getGenericTrades().clear();
            VillagerTrades.ItemListing[] generic = merged.get(1);
            if (generic != null) {
                Arrays.stream(generic).filter(Objects::nonNull).forEach(event.getGenericTrades()::add);
            }

            event.getRareTrades().clear();
            VillagerTrades.ItemListing[] rare = merged.get(2);
            if (rare != null) {
                Arrays.stream(rare).filter(Objects::nonNull).forEach(event.getRareTrades()::add);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            CurrencyHolderAttacher.getCurrencyHolder(serverPlayer).sync(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            CurrencyHolderAttacher.getCurrencyHolder(serverPlayer).sync(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void reloadListener(AddReloadListenerEvent event) {
        event.addListener(new VillagerTradesResourceListener());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void doCommonVillagerTrades(ServerStartedEvent event) {
        // All mods (including VillagerAPI) have registered their trades by now.
        // Reset and re-run wrapping so VillagerAPI professions added after the resource
        // listener phase are also caught.
        NumismaticVillagerTradesRegistry.resetWrapped();
        NumismaticVillagerTradesRegistry.wrapModVillagers();
        NumismaticVillagerTradesRegistry.wrapModWanderingTrades();

        final Tuple<HashMap<VillagerProfession, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>>, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>> registry =
                NumismaticVillagerTradesRegistry.getRegistryForLoading();
        VillagerTrades.TRADES.putAll(registry.getA());
        if (!registry.getB().isEmpty()) {
            VillagerTrades.WANDERING_TRADER_TRADES.clear();
            VillagerTrades.WANDERING_TRADER_TRADES.putAll(registry.getB());
        }
    }
}

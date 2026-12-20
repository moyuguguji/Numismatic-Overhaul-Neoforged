package notsosig.numismaticoverhaul.villagers.data;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import notsosig.numismaticoverhaul.config.NOConfig;
import notsosig.numismaticoverhaul.villagers.json.adapters.NumOTrade;
import org.apache.commons.lang3.ArrayUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;


public class NumismaticVillagerTradesRegistry {

    private static final HashMap<VillagerProfession, Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>>> TRADES_REGISTRY = new HashMap<>();
    private static final Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> WANDERING_TRADER_REGISTRY = new Int2ObjectOpenHashMap<>();

    private static final HashMap<VillagerProfession, Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>>> REMAPPED_FABRIC_TRADES = new HashMap<>();
    private static final Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> REMAPPED_FABRIC_WANDERING_TRADER_TRADES = new Int2ObjectOpenHashMap<>();

    private static final Set<VillagerTrades.ItemListing> VANILLA_WANDERING_TRADES = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Map<VillagerProfession, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>> INITIAL_PROFESSION_TRADES = new HashMap<>();
    private static final Map<VillagerProfession, Set<VillagerTrades.ItemListing>> INITIAL_PROFESSION_TRADE_SETS = new HashMap<>();

    private static final AtomicBoolean MOD_VILLAGERS_WRAPPED = new AtomicBoolean(false);

    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(NumismaticVillagerTradesRegistry::captureInitialProfessionTrades);
    }

    public static void captureInitialProfessionTrades() {
        if (!INITIAL_PROFESSION_TRADES.isEmpty()) return;
        VillagerTrades.TRADES.forEach((profession, levelMap) -> {
            if (profession == null || profession == VillagerProfession.NONE || levelMap == null) return;
            Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> copy = new Int2ObjectOpenHashMap<>();
            Set<VillagerTrades.ItemListing> listingSet = Collections.newSetFromMap(new IdentityHashMap<>());
            levelMap.forEach((level, factories) -> {
                if (factories != null && factories.length > 0) {
                    VillagerTrades.ItemListing[] cloned = Arrays.copyOf(factories, factories.length);
                    copy.put(level.intValue(), cloned);
                    for (VillagerTrades.ItemListing f : cloned) {
                        if (f != null) listingSet.add(f);
                    }
                }
            });
            if (!copy.isEmpty()) {
                INITIAL_PROFESSION_TRADES.put(profession, copy);
                INITIAL_PROFESSION_TRADE_SETS.put(profession, listingSet);
            }
        });
    }

    public static Int2ObjectMap<VillagerTrades.ItemListing[]> getInitialProfessionTrades(VillagerProfession profession) {
        return INITIAL_PROFESSION_TRADES.get(profession);
    }

    public static boolean isInitialProfessionTrade(VillagerProfession profession, VillagerTrades.ItemListing listing) {
        Set<VillagerTrades.ItemListing> set = INITIAL_PROFESSION_TRADE_SETS.get(profession);
        return set != null && set.contains(listing);
    }

    public static void clearRemappedProfessionTrades(VillagerProfession profession) {
        REMAPPED_FABRIC_TRADES.remove(profession);
    }

    public static void registerUnwrappedVillagerTrades(VillagerProfession profession, int level, List<VillagerTrades.ItemListing> factories) {
        getVillagerTradeList(REMAPPED_FABRIC_TRADES, profession, level)
                .addAll(factories.stream().filter(Objects::nonNull).toList());
    }

    public static Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> getMergedProfessionTrades(VillagerProfession profession) {
        Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> result = new Int2ObjectOpenHashMap<>();
        Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> jsonTrades = TRADES_REGISTRY.get(profession);
        if (jsonTrades != null) {
            jsonTrades.forEach((level, list) -> {
                VillagerTrades.ItemListing[] existing = result.getOrDefault(level.intValue(), new VillagerTrades.ItemListing[0]);
                result.put(level.intValue(), ArrayUtils.addAll(existing, list.toArray(new VillagerTrades.ItemListing[0])));
            });
        }
        Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> modTrades = REMAPPED_FABRIC_TRADES.get(profession);
        if (modTrades != null) {
            modTrades.forEach((level, list) -> {
                VillagerTrades.ItemListing[] existing = result.getOrDefault(level.intValue(), new VillagerTrades.ItemListing[0]);
                result.put(level.intValue(), ArrayUtils.addAll(existing, list.toArray(new VillagerTrades.ItemListing[0])));
            });
        }
        return result;
    }

    public static void captureVanillaWanderingTrades() {
        if (!VANILLA_WANDERING_TRADES.isEmpty()) return;
        VillagerTrades.WANDERING_TRADER_TRADES.values().forEach(listings -> {
            if (listings != null) {
                for (VillagerTrades.ItemListing listing : listings) {
                    if (listing != null) VANILLA_WANDERING_TRADES.add(listing);
                }
            }
        });
    }

    public static boolean isVanillaWanderingTrade(VillagerTrades.ItemListing listing) {
        return VANILLA_WANDERING_TRADES.contains(listing);
    }

    public static boolean hasWanderingTraderJsonTrades() {
        return !WANDERING_TRADER_REGISTRY.isEmpty();
    }

    public static void clearRemappedWanderingTraderTrades() {
        REMAPPED_FABRIC_WANDERING_TRADER_TRADES.clear();
    }

    public static void registerFabricVillagerTrades(VillagerProfession profession, int level, List<VillagerTrades.ItemListing> factories) {
        getVillagerTradeList(REMAPPED_FABRIC_TRADES, profession, level).addAll(factories.stream().filter(Objects::nonNull).map(RemappingTradeWrapper::wrap).toList());
    }

    public static void registerFabricWanderingTraderTrades(int level, List<VillagerTrades.ItemListing> factories) {
        REMAPPED_FABRIC_WANDERING_TRADER_TRADES.computeIfAbsent(level, k -> new ArrayList<>())
                .addAll(factories.stream().filter(Objects::nonNull).map(RemappingTradeWrapper::wrap).toList());
    }

    public static void registerUnwrappedWanderingTraderTrades(int level, List<VillagerTrades.ItemListing> factories) {
        REMAPPED_FABRIC_WANDERING_TRADER_TRADES.computeIfAbsent(level, k -> new ArrayList<>())
                .addAll(factories.stream().filter(Objects::nonNull).toList());
    }

    public static void wrapModWanderingTrades() {
        if (!NOConfig.INSTANCE.wrapModTrades.get()) return;

        Set<VillagerTrades.ItemListing> known = Collections.newSetFromMap(new IdentityHashMap<>());
        WANDERING_TRADER_REGISTRY.values().forEach(known::addAll);
        REMAPPED_FABRIC_WANDERING_TRADER_TRADES.values().forEach(known::addAll);
        boolean hasJson = hasWanderingTraderJsonTrades();

        VillagerTrades.WANDERING_TRADER_TRADES.forEach((level, factories) -> {
            if (factories == null) return;
            List<VillagerTrades.ItemListing> toWrap = new ArrayList<>();
            for (VillagerTrades.ItemListing factory : factories) {
                if (factory == null) continue;
                if (known.contains(factory)) continue;
                if (factory instanceof RemappingTradeWrapper || factory instanceof NumOTrade) continue;
                if (hasJson && isVanillaWanderingTrade(factory)) continue;
                toWrap.add(factory);
            }
            if (!toWrap.isEmpty()) {
                registerFabricWanderingTraderTrades(level, toWrap);
            }
        });
    }

    public static void registerVillagerTrade(VillagerProfession profession, int level, VillagerTrades.ItemListing trade) {
        getVillagerTradeList(TRADES_REGISTRY, profession, level).add(trade);
    }

    public static void registerWanderingTraderTrade(int level, VillagerTrades.ItemListing trade) {
        WANDERING_TRADER_REGISTRY.computeIfAbsent(level, k -> new ArrayList<>()).add(trade);
    }

    public static void wrapModVillagers() {
        if (MOD_VILLAGERS_WRAPPED.get()) return;
        if (!NOConfig.INSTANCE.wrapModTrades.get()) {
            MOD_VILLAGERS_WRAPPED.set(true);
            return;
        }

        // First rescue any profession whose trades were registered during FMLCommonSetupEvent
        // directly into VillagerTrades.TRADES (e.g. More Villagers) if not yet registered.
        INITIAL_PROFESSION_TRADES.forEach((profession, int2TradesMap) -> {
            if (TRADES_REGISTRY.containsKey(profession)) return;
            if (REMAPPED_FABRIC_TRADES.containsKey(profession)) return;
            int2TradesMap.forEach((level, factories) -> {
                if (factories != null && factories.length > 0) {
                    registerFabricVillagerTrades(profession, level, Arrays.asList(factories));
                }
            });
        });

        // Also wrap any professions/trades present in VillagerTrades.TRADES (including late-registered
        // VillagerAPI or mod professions) without double-wrapping already-converted trades.
        VillagerTrades.TRADES.forEach((profession, int2TradesMap) -> {
            if (profession == null || profession == VillagerProfession.NONE || int2TradesMap == null) return;
            boolean hasJson = TRADES_REGISTRY.containsKey(profession);

            Set<VillagerTrades.ItemListing> known = Collections.newSetFromMap(new IdentityHashMap<>());
            Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> jsonMap = TRADES_REGISTRY.get(profession);
            if (jsonMap != null) jsonMap.values().forEach(known::addAll);
            Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> remappedMap = REMAPPED_FABRIC_TRADES.get(profession);
            if (remappedMap != null) remappedMap.values().forEach(known::addAll);

            int2TradesMap.forEach((level, factories) -> {
                if (factories == null || factories.length == 0) return;
                List<VillagerTrades.ItemListing> toWrap = new ArrayList<>();
                for (VillagerTrades.ItemListing factory : factories) {
                    if (factory == null) continue;
                    if (known.contains(factory)) continue;
                    if (factory instanceof RemappingTradeWrapper || factory instanceof NumOTrade) continue;
                    if (hasJson && isInitialProfessionTrade(profession, factory)) continue;
                    toWrap.add(factory);
                }
                if (!toWrap.isEmpty()) {
                    registerFabricVillagerTrades(profession, level, toWrap);
                }
            });
        });

        MOD_VILLAGERS_WRAPPED.set(true);
    }

    private static List<VillagerTrades.ItemListing> getVillagerTradeList(HashMap<VillagerProfession, Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>>> registry, VillagerProfession profession, int level) {
        Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> villagerMap = registry.computeIfAbsent(profession, k -> new Int2ObjectOpenHashMap<>());
        return villagerMap.computeIfAbsent(level, k -> new ArrayList<>());
    }

    public static boolean hasJsonTrades(VillagerProfession profession) {
        return TRADES_REGISTRY.containsKey(profession);
    }

    public static void resetWrapped() {
        MOD_VILLAGERS_WRAPPED.set(false);
    }

    public static void clearRegistries() {
        TRADES_REGISTRY.clear();
        WANDERING_TRADER_REGISTRY.clear();
        REMAPPED_FABRIC_TRADES.clear();
        REMAPPED_FABRIC_WANDERING_TRADER_TRADES.clear();
        MOD_VILLAGERS_WRAPPED.set(false);
    }

    public static Tuple<HashMap<VillagerProfession, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>>, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>> getRegistryForLoading() {

        final var processor = RegistryProcessor.begin();

        TRADES_REGISTRY.forEach(processor::processProfession);
        REMAPPED_FABRIC_TRADES.forEach(processor::processProfession);

        WANDERING_TRADER_REGISTRY.forEach(processor::processWanderingTrader);
        REMAPPED_FABRIC_WANDERING_TRADER_TRADES.forEach(processor::processWanderingTrader);

        return processor.finish();
    }

    private static class RegistryProcessor {

        private final HashMap<VillagerProfession, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>> villagerTrades;
        private final Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> wanderingTraderTrades;

        private RegistryProcessor() {
            this.villagerTrades = new HashMap<>();
            this.wanderingTraderTrades = new Int2ObjectOpenHashMap<>();
        }

        public static RegistryProcessor begin() {
            return new RegistryProcessor();
        }

        public void processProfession(VillagerProfession profession, Int2ObjectOpenHashMap<List<VillagerTrades.ItemListing>> professionTradesPerLevel) {
            Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]> factories = villagerTrades.getOrDefault(profession, new Int2ObjectOpenHashMap<>());

            professionTradesPerLevel.forEach((level, factoryList) -> {
                final var oldFactories = factories.getOrDefault(level.intValue(), new VillagerTrades.ItemListing[0]);
                factories.put(level.intValue(), ArrayUtils.addAll(oldFactories, factoryList.toArray(new VillagerTrades.ItemListing[0])));
            });

            villagerTrades.put(profession, factories);
        }

        public void processWanderingTrader(Integer level, List<VillagerTrades.ItemListing> trades) {
            final var oldFactories = wanderingTraderTrades.getOrDefault(level.intValue(), new VillagerTrades.ItemListing[0]);
            wanderingTraderTrades.put(level.intValue(), ArrayUtils.addAll(oldFactories, trades.toArray(new VillagerTrades.ItemListing[0])));
        }

        public Tuple<HashMap<VillagerProfession, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>>, Int2ObjectOpenHashMap<VillagerTrades.ItemListing[]>> finish() {
            return new Tuple<>(villagerTrades, wanderingTraderTrades);
        }

    }

}

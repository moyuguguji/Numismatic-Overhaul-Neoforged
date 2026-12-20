package notsosig.numismaticoverhaul.villagers.json.adapters;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import notsosig.numismaticoverhaul.NumismaticOverhaul;
import notsosig.numismaticoverhaul.currency.CurrencyHelper;
import notsosig.numismaticoverhaul.villagers.exceptions.DeserializationException;
import notsosig.numismaticoverhaul.villagers.json.TradeJsonAdapter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public class SellMapAdapter extends TradeJsonAdapter {

    private record StructureTarget(ResourceLocation id, boolean isTag) {}

    @Override
    @NotNull
    public VillagerTrades.ItemListing deserialize(JsonObject json) {
        loadDefaultStats(json, true);

        if (!json.has("price")) {
            throw new DeserializationException("Missing required field 'price'");
        }
        int price = json.get("price").getAsInt();

        List<StructureTarget> targets = parseTargets(json);
        if (targets.isEmpty()) {
            throw new DeserializationException("sell_map requires 'structure', 'structures', 'structure_tag', 'tag', or 'tags'");
        }

        ResourceLocation decorationId = null;
        if (json.has("decoration")) {
            decorationId = parseResourceLocation(GsonHelper.getAsString(json, "decoration"), "decoration");
        } else if (json.has("icon")) {
            decorationId = parseResourceLocation(GsonHelper.getAsString(json, "icon"), "icon");
        }

        String displayName = null;
        if (json.has("name")) {
            displayName = GsonHelper.getAsString(json, "name");
        } else if (json.has("display_name")) {
            displayName = GsonHelper.getAsString(json, "display_name");
        }

        boolean hasTagOrMultiple = targets.size() > 1 || targets.get(0).isTag();
        int defaultRadius = hasTagOrMultiple ? 100 : 1500;
        int searchRadius = GsonHelper.getAsInt(json, "search_radius", defaultRadius);
        boolean skipKnown = GsonHelper.getAsBoolean(json, "skip_known", true);

        return new Factory(price, targets, decorationId, displayName, searchRadius, skipKnown,
                max_uses, villager_experience, price_multiplier);
    }

    private static List<StructureTarget> parseTargets(JsonObject json) {
        List<StructureTarget> targets = new ArrayList<>();
        if (json.has("structure")) {
            parseTargetElement(json.get("structure"), false, targets);
        }
        if (json.has("structures")) {
            parseTargetElement(json.get("structures"), false, targets);
        }
        if (json.has("structure_tag")) {
            parseTargetElement(json.get("structure_tag"), true, targets);
        }
        if (json.has("tag")) {
            parseTargetElement(json.get("tag"), true, targets);
        }
        if (json.has("tags")) {
            parseTargetElement(json.get("tags"), true, targets);
        }
        return targets;
    }

    private static void parseTargetElement(JsonElement element, boolean forceTag, List<StructureTarget> out) {
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            out.add(parseSingleTarget(element.getAsString(), forceTag));
        } else if (element.isJsonArray()) {
            JsonArray arr = element.getAsJsonArray();
            for (JsonElement entry : arr) {
                if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                    throw new DeserializationException("Expected string structure/tag entry in sell_map array, got: " + entry);
                }
                out.add(parseSingleTarget(entry.getAsString(), forceTag));
            }
        } else {
            throw new DeserializationException("Expected string or string array for sell_map structure/tag, got: " + element);
        }
    }

    private static StructureTarget parseSingleTarget(String raw, boolean forceTag) {
        String trimmed = raw.trim();
        boolean isTag = forceTag || trimmed.startsWith("#");
        String idStr = trimmed.startsWith("#") ? trimmed.substring(1) : trimmed;
        ResourceLocation rl = parseResourceLocation(idStr, isTag ? "structure tag" : "structure");
        return new StructureTarget(rl, isTag);
    }

    private static ResourceLocation parseResourceLocation(String raw, String fieldName) {
        ResourceLocation rl = ResourceLocation.tryParse(raw);
        if (rl == null) {
            throw new DeserializationException("Invalid " + fieldName + " resource location: " + raw);
        }
        return rl;
    }

    private static class Factory implements VillagerTrades.ItemListing, NumOTrade {
        private final int price;
        private final List<StructureTarget> targets;
        @Nullable private final ResourceLocation decorationId;
        @Nullable private final String displayName;
        private final int searchRadius;
        private final boolean skipKnown;
        private final int maxUses;
        private final int experience;
        private final float multiplier;

        public Factory(int price, List<StructureTarget> targets,
                       @Nullable ResourceLocation decorationId, @Nullable String displayName,
                       int searchRadius, boolean skipKnown,
                       int maxUses, int experience, float multiplier) {
            this.price = price;
            this.targets = targets;
            this.decorationId = decorationId;
            this.displayName = displayName;
            this.searchRadius = searchRadius;
            this.skipKnown = skipKnown;
            this.maxUses = maxUses;
            this.experience = experience;
            this.multiplier = multiplier;
        }

        @Nullable
        public MerchantOffer getOffer(Entity entity, RandomSource random) {
            if (!(entity.level() instanceof ServerLevel serverWorld)) return null;

            final Registry<Structure> registry = serverWorld.registryAccess().registryOrThrow(Registries.STRUCTURE);
            final HolderSet<Structure> structureSet = resolveHolderSet(registry);
            if (structureSet == null || structureSet.size() == 0) {
                return null;
            }

            final var result = serverWorld.getChunkSource().getGenerator().findNearestMapStructure(
                    serverWorld, structureSet, entity.blockPosition(), this.searchRadius, this.skipKnown);

            if (result == null) return null;
            final var blockPos = result.getFirst();
            final Holder<Structure> matchedStructure = result.getSecond();

            final Holder<MapDecorationType> iconType = resolveDecoration(matchedStructure);
            final String nameKey = resolveDisplayName(matchedStructure);

            ItemStack itemStack = MapItem.create(serverWorld, blockPos.getX(), blockPos.getZ(), (byte) 2, true, true);
            MapItem.renderBiomePreviewMap(serverWorld, itemStack);
            MapItemSavedData.addTargetDecoration(itemStack, blockPos, "+", iconType);
            itemStack.set(DataComponents.ITEM_NAME, Component.translatable(nameKey));

            return new MerchantOffer(CurrencyHelper.getClosestItemCost(price), Optional.of(new ItemCost(Items.MAP, 1)), itemStack, this.maxUses, this.experience, multiplier);
        }

        @Nullable
        private HolderSet<Structure> resolveHolderSet(Registry<Structure> registry) {
            if (this.targets.size() == 1) {
                StructureTarget single = this.targets.get(0);
                if (single.isTag()) {
                    TagKey<Structure> tagKey = TagKey.create(Registries.STRUCTURE, single.id());
                    Optional<HolderSet.Named<Structure>> tag = registry.getTag(tagKey);
                    if (tag.isEmpty() || tag.get().size() == 0) {
                        NumismaticOverhaul.LOGGER.warn("Could not create explorer map for empty/missing structure tag #{}", single.id());
                        return null;
                    }
                    return tag.get();
                } else {
                    Optional<Holder.Reference<Structure>> holder = registry.getHolder(ResourceKey.create(Registries.STRUCTURE, single.id()));
                    if (holder.isEmpty()) {
                        NumismaticOverhaul.LOGGER.error("Tried to create map to invalid structure {}", single.id());
                        return null;
                    }
                    return HolderSet.direct(holder.get());
                }
            }

            Set<Holder<Structure>> merged = new LinkedHashSet<>();
            for (StructureTarget target : this.targets) {
                if (target.isTag()) {
                    TagKey<Structure> tagKey = TagKey.create(Registries.STRUCTURE, target.id());
                    registry.getTag(tagKey).ifPresentOrElse(
                            named -> named.forEach(merged::add),
                            () -> NumismaticOverhaul.LOGGER.warn("Missing structure tag #{} in sell_map", target.id())
                    );
                } else {
                    registry.getHolder(ResourceKey.create(Registries.STRUCTURE, target.id())).ifPresentOrElse(
                            merged::add,
                            () -> NumismaticOverhaul.LOGGER.warn("Missing structure {} in sell_map", target.id())
                    );
                }
            }
            if (merged.isEmpty()) {
                return null;
            }
            return HolderSet.direct(new ArrayList<>(merged));
        }

        private Holder<MapDecorationType> resolveDecoration(Holder<Structure> feature) {
            if (this.decorationId != null) {
                Optional<Holder.Reference<MapDecorationType>> explicit =
                        BuiltInRegistries.MAP_DECORATION_TYPE.getHolder(this.decorationId);
                if (explicit.isPresent()) {
                    return explicit.get();
                }
                NumismaticOverhaul.LOGGER.warn("Unknown map decoration '{}', falling back to auto-detection", this.decorationId);
            }

            if (feature.is(StructureTags.ON_OCEAN_EXPLORER_MAPS)) return MapDecorationTypes.OCEAN_MONUMENT;
            if (feature.is(StructureTags.ON_WOODLAND_EXPLORER_MAPS)) return MapDecorationTypes.WOODLAND_MANSION;
            if (feature.is(StructureTags.ON_TREASURE_MAPS)) return MapDecorationTypes.RED_X;
            if (feature.is(StructureTags.ON_TRIAL_CHAMBERS_MAPS)) return MapDecorationTypes.TRIAL_CHAMBERS;
            if (feature.is(StructureTags.ON_JUNGLE_EXPLORER_MAPS)) return MapDecorationTypes.JUNGLE_TEMPLE;
            if (feature.is(StructureTags.ON_SWAMP_EXPLORER_MAPS)) return MapDecorationTypes.SWAMP_HUT;
            if (feature.is(StructureTags.ON_DESERT_VILLAGE_MAPS)) return MapDecorationTypes.DESERT_VILLAGE;
            if (feature.is(StructureTags.ON_PLAINS_VILLAGE_MAPS)) return MapDecorationTypes.PLAINS_VILLAGE;
            if (feature.is(StructureTags.ON_SAVANNA_VILLAGE_MAPS)) return MapDecorationTypes.SAVANNA_VILLAGE;
            if (feature.is(StructureTags.ON_SNOWY_VILLAGE_MAPS)) return MapDecorationTypes.SNOWY_VILLAGE;
            if (feature.is(StructureTags.ON_TAIGA_VILLAGE_MAPS)) return MapDecorationTypes.TAIGA_VILLAGE;
            return MapDecorationTypes.TARGET_X;
        }

        private String resolveDisplayName(Holder<Structure> feature) {
            if (this.displayName != null && !this.displayName.isEmpty()) {
                return this.displayName;
            }
            if (feature.is(StructureTags.ON_OCEAN_EXPLORER_MAPS)) return "filled_map.monument";
            if (feature.is(StructureTags.ON_WOODLAND_EXPLORER_MAPS)) return "filled_map.mansion";
            if (feature.is(StructureTags.ON_TRIAL_CHAMBERS_MAPS)) return "filled_map.trial_chambers";
            if (feature.is(StructureTags.ON_JUNGLE_EXPLORER_MAPS)) return "filled_map.jungle_temple";
            if (feature.is(StructureTags.ON_SWAMP_EXPLORER_MAPS)) return "filled_map.swamp_hut";
            if (feature.is(StructureTags.ON_DESERT_VILLAGE_MAPS)) return "filled_map.village_desert";
            if (feature.is(StructureTags.ON_PLAINS_VILLAGE_MAPS)) return "filled_map.village_plains";
            if (feature.is(StructureTags.ON_SAVANNA_VILLAGE_MAPS)) return "filled_map.village_savanna";
            if (feature.is(StructureTags.ON_SNOWY_VILLAGE_MAPS)) return "filled_map.village_snowy";
            if (feature.is(StructureTags.ON_TAIGA_VILLAGE_MAPS)) return "filled_map.village_taiga";

            return feature.unwrapKey()
                    .map(key -> "filled_map." + key.location().getPath().toLowerCase(Locale.ROOT))
                    .orElse("filled_map.unknown");
        }
    }
}

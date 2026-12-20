package notsosig.numismaticoverhaul.mixin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import notsosig.numismaticoverhaul.NumismaticOverhaul;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Prevents VillagersTradingPlus (which also listens on data/&lt;ns&gt;/villager_trades)
 * from attempting to parse Numismatic Overhaul trade files and spamming unknown-type warnings.
 * Numismatic Overhaul loads and applies those files through its own resource listener.
 */
@Pseudo
@Mixin(targets = "com.lion.villagertradingplus.tradeoffers.TradeOfferManager", remap = false)
public class VillagerTradingPlusTradeOfferManagerMixin {

    @Inject(
            method = "deserializeJson(Lnet/minecraft/resources/ResourceLocation;Lcom/google/gson/JsonObject;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private static void numismatic$skipNumismaticTradeFiles(ResourceLocation fileId, JsonObject json, CallbackInfo ci) {
        if (fileId != null && NumismaticOverhaul.MODID.equals(fileId.getNamespace())) {
            ci.cancel();
            return;
        }
        if (numismatic$isNumismaticOnlyFile(json)) {
            ci.cancel();
        }
    }

    @Unique
    private static boolean numismatic$isNumismaticOnlyFile(JsonObject json) {
        if (json == null || !json.has("trades") || !json.get("trades").isJsonObject()) {
            return false;
        }
        boolean foundAny = false;
        JsonObject trades = json.getAsJsonObject("trades");
        for (Map.Entry<String, JsonElement> tierEntry : trades.entrySet()) {
            if (!tierEntry.getValue().isJsonArray()) {
                return false;
            }
            JsonArray arr = tierEntry.getValue().getAsJsonArray();
            for (JsonElement elem : arr) {
                if (!elem.isJsonObject()) {
                    return false;
                }
                JsonObject tradeObj = elem.getAsJsonObject();
                if (!tradeObj.has("type") || !tradeObj.get("type").isJsonPrimitive() || !tradeObj.getAsJsonPrimitive("type").isString()) {
                    return false;
                }
                ResourceLocation typeId = ResourceLocation.tryParse(tradeObj.get("type").getAsString());
                if (typeId == null || !NumismaticOverhaul.MODID.equals(typeId.getNamespace())) {
                    return false;
                }
                foundAny = true;
            }
        }
        return foundAny;
    }
}

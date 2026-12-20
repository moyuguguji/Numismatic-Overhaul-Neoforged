package notsosig.numismaticoverhaul.event;

import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import notsosig.numismaticoverhaul.client.gui.CurrencyTooltipComponent;
import notsosig.numismaticoverhaul.item.CurrencyTooltipData;

public class ClientModEvents {

    public static void onTooltip(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(CurrencyTooltipData.class, CurrencyTooltipComponent::new);
    }
}

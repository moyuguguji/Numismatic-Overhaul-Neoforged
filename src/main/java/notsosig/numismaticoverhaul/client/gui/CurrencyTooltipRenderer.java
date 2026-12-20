package notsosig.numismaticoverhaul.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import notsosig.numismaticoverhaul.item.CurrencyTooltipData;

import java.util.List;
import java.util.Optional;

public class CurrencyTooltipRenderer {

    public static void renderTooltip(long value, GuiGraphics matrices, Screen screen, Component title, int x, int y) {
        Font font = Minecraft.getInstance().font;
        if (value <= 0) {
            matrices.renderComponentTooltip(font, List.of(
                    title,
                    Component.translatable("numismaticoverhaul.empty").withStyle(ChatFormatting.GRAY)
            ), x, y);
            return;
        }

        matrices.renderTooltip(
                font,
                List.of(title),
                Optional.of(new CurrencyTooltipData(value, -1)),
                x, y
        );
    }
}

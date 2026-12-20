package notsosig.numismaticoverhaul.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import notsosig.numismaticoverhaul.currency.Currency;
import notsosig.numismaticoverhaul.item.CurrencyTooltipData;

import java.util.ArrayList;
import java.util.List;

public class CurrencyTooltipComponent implements ClientTooltipComponent {

    private static final int ICON_TEXT_OFFSET = 15;
    private static final ResourceLocation STRIKETHROUGH_SPRITE =
            ResourceLocation.fromNamespaceAndPath("minecraft", "container/villager/discount_strikethrough");

    private record Entry(Currency currency, Component text, boolean isOriginal) {}

    private final List<Entry> entries = new ArrayList<>();
    private int widthCache = -1;

    public CurrencyTooltipComponent(CurrencyTooltipData data) {
        if (data.original()[0] != -1) {
            addEntries(data.original(), true);
            entries.add(new Entry(null, Component.empty(), false));
        }
        addEntries(data.value(), false);
    }

    private void addEntries(long[] values, boolean isOriginal) {
        Currency[] currencies = Currency.values();
        for (int i = Math.min(values.length, currencies.length) - 1; i >= 0; i--) {
            if (values[i] <= 0) continue;
            entries.add(new Entry(
                    currencies[i],
                    Component.literal(String.valueOf(values[i])).withStyle(ChatFormatting.GRAY),
                    isOriginal
            ));
        }
    }

    @Override
    public int getHeight() {
        return 10 * entries.size();
    }

    @Override
    public int getWidth(Font textRenderer) {
        if (widthCache == -1) {
            int maxWidth = 0;
            for (Entry entry : entries) {
                if (entry.currency != null) {
                    int rowWidth = ICON_TEXT_OFFSET + textRenderer.width(entry.text) + 2;
                    if (rowWidth > maxWidth) maxWidth = rowWidth;
                }
            }
            widthCache = maxWidth;
        }
        return widthCache;
    }

    @Override
    public void renderText(Font pFont, int pMouseX, int pMouseY, Matrix4f pMatrix, MultiBufferSource.BufferSource pBufferSource) {
        ClientTooltipComponent.super.renderText(pFont, pMouseX, pMouseY, pMatrix, pBufferSource);
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (entry.currency == null) continue;
            pFont.drawInBatch(entry.text, pMouseX + ICON_TEXT_OFFSET, pMouseY + i * 10, -1, true, pMatrix, pBufferSource, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
    }

    @Override
    public void renderImage(Font pFont, int x, int y, GuiGraphics pGuiGraphics) {
        pGuiGraphics.pose().pushPose();
        pGuiGraphics.pose().translate(0, 0, 50);

        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            if (entry.currency == null) continue;

            if (entry.isOriginal) {
                int textWidth = Math.max(9, pFont.width(entry.text));
                pGuiGraphics.blitSprite(STRIKETHROUGH_SPRITE, x + ICON_TEXT_OFFSET, y + 3 + i * 10, textWidth, 2);
            }
            pGuiGraphics.renderItem(new ItemStack(entry.currency), x - 2, y - 4 + i * 10);
        }

        pGuiGraphics.pose().popPose();
    }
}

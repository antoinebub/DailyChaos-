package fr.dailychaos.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class WheelScreen extends Screen {
    private final String[] prizes;
    private final int selected;
    private final int duration;
    private int age;

    public WheelScreen(String[] prizes, int selected, int duration) {
        super(Component.literal("DailyChaos - Roue des récompenses"));
        this.prizes = prizes;
        this.selected = selected;
        this.duration = Math.max(60, duration);
    }

    @Override
    public void tick() {
        age++;
        if (age >= duration + 45) onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int w = this.width;
        int h = this.height;
        graphics.fill(0, 0, w, h, 0xA9000712);
        int panelW = Math.min(430, w - 24);
        int left = (w - panelW) / 2;
        int top = h / 2 - 92;
        graphics.fill(left - 3, top - 3, left + panelW + 3, top + 190, 0xFF42D9D0);
        graphics.fill(left, top, left + panelW, top + 184, 0xF5101828);
        graphics.centeredText(font, Component.literal("✦ DAILYCHAOS ✦"), w / 2, top + 12, 0xFFFFD86B);
        graphics.centeredText(font, Component.literal("ROUE DES RÉCOMPENSES"), w / 2, top + 31, 0xFFFFFFFF);

        float progress = Math.min(1.0F, age / (float) duration);
        float eased = 1.0F - (float)Math.pow(1.0F - progress, 3.0);
        int steps = Math.max(1, prizes.length);
        int moving = (int)(eased * (steps * 5 + selected));
        int centerY = top + 94;
        int cardW = Math.min(116, (panelW - 28) / 3);
        int gap = 8;
        int total = cardW * 3 + gap * 2;
        int start = w / 2 - total / 2;
        for (int i = 0; i < 3; i++) {
            int index = Math.floorMod(moving + i - 1, steps);
            int x = start + i * (cardW + gap);
            boolean focus = i == 1;
            graphics.fill(x, centerY - 22, x + cardW, centerY + 28, focus ? 0xFFFFC84A : 0xFF263B51);
            graphics.fill(x + 2, centerY - 20, x + cardW - 2, centerY + 26, focus ? 0xFF69451A : 0xFF17283A);
            graphics.centeredText(font, Component.literal(prizes[index]), x + cardW / 2, centerY - 3, focus ? 0xFFFFFFA8 : 0xFFE0EAF5);
        }
        graphics.fill(w / 2 - 2, centerY - 32, w / 2 + 2, centerY - 25, 0xFFFFE08A);
        graphics.fill(w / 2 - 2, centerY + 31, w / 2 + 2, centerY + 38, 0xFFFFE08A);

        if (age < duration) {
            graphics.centeredText(font, Component.literal("La roue ralentit..."), w / 2, top + 151, 0xFFB8D7E8);
        } else {
            graphics.centeredText(font, Component.literal("RÉCOMPENSE : " + prizes[selected]), w / 2, top + 151, 0xFFFFE078);
            graphics.centeredText(font, Component.literal("Fermeture automatique..."), w / 2, top + 168, 0xFFB8D7E8);
        }
    }
}

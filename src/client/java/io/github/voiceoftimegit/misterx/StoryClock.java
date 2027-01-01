package io.github.voiceoftimegit.misterx;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

final class StoryClock {
    // Seven segments clockwise from the top, then the center bar.
    private static final int[] DIGITS = {0x3f, 0x06, 0x5b, 0x4f, 0x66, 0x6d, 0x7d, 0x07, 0x7f, 0x6f};
    private static final int[][] BARS = {
        {1,0,5,1}, {5,1,6,5}, {5,6,6,10}, {1,10,5,11},
        {0,6,1,10}, {0,1,1,5}, {1,5,5,6}
    };
    private static final int LED = 0xffff7466;

    static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.MOB_EFFECTS,
            Identifier.fromNamespaceAndPath(MisterX.MOD_ID, "clock"), StoryClock::draw);
    }

    static int minutes(long ticks) {
        return (int) ((Math.floorMod(ticks, 24000L) + 6000) % 24000 * 60 / 1000);
    }

    private static void draw(GuiGraphicsExtractor gui) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;
        int time = minutes(client.level.getOverworldClockTime());
        time=Scenes.clock(time);
        int x = gui.guiWidth() - 48;
        int y = 5;
        for (var effect : client.player.getActiveEffects()) {
            if (effect.showIcon()) y = Math.max(y, effect.getEffect().value().isBeneficial() ? 29 : 55);
        }
        gui.fill(x, y, x+43, y+19, 0xdc433a3c);
        gui.fill(x+1, y+1, x+42, y+18, 0xf00e0a0e);
        if (SecondDay.glitch > 0) {
            gui.fill(x+5,y+9,x+17,y+10,LED);
            gui.fill(x+26,y+9,x+38,y+10,LED);
            return;
        }
        if (SecondDay.frozen > 0) time = 0;
        digit(gui, x+4, y+4, time/600);
        digit(gui, x+12, y+4, time/60%10);
        gui.fill(x+21, y+6, x+23, y+8, LED);
        gui.fill(x+21, y+11, x+23, y+13, LED);
        digit(gui, x+26, y+4, time%60/10);
        digit(gui, x+34, y+4, time%10);
    }

    private static void digit(GuiGraphicsExtractor gui, int x, int y, int value) {
        for (int i = 0; i < BARS.length; i++) {
            int[] bar = BARS[i];
            gui.fill(x+bar[0], y+bar[1], x+bar[2], y+bar[3],
                (DIGITS[value] & (1 << i)) != 0 ? LED : 0xff32191b);
        }
    }
}

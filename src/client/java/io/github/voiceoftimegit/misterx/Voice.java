package io.github.voiceoftimegit.misterx;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

enum Voice {
    X(0x82ddff), M(0xe39aff), O(0xff6868);

    final int color;
    Voice(int color) { this.color = color; }

    Component line(String text) {
        return Component.literal("<").withColor(color)
            .append(Component.literal("???????").withStyle(ChatFormatting.OBFUSCATED))
            .append("> "+text);
    }

    void say(String text) {
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(line(text));
    }
}

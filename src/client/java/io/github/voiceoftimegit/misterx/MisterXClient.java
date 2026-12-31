package io.github.voiceoftimegit.misterx;

import io.github.voiceoftimegit.misterx.mixin.ChatAccess;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public final class MisterXClient implements ClientModInitializer {
    private static final int SECOND = 20;
    private static final long FIRST_NOON = 6000;
    private boolean awaitingNoon;
    private Component announcement;
    private int maskDelay;
    private int demoTick;

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(ClientCommands.literal("misterx")
                .then(ClientCommands.literal("test").executes(context -> {
                    announce(Minecraft.getInstance());
                    return 1;
                }))
                .then(ClientCommands.literal("demo").executes(context -> {
                    demoTick = 0;
                    return 1;
                }))));
    }

    private void reset() {
        awaitingNoon = false;
        announcement = null;
        demoTick = -1;
    }

    private void announce(Minecraft client) {
        if (announcement != null) return;
        announcement = Component.literal("MisterX joined the game").withStyle(ChatFormatting.YELLOW);
        client.gui.hud.getChat().addClientSystemMessage(announcement);
        maskDelay = 2 * SECOND;
    }

    private void maskName(Minecraft client) {
        var chat = (ChatAccess) client.gui.hud.getChat();
        var messages = chat.misterx$messages();
        for (int i = 0; i < messages.size(); i++) {
            GuiMessage line = messages.get(i);
            // Match only our own message, even if identical text arrived later.
            if (line.content() != announcement) continue;
            Component masked = Component.empty().withStyle(ChatFormatting.YELLOW)
                .append(Component.literal("???????").withStyle(ChatFormatting.OBFUSCATED))
                .append(" joined the game");
            messages.set(i, new GuiMessage(line.addedTime(), masked, line.signature(), line.source(), line.tag()));
            chat.misterx$refresh();
            break;
        }
        announcement = null;
    }

    private void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null || client.isPaused()) return;

        if (announcement != null && --maskDelay == 0) maskName(client);

        // Ignore the unsynchronized zero on join and worlds already past day one.
        long age = client.level.getGameTime();
        if (age > 0 && age < FIRST_NOON) {
            awaitingNoon = true;
        } else if (awaitingNoon && age >= FIRST_NOON) {
            awaitingNoon = false;
            announce(client);
        }

        if (demoTick < 0) return;
        demoTick++;
        if (demoTick == 1) {
            player.sendSystemMessage(Component.literal("MisterX joined the game")
                .withStyle(ChatFormatting.YELLOW));
        }

        int sinceSteps = demoTick - 2 * SECOND;
        if (sinceSteps >= 0 && sinceSteps <= 24 && sinceSteps % 8 == 0) {
            double yaw = Math.toRadians(player.getYRot());
            double distance = 4.5 - sinceSteps / 8.0;
            client.level.playLocalSound(player.getX() + Math.sin(yaw) * distance,
                player.getY(), player.getZ() - Math.cos(yaw) * distance,
                SoundEvents.ZOMBIE_STEP, SoundSource.HOSTILE, 1.0F, 0.8F, false);
        }

        if (demoTick == 5 * SECOND) {
            player.sendSystemMessage(Component.literal("⟨MisterX⟩ Я тебе бачу...")
                .withStyle(ChatFormatting.DARK_RED));
            demoTick = -1;
        }
    }
}

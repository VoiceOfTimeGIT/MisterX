package io.github.voiceoftimegit.misterx;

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
    private int elapsed = -1;
    private boolean testing;

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> start(false));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> elapsed = -1);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(ClientCommands.literal("misterx")
                .then(ClientCommands.literal("test").executes(context -> {
                    start(true);
                    return 1;
                }))));
    }

    private void start(boolean accelerated) {
        testing = accelerated;
        elapsed = 0;
    }

    private void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (elapsed < 0 || player == null || client.level == null || client.isPaused()) {
            return;
        }

        elapsed++;
        if (elapsed == (testing ? 1 : 10 * SECOND)) {
            player.sendSystemMessage(Component.literal("MisterX joined the game")
                .withStyle(ChatFormatting.YELLOW));
        }

        int sinceSteps = elapsed - (testing ? 2 : 30) * SECOND;
        if (sinceSteps >= 0 && sinceSteps <= 24 && sinceSteps % 8 == 0) {
            double yaw = Math.toRadians(player.getYRot());
            double distance = 4.5 - sinceSteps / 8.0;
            client.level.playLocalSound(player.getX() + Math.sin(yaw) * distance,
                player.getY(), player.getZ() - Math.cos(yaw) * distance,
                SoundEvents.ZOMBIE_STEP, SoundSource.HOSTILE, 1.0F, 0.8F, false);
        }

        if (elapsed == (testing ? 5 : 45) * SECOND) {
            player.sendSystemMessage(Component.literal("⟨MisterX⟩ Я тебе бачу...")
                .withStyle(ChatFormatting.DARK_RED));
            elapsed = -1;
        }
    }
}

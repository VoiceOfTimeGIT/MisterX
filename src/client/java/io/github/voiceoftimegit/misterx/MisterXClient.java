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
    private final Watcher watcher = new Watcher();
    private final Haunting audio = new Haunting();
    private Component greeting;
    private int greetingDelay;
    private Component announcement;
    private int maskDelay;
    private int demoTick;
    private int previewTick;

    @Override
    public void onInitializeClient() {
        StoryClock.register();
        Reader.register();
        new SecondDay(audio);
        new Story(this::scene);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            reset();
            client.getSoundManager().addListener(audio);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) ->
            dispatcher.register(ClientCommands.literal("misterx")
                .then(ClientCommands.literal("hospital").executes(context -> {
                    Minecraft mc = Minecraft.getInstance();
                    var server = mc.getSingleplayerServer();
                    if (server == null) {
                        context.getSource().sendFeedback(Component.literal("Доступно в одиночній грі."));
                        return 0;
                    }
                    server.execute(() -> {
                        String message = Hospital.entrance(server)
                            .map(pos -> "Вхід до лікарні (Верхній світ): " + pos.toShortString())
                            .orElse("Лікарню не знайдено. Створи новий світ із модом.");
                        mc.execute(() -> {
                            if (mc.player != null && mc.getSingleplayerServer() == server)
                                mc.player.sendSystemMessage(Component.literal(message));
                        });
                    });
                    return 1;
                }))
                .then(ClientCommands.literal("voices").executes(context -> {
                    Voice.X.say("Допоможи мені.");
                    Voice.M.say("Не слухай його.");
                    Voice.O.say("Дивись мені в очі.");
                    return 1;
                }))
                .then(ClientCommands.literal("test").executes(context -> {
                    announce(Minecraft.getInstance());
                    return 1;
                }))
                .then(ClientCommands.literal("story").executes(context -> {
                    if (previewTick < 0) previewTick = 0;
                    return 1;
                }))
                .then(ClientCommands.literal("shadow").executes(context -> {
                    watcher.start(true);
                    audio.presence();
                    return 1;
                }))
                .then(ClientCommands.literal("demo").executes(context -> {
                    demoTick = 0;
                    return 1;
                }))));
    }

    private void reset() {
        Minecraft.getInstance().getSoundManager().removeListener(audio);
        audio.reset();
        watcher.clear();
        greeting = null;
        announcement = null;
        previewTick = -1;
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

    private void scene(Story.Cue cue) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        switch (cue) {
            case JOIN -> announce(mc);
            case ACTIVITY -> audio.activity();
            case WATCHER -> {
                watcher.start(false);
                audio.presence();
            }
            case SILENCE -> audio.silence();
            case DOOR -> audio.door();
            case WAKE -> {
                mc.player.sendOverlayMessage(Component.literal("Ви не можете заснути, поруч хтось є."));
                audio.footsteps(true);
            }
            case GREETING -> {
                if (greeting != null) return;
                greeting = Component.literal("<")
                    .append(Component.literal("???????").withStyle(ChatFormatting.OBFUSCATED))
                    .append("> Привіт...");
                mc.gui.hud.getChat().addClientSystemMessage(greeting);
                greetingDelay = 60;
            }
            case LEAVE -> mc.player.sendSystemMessage(Component.literal("MisterX left the game")
                .withStyle(ChatFormatting.YELLOW));
            case PRESENCE -> audio.presence();
        }
    }

    // Client-only preview: never advance the world clock or touch saved story flags.
    private void preview() {
        switch (previewTick++) {
            case 0 -> scene(Story.Cue.JOIN);
            case 60 -> audio.previewActivity();
            case 140 -> scene(Story.Cue.WATCHER);
            case 240 -> scene(Story.Cue.SILENCE);
            case 540 -> scene(Story.Cue.DOOR);
            case 660 -> scene(Story.Cue.WAKE);
            case 720 -> scene(Story.Cue.GREETING);
            case 800 -> {
                scene(Story.Cue.LEAVE);
                previewTick = -1;
            }
        }
    }

    private void tick(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null || client.level == null || client.isPaused()) return;

        if (announcement != null && --maskDelay == 0) maskName(client);

        audio.tick();
        watcher.tick(client);
        if (greeting != null && --greetingDelay == 0) {
            var chat = (ChatAccess) client.gui.hud.getChat();
            if (chat.misterx$messages().removeIf(line -> line.content() == greeting)) chat.misterx$refresh();
            greeting = null;
        }

        if (previewTick >= 0) preview();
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

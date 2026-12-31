package io.github.voiceoftimegit.misterx;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

// Only the integrated server writes these flags. Each save has its own timeline.
final class Story {
    private static final Identifier KEY = Identifier.fromNamespaceAndPath("misterx", "story");
    enum Cue { JOIN, ACTIVITY, WATCHER, SILENCE, DOOR, WAKE, GREETING, LEAVE, PRESENCE }

    private final Consumer<Cue> receiver;

    Story(Consumer<Cue> receiver) {
        this.receiver = receiver;
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void send(MinecraftServer server, Cue cue) {
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> {
            if (client.getSingleplayerServer() == server && client.player != null) receiver.accept(cue);
        });
    }

    private void tick(MinecraftServer server) {
        if (!server.isSingleplayer()) return;
        var level = server.overworld();
        long time = level.getOverworldClockTime();
        if (time < 6000 || time >= 120000) return;
        ServerPlayer player = null;
        for (var candidate : level.players()) {
            if (server.isSingleplayerOwner(candidate.nameAndId())) {
                player = candidate;
                break;
            }
        }
        if (player == null || !player.isAlive()) return;

        var storage = server.getCommandStorage();
        CompoundTag state = storage.get(KEY);
        long greetingAt = state.getLongOr("greetingAt", Long.MAX_VALUE);
        if (level.getGameTime() >= greetingAt && !state.getBooleanOr("greeting", false)) {
            state.remove("greetingAt");
            mark(server, state, "greeting", Cue.GREETING);
        }
        int day = (int) (time / 24000);
        if (day > 0) {
            // Sleeping can advance the clock straight past the departure.
            if (day == 1 && time < 25000 && state.getBooleanOr("joined", false) && !state.getBooleanOr("left", false)) {
                mark(server, state, "left", Cue.LEAVE);
            }
            if (time % 24000 >= 11000 && !state.getBooleanOr("presence"+day, false)) {
                mark(server, state, "presence"+day, Cue.PRESENCE);
            }
            return;
        }
        if (state.getBooleanOr("left", false)) return;
        if (!state.getBooleanOr("joined", false)) {
            if (time >= 7000) return;
            mark(server, state, "joined", Cue.JOIN);
        }
        if (time >= 7000 && time < 8000 && !state.getBooleanOr("activity", false)) {
            mark(server, state, "activity", Cue.ACTIVITY);
        }
        if (time >= 10000 && time < 11500 && !state.getBooleanOr("watcher", false)) {
            mark(server, state, "watcher", Cue.WATCHER);
        }
        if (time >= 13000 && time < 14500 && !state.getBooleanOr("silence", false)) {
            mark(server, state, "silence", Cue.SILENCE);
        }
        if (time >= 14500 && time < 17500 && !state.getBooleanOr("door", false)) {
            mark(server, state, "door", Cue.DOOR);
        }
        if (player.isSleeping() && time >= 12000) {
            long now = level.getGameTime();
            if (now < state.getLongOr("blockedUntil", 0L)) {
                player.stopSleepInBed(true, true);
            } else if (!state.getBooleanOr("woken", false) && player.getSleepTimer() >= 65) {
                player.stopSleepInBed(true, true);
                state.putLong("blockedUntil", now + 500);
                if (!state.getBooleanOr("greeting", false)) {
                    state.putLong("greetingAt", now + 60);
                }
                mark(server, state, "woken", Cue.WAKE);
            }
        }
        if (time >= 18000 && time < 19000 && !player.isSleeping()
                && !state.getBooleanOr("greeting", false) && !state.getBooleanOr("woken", false)) {
            mark(server, state, "greeting", Cue.GREETING);
        }
        if (time >= 23500) mark(server, state, "left", Cue.LEAVE);
    }

    private void mark(MinecraftServer server, CompoundTag state, String key, Cue cue) {
        state.putBoolean(key, true);
        server.getCommandStorage().set(KEY, state.copy());
        send(server, cue);
    }
}

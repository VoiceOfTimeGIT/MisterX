package io.github.voiceoftimegit.misterx;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class Link {
    record Event(String name, BlockPos door) implements CustomPacketPayload {
        static final Type<Event> TYPE=new Type<>(Archive.id("scene"));
        public Type<Event> type() { return TYPE; }
    }
    record Status(BlockPos door, String objective, int distance, int flags) implements CustomPacketPayload {
        static final Type<Status> TYPE=new Type<>(Archive.id("status"));
        static final int INSIDE=1, GUIDE=2, RING=4, CHASE=8, ANSWERED=16;
        boolean has(int flag) { return (flags&flag)!=0; }
        public Type<Status> type() { return TYPE; }
    }
    record Action(String name) implements CustomPacketPayload {
        static final Type<Action> TYPE=new Type<>(Archive.id("interaction"));
        public Type<Action> type() { return TYPE; }
    }

    static void register() {
        PayloadTypeRegistry.clientboundPlay().register(Event.TYPE,StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32),Event::name,BlockPos.STREAM_CODEC,Event::door,Event::new));
        PayloadTypeRegistry.clientboundPlay().register(Status.TYPE,StreamCodec.composite(
            BlockPos.STREAM_CODEC,Status::door,ByteBufCodecs.stringUtf8(128),Status::objective,
            ByteBufCodecs.VAR_INT,Status::distance,ByteBufCodecs.VAR_INT,Status::flags,Status::new));
        PayloadTypeRegistry.serverboundPlay().register(Action.TYPE,StreamCodec.composite(
            ByteBufCodecs.stringUtf8(16),Action::name,Action::new));
        ServerPlayNetworking.registerGlobalReceiver(Action.TYPE,(packet,ctx)->
            Campaign.answer(ctx.server(),ctx.player(),packet.name()));
    }

    static void send(ServerPlayer p,CustomPacketPayload packet) {
        if (ServerPlayNetworking.canSend(p,packet.type().id())) ServerPlayNetworking.send(p,packet);
    }

    static void all(MinecraftServer server,String name) {
        var event=new Event(name,Hospital.entrance(server).orElse(BlockPos.ZERO));
        for (var p:server.overworld().players()) if (p.isAlive() && !p.isSpectator()) send(p,event);
    }
}

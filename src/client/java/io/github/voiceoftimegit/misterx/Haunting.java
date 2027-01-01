package io.github.voiceoftimegit.misterx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;

final class Haunting implements SoundEventListener {
    private record Effect(int due, String id, Vec3 point, float volume, boolean flee) {}
    private static final String[] ACTIONS = {"block.wood.break", "block.wood.place",
        "block.chest.open", "block.grass.step", "entity.item.pickup"};
    private static final String[] AIR = {"distant_whisper", "dark_ambience", "breathing", "distant_echo"};
    private static final String[] ECHO = {"distorted_echo", "reverse_whisper", "tension", "presence_1"};
    private final Minecraft mc = Minecraft.getInstance();
    private final Random random = new Random();
    private final List<Effect> queue = new ArrayList<>();
    private final List<SoundInstance> fleeing = new ArrayList<>();
    private int ticks;
    private int nextEcho;
    private int silence;
    private boolean grounded;

    void reset() {
        if (silence > 0) gain(1);
        silence = ticks = nextEcho = 0;
        grounded = false;
        queue.clear();
        fleeing.clear();
    }

    private Vec3 offset(double distance, double angle) {
        return mc.player.position().add(Vec3.directionFromRotation(0, mc.player.getYRot()+(float)angle)
            .scale(distance));
    }

    private void add(int delay, String id, Vec3 pos, float volume, boolean flee) {
        queue.add(new Effect(ticks+delay, id, pos, volume, flee));
    }

    void previewActivity() {
        Vec3 pos = offset(7, 145);
        add(0, "block.wood.break", pos, .86f, true);
        add(10, "misterx:distant_whisper", pos, .48f, true);
        add(50, "block.wood.break", offset(6, 200), .8f, true);
    }

    void activity() {
        var actions = new ArrayList<>(List.of(ACTIONS));
        java.util.Collections.shuffle(actions, random);
        for (int i = 0; i < actions.size(); i++) {
            Vec3 pos = offset(7+random.nextInt(4), random.nextInt(360));
            int delay = i*165 + random.nextInt(35);
            add(delay, actions.get(i), pos, .86f, true);
            if (i < AIR.length) add(delay+25, "misterx:"+AIR[i], pos, .48f, true);
        }
    }

    void presence() {
        int day = (int)Math.clamp(mc.level.getOverworldClockTime()/24000+1, 1, 5);
        add(0, "misterx:presence_"+day, offset(4, 155), .18f+.08f*day, false);
    }

    private void imitate(String id) {
        long time = mc.level.getOverworldClockTime();
        if (!mc.hasSingleplayerServer() || time < 8000 || time >= 10000 || ticks < nextEcho) return;
        nextEcho = ticks + 180 + random.nextInt(140);
        int delay = 40 + random.nextInt(51);
        Vec3 pos = offset(6+random.nextInt(4), 150+random.nextInt(60));
        add(delay, id, pos, .8f, true);
        if (random.nextFloat() < .3f) add(delay+18, "misterx:"+ECHO[random.nextInt(ECHO.length)], pos, .36f, true);
    }

    @Override
    public void onPlaySound(SoundInstance sound, WeighedSoundEvents event, float range, boolean relative) {
        if (mc.player == null || mc.level == null || sound.getSource() != SoundSource.BLOCKS) return;
        String path = sound.getIdentifier().getPath();
        if (path.endsWith(".break") || path.endsWith(".place") || path.endsWith("chest.open")) {
            if (mc.player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) <= 36) {
                imitate(sound.getIdentifier().toString());
            }
        }
    }

    void quiet(int ticks) {
        silence = ticks;
        gain(0);
    }

    void silence() {
        silence = 240;
    }

    private void gain(float amount) {
        for (SoundSource source : SoundSource.values()) {
            if (source != SoundSource.PLAYERS && source != SoundSource.MASTER && source != SoundSource.UI) {
                mc.getSoundManager().updateCategoryVolume(source, amount);
            }
        }
    }

    void footsteps(boolean retreat) {
        if (retreat && silence > 0) {
            silence = 0;
            gain(1);
        }
        int count = retreat ? 6 : 3;
        for (int i = 0; i < count; i++) {
            add(i*(retreat ? 5 : 18), "block.gravel.step",
                offset(retreat ? 2+i*1.8 : 5-i*1.4, 180), .94f, false);
        }
    }

    void door() {
        BlockPos origin = mc.player.blockPosition();
        if (!mc.level.canSeeSky(origin.above())) {
            for (BlockPos pos : BlockPos.withinManhattan(origin, 9)) {
                if (mc.level.getBlockState(pos).getBlock() instanceof DoorBlock) {
                    for (int i = 0; i < 3; i++) add(i*23, "misterx:knock", Vec3.atCenterOf(pos), 1, false);
                    return;
                }
            }
        }
        for (int i = 0; i < 10; i++) add(i*10, "block.grass.step", offset(5, 120+i*36), .9f, false);
    }

    void tick() {
        ticks++;
        if (grounded && !mc.player.onGround() && mc.player.getDeltaMovement().y > .2) {
            imitate("entity.player.small_fall");
        }
        grounded = mc.player.onGround();
        if (silence > 0) {
            silence--;
            gain(Math.max(0, (silence-190)/50f));
            if (silence == 0) {
                gain(1);
                footsteps(false);
            }
        }
        var manager = mc.getSoundManager();
        fleeing.removeIf(sound -> {
            if (mc.player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) < 16) {
                manager.stop(sound);
                return true;
            }
            return !manager.isActive(sound);
        });
        for (var it = queue.iterator(); it.hasNext();) {
            Effect effect = it.next();
            Vec3 pos = effect.point();
            if (effect.flee() && mc.player.position().distanceToSqr(pos) < 16) {
                it.remove();
            } else if (effect.due() <= ticks) {
                var sound = new SimpleSoundInstance(Identifier.parse(effect.id()), SoundSource.HOSTILE,
                    effect.volume(), .96f+random.nextFloat()*.08f, RandomSource.create(), false, 0,
                    SoundInstance.Attenuation.LINEAR, pos.x, pos.y, pos.z, false);
                manager.play(sound);
                if (effect.flee()) fleeing.add(sound);
                it.remove();
            }
        }
    }
}

package io.github.voiceoftimegit.misterx;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class Archive {
    static final List<Block> FILES = new ArrayList<>();
    static final Item STABILIZER = item("stabilizer");
    static final Item INJECTOR = item("injector");
    static final Item BOTTLE = item("jagermeister");
    static final Item SERUM = item("serum");
    static final Item PHOTO = item("photo");
    static final Item KING = item("white_king");
    static final Item FAMILY=item("family"), NOTE=item("note"), BLACK=item("black_king");
    static final Item KEY=item("key"), TAPE=item("tape"), CLASS=item("class_photo"), LETTER=item("letter"), MEMORY=item("memory"), INSIDE=item("inside"), LOCKED=item("locked");
    static Block phone;
    private static final Identifier READ = id("archive");

    static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath(MisterX.MOD_ID, name);
    }

    private static Item item(String name) {
        var key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(16)));
    }

    static void register() {
        var phoneKey = ResourceKey.create(Registries.BLOCK, id("phone"));
        phone = Registry.register(BuiltInRegistries.BLOCK, phoneKey, new Telephone(BlockBehaviour.Properties.of()
            .setId(phoneKey).noCollision().noOcclusion().strength(-1,3600000).noLootTable()));
        for (int i=1; i<=15; i++) {
            var key = ResourceKey.create(Registries.BLOCK, id("file_"+i));
            var paper = new CarpetBlock(BlockBehaviour.Properties.of().setId(key)
                .noCollision().noOcclusion().strength(-1, 3600000).noLootTable());
            FILES.add(Registry.register(BuiltInRegistries.BLOCK, key, paper));
        }
    }

    // Command storage belongs to this save and persists across death and relog.
    static boolean markRead(MinecraftServer server, int index) {
        var data = server.getCommandStorage().get(READ);
        int mask = data.getIntOr("read", 0);
        if ((mask & (1 << index)) != 0) return false;
        data.putInt("read", mask | (1 << index));
        server.getCommandStorage().set(READ, data);
        return true;
    }
}

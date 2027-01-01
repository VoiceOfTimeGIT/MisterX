package io.github.voiceoftimegit.misterx;

import static net.minecraft.world.level.block.Blocks.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.*;

final class MemoryRooms {
    static final BlockPos LIFT=new BlockPos(0,-6,22);
    static final BlockPos[] FILES={new BlockPos(-7,1,4),new BlockPos(7,1,4),new BlockPos(-7,1,12),new BlockPos(7,1,12)};
    static final BlockPos RADIO=new BlockPos(-6,1,12), BOARD=new BlockPos(6,0,12);
    static final BlockPos EXIT=new BlockPos(0,0,1);
    static final BlockPos[] STOPS={new BlockPos(-6,0,4),new BlockPos(6,0,4),new BlockPos(-6,0,12),new BlockPos(9,0,20)};
    private final ServerLevel level;
    private final BlockPos base;

    MemoryRooms(ServerLevel l,BlockPos b) { level=l; base=b; }
    private void put(int x,int y,int z,Block b) {
        level.setBlock(base.offset(x,y,z),b.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    private void label(int x,int z,Direction face,String title,String subtitle) {
        var pos=base.offset(x,1,z);
        level.setBlock(pos,DARK_OAK_WALL_SIGN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,face),2);
        if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            List<Component> lines=List.of(Component.empty(),Component.literal(title),Component.literal(subtitle),Component.empty());
            sign.setText(new SignText(lines,lines,DyeColor.WHITE,true),SignTextSlot.FRONT);
            sign.setChanged();
        }
    }

    // Only excavate natural stone below the hospital. Flat worlds use an empty volume above it.
    static BlockPos build(ServerLevel l,BlockPos door,boolean school) {
        int depth=school?24:16;
        for (int n=0;n<12;n++) {
            var b=n==0?door.below(school?22:14):door.atY(l.getMaxY()-8-n*8);
            if (b.getY()-1<=l.getMinY()) continue;
            boolean free=true;
            for (var q:BlockPos.betweenClosed(b.offset(-11,-1,0),b.offset(11,4,depth))) {
                var state=l.getBlockState(q);
                if (!state.isAir() && !(n==0 && (state.is(STONE)||state.is(DEEPSLATE)||state.is(DIRT)||state.is(TUFF)
                    ||state.is(GRANITE)||state.is(ANDESITE)||state.is(DIORITE)))) { free=false; break; }
            }
            if (!free) continue;
            var rooms=new MemoryRooms(l,b);
            rooms.shell(school,depth);
            if (school) rooms.school(); else rooms.lab();
            return b;
        }
        return null;
    }
    private void shell(boolean school,int depth) {
        String[] names=school?new String[]{"2-Б","Поїздка","Хімія","Шахи","Архів","Поліцейська"}
            :new String[]{"Операційна","Камера","Нагляд","Речі Х"};
        for (int z=0;z<=depth;z++) for (int x=-11;x<=11;x++) {
            int a=Math.abs(x);
            put(x,-1,z,a==2?POLISHED_BLACKSTONE:school?SPRUCE_PLANKS:SMOOTH_STONE);
            for (int y=0;y<4;y++) {
                boolean wall=z==0||z==depth||a==11||a>3 && z%8==0||a==3 && !(z%8==4 && y<3);
                Block block=y<2?(school?CONCRETE.green():CONCRETE.cyan()):CONCRETE.lightGray();
                if (a==11 && y>0 && y<3 && z%8>=2 && z%8<=6) block=STAINED_GLASS.gray();
                put(x,y,z,wall?block:AIR);
            }
            put(x,4,z,(a==0||a==7)&&z%4<2?SEA_LANTERN:DEEPSLATE_TILES);
        }
        for (int i=0;i<names.length;i++) {
            int side=i%2==0?-1:1,z=i/2*8+4;
            label(side*2,z-1,side<0?Direction.EAST:Direction.WEST,names[i],school?"Спогад":"B07");
            for (int x=5;x<=9;x++) put(side*x,0,z,school?DARK_OAK_PLANKS:SMOOTH_QUARTZ);
            put(side*10,0,z-2,BOOKSHELF);
            put(side*10,1,z-2,BOOKSHELF);
            put(side*10,2,z-2,POTTED_FERN);
            for (int x:new int[]{5,8}) put(side*x,0,z+1,SPRUCE_STAIRS);
        }
        for (int z=2;z<depth;z+=4) for (int side:new int[]{-1,1}) {
            if (z%8==2) {
                put(side*2,0,z,school?BARREL:IRON_BLOCK);
                put(side*2,1,z,school?POTTED_FERN:SOUL_LANTERN);
            } else {
                put(side*2,0,z,school?SPRUCE_STAIRS:POLISHED_ANDESITE_STAIRS);
                put(side*2,2,z,school?BOOKSHELF:IRON_TRAPDOOR);
            }
        }
        for (int z=1;z<depth;z++) put(0,-1,z,school?DARK_OAK_PLANKS:CONCRETE.red());
        put(0,0,1,LODESTONE);
        label(0,1,Direction.SOUTH,school?"ВИХІД":"ЛІФТ","ПКМ");
    }
    private void lab() {
        for (int i=0;i<4;i++) {
            var f=FILES[i];
            put(f.getX(),1,f.getZ(),Archive.FILES.get(11+i));
        }
        for (int x:new int[]{-9,-7,-5}) {
            put(x,0,6,QUARTZ_STAIRS);
            put(x,1,7,IRON_TRAPDOOR);
            put(x,3,6,SEA_LANTERN);
            put(x,1,10,CONCRETE.black());
            put(x,0,10,IRON_BLOCK);
            put(x,1,9,STAINED_GLASS.lime());
        }
        for (int x=5;x<=10;x++) for (int y=0;y<4;y++) {
            if ((x==7||x==8) && y<2) continue;
            put(x,y,6,y==0||y==3?IRON_BLOCK:STAINED_GLASS.lightBlue());
        }
        put(8,0,7,REDSTONE_WIRE);
        put(7,0,5,REDSTONE_WIRE);
        put(-6,1,12,JUKEBOX);
        put(6,0,12,CHISELED_QUARTZ_BLOCK);
        put(8,1,12,FLOWER_POT);
        put(6,1,10,SKELETON_SKULL);
        label(6,9,Direction.SOUTH,"ХІД БІЛИХ","Мат за хід");
    }
    private void school() {
        for (int z:new int[]{4,12}) {
            for (int x=-9;x<=-5;x++) for (int y=1;y<=2;y++) put(x,y,z-3,CONCRETE.green());
            for (int x:new int[]{-9,-6}) {
                put(x,0,z+2,OAK_PLANKS);
                put(x,0,z+3,OAK_STAIRS);
            }
        }
        for (int x=5;x<=9;x++) put(x,0,6,WOOL.white());
        put(9,0,6,WOOL.red());
        put(7,1,4,Archive.phone);
        label(7,1,Direction.SOUTH,"МАМА ВСЕ","ВИРІШИТЬ");
        label(-7,10,Direction.SOUTH,"=^.^=","Кіт на хімії");
        put(-6,0,4,CHISELED_QUARTZ_BLOCK);
        put(6,0,4,NOTE_BLOCK);
        put(-6,0,12,CAULDRON);
        put(-8,1,12,BREWING_STAND);
        put(-9,1,12,FLOWER_POT);
        for (int x=5;x<=8;x++) for (int z=11;z<=14;z++)
            put(x,0,z,(x+z)%2==0?POLISHED_BLACKSTONE:QUARTZ_BLOCK);
        for (int x:new int[]{5,8}) put(x,1,13,x==5?DYED_CANDLE.black():DYED_CANDLE.white());
        for (int z=18;z<=22;z++) put(-9,0,z,BOOKSHELF);
        put(9,0,20,GOLD_BLOCK);
        put(7,1,20,LECTERN);
        for (int x=5;x<=9;x++) put(x,1,23,TINTED_GLASS);
        gate(false);
    }
    void flicker(boolean dark) {
        for (int z:new int[]{4,12,20}) {
            var lamp=base.offset(0,4,z);
            if (level.getBlockState(lamp).is(dark?SEA_LANTERN:DEEPSLATE_TILES))
                put(0,4,z,dark?DEEPSLATE_TILES:SEA_LANTERN);
        }
    }
    void gate(boolean open) {
        for (int y=0;y<3;y++) put(3,y,20,open?AIR:IRON_BARS);
    }
    void alarm(boolean on) {
        for (int z=1;z<16;z+=4) put(0,4,z,on?SHROOMLIGHT:SEA_LANTERN);
        for (int y=0;y<=2;y++) put(-3,y,4,on?IRON_BARS:AIR);
    }
}

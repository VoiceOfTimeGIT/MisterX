package io.github.voiceoftimegit.misterx;

import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;


// Local origin is the center of the entrance floor. Positive Z leads into the building.
final class HospitalBuilding {
    private final ServerLevel level;
    private final BlockPos origin;
    private final Random wear;
    private final int approach;
    private static final Block TRIM = CONCRETE.cyan();
    private static final Block WALL = CONCRETE.lightGray();
    private static final Block DARK = DEEPSLATE_TILES;
    private static final Block TILE = SMOOTH_STONE;

    HospitalBuilding(ServerLevel level, BlockPos origin) {
        this.level = level;
        this.origin = origin;
        approach = Hospital.terrain(level,origin.getX(),origin.getZ()-8)-origin.getY();
        wear = new Random(origin.asLong());
    }

    private void put(int x, int y, int z, BlockState state) {
        level.setBlock(origin.offset(x,y,z), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void put(int x, int y, int z, Block block) {
        put(x,y,z,block.defaultBlockState());
    }

    private void box(int x, int y, int z, int endX, int endY, int endZ, Block block) {
        for (int i=Math.min(x,endX); i<=Math.max(x,endX); i++)
            for (int k=z; k<=endZ; k++)
                for (int j=y; j<=endY; j++) put(i,j,k,block);
    }

    private void face(int x, int y, int z, Block block, Direction direction) {
        put(x,y,z,block.defaultBlockState().setValue(HORIZONTAL_FACING,direction));
    }

    private void sign(int x, int y, int z, Direction facing, String number, String title) {
        face(x,y,z,DARK_OAK_WALL_SIGN,facing);
        if (level.getBlockEntity(origin.offset(x,y,z)) instanceof SignBlockEntity sign) {
            List<Component> lines = List.of(Component.empty(),Component.literal(number),
                Component.literal(title),Component.empty());
            sign.setText(new SignText(lines,lines,DyeColor.WHITE,true),SignTextSlot.FRONT);
            sign.setChanged();
        }
    }

    void build() {
        foundation();
        for (int y : new int[]{-6,0,6}) storey(y);
        stairs(-6,1);
        stairs(0,-2);
        facade();
        garden();
        furnishings();
    }

    private Block stone() {
        return switch (wear.nextInt(10)) {
            case 0,1 -> MOSSY_STONE_BRICKS;
            case 2 -> CRACKED_STONE_BRICKS;
            default -> STONE_BRICKS;
        };
    }

    private void foundation() {
        for (int x=-20;x<=20;x++) for (int z=-12;z<=26;z++) {
            if (z < -4 && Math.abs(x)>6) continue;
            int height = Hospital.terrain(level,origin.getX()+x,origin.getZ()+z)-origin.getY();
            int top = z < -4 ? approach : -1;
            for (int y=Math.max(level.getMinY()-origin.getY(),Math.max(-18,height));y<=top;y++) put(x,y,z,stone());
            for (int y=top+1;y<=18;y++) {
                if (!level.isEmptyBlock(origin.offset(x,y,z))) put(x,y,z,AIR);
            }
        }
        box(-18,-6,0,18,-1,24,AIR);
    }

    private void storey(int y) {
        Block lower = y<0 ? TUFF_BRICKS : TRIM;
        for (int x=-18;x<=18;x++) for (int z=0;z<=24;z++) {
            int a = Math.abs(x);
            boolean boundary = a==18 || z==0 || z==24;
            boolean partition = a==4 || (a>4 && z%8==0);
            Block tile = y<0 ? POLISHED_ANDESITE : TILE;
            if (a==3 || (a>4 && (x+z)%5==0)) tile = ANDESITE;
            put(x,y,z,tile);
            if (y==6) put(x,12,z,DARK);
            if (boundary || partition) {
                for (int h=1;h<=5;h++) {
                    Block material = h<=2 ? lower : WALL;
                    if (boundary && (y<0 || h==5)) material=stone();
                    if (wear.nextInt(18)==0) material=ANDESITE;
                    put(x,y+h,z,material);
                }
            }
        }
        for (int side : new int[]{-1,1}) {
            for (int z : new int[]{4,12,20}) {
                int x=side*4;
                box(x,y+1,z-1,x,y+3,z,AIR);
                box(x,y+4,z-1,x,y+4,z,DARK);
                box(x,y+2,z+2,x,y+3,z+2,STAINED_GLASS.gray());
                if (y>=0) box(side*18,y+2,z-2,side*18,y+4,z+1,STAINED_GLASS.lightBlue());
                for (int lamp : new int[]{8,14}) {
                    put(side*lamp,y+5,z,SEA_LANTERN);
                    put(side*lamp,y+5,z+1,SEA_LANTERN);
                }
                if (wear.nextBoolean()) put(side*17,y+5,z-3,COBWEB);
            }
        }
        for (int z=2;z<24;z+=5) {
            put(0,y+5,z,SEA_LANTERN);
            put(0,y+5,z+1,SEA_LANTERN);
        }
    }

    // Each flight rises southward, leaving a two-block landing behind the last step.
    private void stairs(int y, int x) {
        for (int i=0;i<6;i++) {
            int z=16+i;
            for (int dx=0;dx<2;dx++) {
                put(x+dx,y+6,z,AIR);
                box(x+dx,y+1,z,x+dx,y+i,z,POLISHED_ANDESITE);
                face(x+dx,y+i+1,z,STONE_BRICK_STAIRS,Direction.SOUTH);
            }
        }
    }

    private void facade() {
        for (int side : new int[]{-1,1}) {
            for (int z : new int[]{0,24}) {
                for (int x=5;x<=17;x++) {
                    if ((x-5)%5<3) {
                        for (int y : new int[]{2,8}) {
                            box(side*x,y,z,side*x,y+2,z,STAINED_GLASS.lightBlue());
                            put(side*x,y-1,z==0?-1:25,stone());
                            if (wear.nextInt(6)==0) put(side*x,y+1,z,TINTED_GLASS);
                        }
                    }
                }
                for (int x : new int[]{4,8,13,18}) {
                    box(side*x,0,z==0?-1:25,side*x,12,z==0?-1:25,POLISHED_ANDESITE);
                    put(side*x,13,z==0?-1:25,CHISELED_STONE_BRICKS);
                }
            }
            for (int z : new int[]{0,8,16,24}) box(side*19,0,z,side*19,12,z,stone());
            box(side*3,0,-4,side*3,4,-4,POLISHED_ANDESITE);
            put(side*3,1,-5,SOUL_WALL_TORCH.defaultBlockState().setValue(HORIZONTAL_FACING,Direction.NORTH));
            box(side*18,13,0,side*18,13,24,STONE_BRICK_SLAB);
            box(side*7,13,12,side*10,14,15,IRON_BLOCK);
            box(side*7,14,11,side*10,14,11,DARK);
        }
        for (int z : new int[]{-1,25}) {
            box(-19,6,z,19,6,z,DARK);
            box(-19,12,z,19,12,z,DARK);
            box(-18,13,z,18,13,z,STONE_BRICK_SLAB);
        }
        box(-4,5,-4,4,5,-1,DARK);
        box(-4,6,-4,4,6,-2,STONE_BRICK_SLAB);
        box(-1,5,-3,1,5,-3,SEA_LANTERN);
        box(-3,7,-1,3,15,-1,TRIM);
        box(-4,15,-1,4,15,2,DARK);
        box(-3,16,-1,3,16,2,DEEPSLATE_TILE_SLAB);
        box(-2,9,-2,2,13,-2,CONCRETE.red());
        box(-1,11,-2,1,11,-2,SEA_LANTERN);
        box(0,10,-2,0,12,-2,SEA_LANTERN);
        box(-2,1,0,2,3,0,STAINED_GLASS.gray());
        box(-1,1,0,1,3,0,AIR);
        sign(0,4,-1,Direction.NORTH,"ЛІКАРНЯ","№ 29");
        int ground = approach;
        for (int z=-12;z<=-1;z++) {
            int y=Math.max(ground, z+5);
            y=Math.min(0,y);
            for (int x=-3;x<=3;x++) {
                box(x,ground,z,x,y-1,z,STONE_BRICKS);
                if (z<=-5 && z+5>ground) face(x,y,z,STONE_BRICK_STAIRS,Direction.SOUTH);
                else if (z<=-5 || Math.abs(x)<3 || z!=-4) put(x,y,z,POLISHED_ANDESITE);
            }
        }
        for (int x : new int[]{-5,5}) {
            box(x,ground,-10,x,ground+2,-10,DARK);
            put(x,ground+3,-10,SOUL_LANTERN);
        }
    }

    private void garden() {
        var leaves = DARK_OAK_LEAVES.defaultBlockState().setValue(PERSISTENT,true);
        var rail = IRON_BARS.defaultBlockState().setValue(EAST,true).setValue(WEST,true);
        for (int side : new int[]{-1,1}) {
            for (int i=5;i<=19;i++) {
                int x=side*i;
                put(x,0,-4,stone());
                if (i%5==0 || i==19) {
                    put(x,1,-4,DARK);
                    put(x,2,-4,SOUL_LANTERN);
                } else if (i!=12) put(x,1,-4,rail);
                put(x,0,-3,MOSS_BLOCK);
                if (wear.nextInt(4)!=0) put(x,1,-3,leaves);
                if (i==8 || i==13 || i==18) {
                    for (int y=1;y<=3;y++) put(x,y,-2,leaves);
                    put(x-side,2,-2,leaves);
                }
                if (i==9 || i==16) put(x,1,-2,COBWEB);
            }
            for (int z=-9;z<-4;z++) {
                put(side*5,approach+1,z,IRON_BARS.defaultBlockState()
                    .setValue(NORTH,true).setValue(SOUTH,true));
            }
        }
    }

    private void bed(int x, int y, int z, Direction facing, Block color) {
        var state = color.defaultBlockState().setValue(HORIZONTAL_FACING, facing);
        put(x,y+1,z,state.setValue(BED_PART, BedPart.FOOT));
        put(x+facing.getStepX(),y+1,z+facing.getStepZ(),state.setValue(BED_PART,BedPart.HEAD));
    }

    private void desk(int x, int y, int z) {
        box(x,y+1,z-2,x,y+1,z+2,DARK_OAK_PLANKS);
        put(x,y+2,z-2,LANTERN);
        put(x,y+2,z+2,POTTED_DEAD_BUSH);
        face(x+2,y+1,z,SPRUCE_STAIRS,Direction.EAST);
        face(x-2,y+1,z,SPRUCE_STAIRS,Direction.WEST);
        put(x,y+2,z-1,HEAVY_WEIGHTED_PRESSURE_PLATE);
    }

    private void counter(int x, int y, int z) {
        box(x,y+1,z-2,x,y+1,z+2,QUARTZ_BRICKS);
        put(x,y+1,z,WATER_CAULDRON.defaultBlockState().setValue(LEVEL_CAULDRON,2));
        put(x,y+2,z-1,BREWING_STAND.defaultBlockState().setValue(HAS_BOTTLE_0,true).setValue(HAS_BOTTLE_2,true));
        put(x,y+2,z+2,FLOWER_POT);
        box(x,y+3,z-2,x,y+3,z+2,IRON_BLOCK);
    }

    private void ward(int sign, int y, int z) {
        for (int x : new int[]{8,12,16}) {
            bed(sign*x,y,z-1,Direction.NORTH,BED.white());
            put(sign*(x-1),y+1,z-2,BARREL);
            put(sign*(x-1),y+2,z-2,x==12?POTTED_POPPY:FLOWER_POT);
            box(sign*x,y+1,z+2,sign*x,y+3,z+2,IRON_BLOCK);
            if (x!=16) {
                box(sign*(x+2),y+1,z-3,sign*(x+2),y+3,z-1,WOOL.cyan());
                box(sign*(x+2),y+4,z-3,sign*(x+2),y+4,z-1,POLISHED_ANDESITE_SLAB);
            }
        }
    }

    private void bars(int x, int y, int z) {
        for (int dz=-3;dz<=3;dz++) {
            for (int h=1;h<=4;h++) {
                if (dz==0 && h<=2) continue;
                put(x,y+h,z+dz,IRON_BARS.defaultBlockState()
                    .setValue(NORTH,true).setValue(SOUTH,true));
            }
        }
    }

    private void theatre(int x, int z) {
        int y=-6;
        box(x-1,y+1,z,x+1,y+1,z,SMOOTH_QUARTZ);
        put(x,y+2,z,CARPET.red());
        box(x,y+4,z,x,y+5,z,IRON_CHAIN);
        put(x,y+3,z,SEA_LANTERN);
        put(x+2,y+1,z,CAULDRON);
        put(x-2,y+1,z,IRON_BLOCK);
        put(x-2,y+2,z,BREWING_STAND);
        put(x-1,y+1,z+1,REDSTONE_WIRE);
        put(x+1,y+1,z+2,COBWEB);
    }

    private void stock(int x, int y, int z, net.minecraft.world.item.Item item, int count) {
        if (level.getBlockEntity(origin.offset(x,y,z)) instanceof net.minecraft.world.Container container) {
            for (int i=0; i<count; i++) container.setItem(11+i*2, new net.minecraft.world.item.ItemStack(item));
        }
    }

    private void furnishings() {
        String[][] names = {
            {"Лабораторія","Склад","Процедурна","Спостереження","Ізолятор М","Ізолятор О"},
            {"Реєстратура","Приймальня","Палата 1","Палата 2","Шахова кімната","Пост медсестри"},
            {"Психотерапія","Архів","Палата 3","Ізолятор","Головний лікар","Справи пацієнтів"}
        };
        for (int floor=0;floor<3;floor++) {
            int y=6*floor-6;
            for (int n=0;n<6;n++) {
                int z=4+8*(n/2);
                boolean left=n%2==0;
                sign(left?-3:3,y+3,z+1,left?Direction.EAST:Direction.WEST,
                    (floor==0?"B":Integer.toString(floor))+"0"+(n+1),names[floor][n]);
            }
            for (int z=2;z<=14;z++) {
                if (z%5!=0) put(0,y,z, y<0?CONCRETE.red():TRIM);
            }
            for (int x : new int[]{-2,2}) {
                put(x,y+1,23,CAULDRON);
                put(x,y+2,23,POTTED_DEAD_BUSH);
            }
        }
        sign(-3,2,14,Direction.EAST,"↑ 2","Архів");
        sign(3,2,14,Direction.WEST,"↓ B","Лабораторія");

        // Reception, waiting area, wards and the unfinished chess game.
        desk(-10,0,4);
        put(-10,2,4,Archive.phone);
        box(-17,1,2,-17,3,6,BOOKSHELF);
        box(-4,2,5,-4,3,7,GLASS);
        box(-5,1,5,-5,1,7,SPRUCE_PLANKS);
        for (int x=7;x<=15;x+=4) {
            for (int dx=0;dx<3;dx++) {
                face(x+dx,1,1,SPRUCE_STAIRS,Direction.NORTH);
                face(x+dx,1,7,SPRUCE_STAIRS,Direction.SOUTH);
            }
        }
        put(16,1,4,CAULDRON);
        put(16,2,4,POTTED_FERN);
        ward(-1,0,12);
        ward(1,0,12);
        for (int x=-14;x<=-11;x++) for (int z=18;z<=21;z++) {
            put(x,1,z,(x+z)%2==0?POLISHED_BLACKSTONE:QUARTZ_BLOCK);
        }
        for (int z=18;z<=21;z++) {
            if (z!=20) put(-14,2,z,DYED_CANDLE.black());
            if (z!=19) put(-11,2,z,DYED_CANDLE.white());
        }
        put(-13,2,20,DYED_CANDLE.black());
        put(-12,2,19,DYED_CANDLE.white());
        face(-16,1,20,SPRUCE_STAIRS,Direction.WEST);
        face(-9,1,20,SPRUCE_STAIRS,Direction.EAST);
        counter(17,0,20);
        desk(10,0,20);

        // Upper floor. Leave three clear blocks on the director's desk for case files.
        desk(-12,6,4);
        bed(-8,6,6,Direction.WEST,BED.green());
        for (int z : new int[]{4,20}) {
            for (int x : new int[]{8,11,14,17}) {
                box(x,7,z-3,x,10,z-1,BOOKSHELF);
                box(x,7,z+1,x,9,z+3,z==4?BOOKSHELF:BARREL);
            }
            put(15,10,z+1,COBWEB);
        }
        ward(-1,6,12);
        bars(10,6,12);
        bed(15,6,13,Direction.EAST,BED.lightGray());
        put(16,7,10,CAULDRON);
        desk(-12,6,20);
        box(-17,7,17,-17,10,23,BOOKSHELF);
        box(-15,7,17,-14,8,17,BARREL);
        put(-14,9,17,SKELETON_SKULL);
        box(-11,7,19,-9,7,21,CARPET.red());
        box(-11,7,19,-11,7,22,DARK_OAK_PLANKS);
        put(-10,7,20,AIR);
        for (int i=0;i<8;i++) put(-12+i%2,8,19+i/2,Archive.FILES.get(i));
        stock(-11,7,10,Archive.BOTTLE,3);

        // Underground treatment wing.
        counter(-17,-6,4);
        counter(-9,-6,4);
        for (int z : new int[]{2,6}) box(8,-5,z,16,-4,z,BARREL);
        counter(-17,-6,12);
        theatre(-11,12);
        put(-7,-5,14,LECTERN);
        put(-8,-5,14,SMOOTH_QUARTZ);
        put(-8,-4,14,Archive.FILES.get(8));
        put(-9,-5,6,BARREL);
        stock(-9,-5,6,Archive.STABILIZER,3);
        stock(8,-5,2,Archive.INJECTOR,3);
        desk(12,-6,12);
        box(6,-4,16,16,-3,16,STAINED_GLASS.gray());
        for (int side : new int[]{-1,1}) {
            bars(side*11,-6,20);
            bed(side*15,-6,21,side<0?Direction.WEST:Direction.EAST,BED.red());
            put(side*16,-5,18,CAULDRON);
            put(side*13,-5,18,SKELETON_SKULL);
            put(side*9,-5,22,SOUL_LANTERN);
        }
    }
    void age() {
        String[][] notes={{"МАМО,","ПЕРЕСТАНЬ"},{"ВІН","ДИВИТЬСЯ"},{"НАС ТРОЄ",""},{"Я ДОСІ ТУТ",""},{"НЕ ДАЙ ЇМ","НОВЕ ТІЛО"}};
        for (int i=0;i<notes.length;i++) {
            int z=2+i*4;
            if (level.isEmptyBlock(origin.offset(-3,-4,z)) && level.getBlockState(origin.offset(-4,-4,z)).isSolid())
                sign(-3,-4,z,Direction.EAST,notes[i][0],notes[i][1]);
            if (level.isEmptyBlock(origin.offset(2,-2,z))) put(2,-2,z,COBWEB);
            if (level.isEmptyBlock(origin.offset(i%2,-5,z))) put(i%2,-5,z,CARPET.black());
        }
        for (int z:new int[]{2,3,12,13,22,23})
            if (level.getBlockState(origin.offset(0,-1,z)).is(SEA_LANTERN)) put(0,-1,z,DARK);
        if (level.getBlockState(origin.offset(-12,2,19)).is(DYED_CANDLE.white()) && level.isEmptyBlock(origin.offset(-12,2,20))) {
            put(-12,2,19,AIR);
            put(-12,2,20,DYED_CANDLE.white());
        }
        for (int i=9;i<=10;i++) {
            var pos=ThirdDay.file(origin.above(),i);
            if (level.isEmptyBlock(pos) && level.isEmptyBlock(pos.below())) {
                level.setBlockAndUpdate(pos.below(),SMOOTH_QUARTZ.defaultBlockState());
                level.setBlockAndUpdate(pos,Archive.FILES.get(i).defaultBlockState());
            }
        }
        for (int x=12;x<=14;x++) {
            var tile=origin.offset(x,-5,19);
            if (level.isEmptyBlock(tile)) level.setBlockAndUpdate(tile,(x==13?POLISHED_BLACKSTONE:QUARTZ_BLOCK).defaultBlockState());
        }
    }
}

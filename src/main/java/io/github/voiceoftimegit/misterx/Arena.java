package io.github.voiceoftimegit.misterx;

import static net.minecraft.world.level.block.Blocks.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

final class Arena {
    static BlockPos build(ServerLevel l,BlockPos door) {
        for(int dx:new int[]{80,-80,144,-144}) {
            var b=door.offset(dx,0,0).atY(l.getMaxY()-14);
            if (!l.getWorldBorder().isWithinBounds(b.offset(-18,0,-18)) ||
                !l.getWorldBorder().isWithinBounds(b.offset(18,0,18))) continue;
            boolean clear=true;
            for(var q:BlockPos.betweenClosed(b.offset(-18,-1,-18),b.offset(18,12,18)))
                if(!l.isEmptyBlock(q)) { clear=false; break; }
            if(!clear) continue;
            for(int x=-18;x<=18;x++) for(int z=-18;z<=18;z++) {
                int r=(int)Math.round(Math.hypot(x,z));
                if(r>18) continue;
                boolean spoke=x*z==0||Math.abs(x)==Math.abs(z);
                boolean tile=(Math.floorDiv(x+1,3)+Math.floorDiv(z+1,3))%2==0;
                for(int y=-1;y<=12;y++) {
                    var block=y==-1 ? r==16||r==6 ? SEA_LANTERN : r==12||r==2 ? GOLD_BLOCK :
                        tile?POLISHED_DEEPSLATE:SMOOTH_BASALT :
                        y==12 ? r==4||r==14||spoke ? SEA_LANTERN : BLACKSTONE :
                        r>=17 ? spoke ? y%4==1?SHROOMLIGHT:CHISELED_POLISHED_BLACKSTONE :
                        y==0||y==10 ? CRYING_OBSIDIAN : y==5 ? RED_NETHER_BRICKS:DEEPSLATE_TILES :
                        r==16&&spoke ? y==3||y==8?SEA_LANTERN:POLISHED_BLACKSTONE_BRICKS :
                        y>8&&r+y>=26 ? POLISHED_BLACKSTONE_BRICKS : null;
                    if(block!=null) l.setBlock(b.offset(x,y,z),block.defaultBlockState(),2);
                }
            }
            return b;
        }
        return null;
    }

    static BlockPos gate(ServerLevel l,BlockPos door) {
        for(int z=8;z<=16;z++) {
            var b=door.offset(0,0,z);
            boolean clear=true;
            for(var q:BlockPos.betweenClosed(b.offset(-1,0,0),b.offset(1,3,0)))
                if(!l.isEmptyBlock(q)) { clear=false; break; }
            if(!clear) continue;
            for(int x=-1;x<=1;x++) for(int y=0;y<4;y++)
                l.setBlockAndUpdate(b.offset(x,y,0),(x==0&&y<3?TINTED_GLASS:CRYING_OBSIDIAN).defaultBlockState());
            return b;
        }
        return null;
    }
}

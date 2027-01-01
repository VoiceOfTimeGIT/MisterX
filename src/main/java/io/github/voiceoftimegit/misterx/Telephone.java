package io.github.voiceoftimegit.misterx;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

final class Telephone extends Block {
    static final BooleanProperty LIFTED = BooleanProperty.create("lifted");

    Telephone(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIFTED,false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(LIFTED);
    }
}

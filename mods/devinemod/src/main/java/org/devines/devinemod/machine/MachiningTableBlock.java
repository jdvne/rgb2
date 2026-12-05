package org.devines.devinemod.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockWithEntity;
import org.devines.devinemod.ModBlocks;

public class MachiningTableBlock extends MachineBlock {
	public static final MapCodec<MachiningTableBlock> CODEC = createCodec(MachiningTableBlock::new);

	public MachiningTableBlock(Settings settings) {
		super(settings, () -> ModBlocks.MACHINING_TABLE_BE);
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
}

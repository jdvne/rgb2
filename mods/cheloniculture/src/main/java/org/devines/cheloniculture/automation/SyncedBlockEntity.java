package org.devines.cheloniculture.automation;

import com.mojang.serialization.Codec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** Block entity whose NBT is mirrored to clients (so renderers can draw the turtles inside). */
public abstract class SyncedBlockEntity extends BlockEntity {
	protected SyncedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

	protected void sync() {
		markDirty();
		if (world != null && !world.isClient) world.updateListeners(pos, getCachedState(), getCachedState(), Block.NOTIFY_LISTENERS);
	}

	@Override
	public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }

	@Override
	public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) { return createNbt(registries); }

	static <T> void putList(NbtCompound nbt, String key, Codec<T> codec, List<T> list, RegistryWrapper.WrapperLookup registries) {
		nbt.put(key, codec.listOf().encodeStart(registries.getOps(NbtOps.INSTANCE), list).getOrThrow());
	}

	static <T> List<T> getList(NbtCompound nbt, String key, Codec<T> codec, RegistryWrapper.WrapperLookup registries) {
		NbtElement e = nbt.get(key);
		if (e == null) return new ArrayList<>();
		return new ArrayList<>(codec.listOf().parse(registries.getOps(NbtOps.INSTANCE), e).result().orElse(List.of()));
	}
}

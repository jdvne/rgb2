package org.devines.syn_paratech_rubies.mixin;

import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.rubies.power.CopperEnergySink;
import org.spongepowered.asm.mixin.Mixin;

/** Paratech machines take SPU from copper wire, one for one as RF. */
@Mixin(value = MachineBlockEntity.class, remap = false)
public abstract class MachineBlockEntityMixin implements CopperEnergySink {
	private MachineBlockEntity self() { return (MachineBlockEntity) (Object) this; }

	@Override public boolean canReceiveCopperEnergy() { return self().accepts(false) && self().getEnergy() < self().getMaxEnergy(); }
	@Override public void receiveCopperEnergy(int amount) { self().receive(amount); }
	@Override public boolean isBuffer() { return self().role() == MachineBlockEntity.Role.BUFFER; }
}

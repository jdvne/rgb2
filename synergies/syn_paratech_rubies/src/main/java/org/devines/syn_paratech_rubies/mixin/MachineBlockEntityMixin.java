package org.devines.syn_paratech_rubies.mixin;

import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.power.Power;
import org.devines.rubies.power.CopperEnergySink;
import org.spongepowered.asm.mixin.Mixin;

/** Paratech machines take power from copper wire: RF for RF, and only what they have room for. */
@Mixin(value = MachineBlockEntity.class, remap = false)
public abstract class MachineBlockEntityMixin implements CopperEnergySink {
	private MachineBlockEntity self() { return (MachineBlockEntity) (Object) this; }

	@Override public int receiveCopperEnergy(int amount) { return self().accepts(Power.flow().fromBuffer()) ? self().receive(amount) : 0; }
	@Override public boolean isBuffer() { return self().role() == MachineBlockEntity.Role.BUFFER; }
}

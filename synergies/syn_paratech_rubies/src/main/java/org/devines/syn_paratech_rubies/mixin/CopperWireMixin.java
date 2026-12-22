package org.devines.syn_paratech_rubies.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.paratech.power.ElectronumWire;
import org.devines.rubies.power.CopperWire;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.LinkedHashSet;
import java.util.Set;

/** Rubies' generators and buffers also push down any Electronum Wire touching them. */
@Mixin(value = CopperWire.class, remap = false)
public abstract class CopperWireMixin {
	@ModifyExpressionValue(method = "push", at = @At(value = "INVOKE", target = "Lorg/devines/rubies/power/CopperWire;reach(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Lorg/devines/rubies/power/CopperWire$Reach;", remap = true))
	private static CopperWire.Reach paratech$alongElectronum(CopperWire.Reach reach, @Local(argsOnly = true) World world, @Local(argsOnly = true) BlockPos source) {
		Set<BlockPos> machines = new LinkedHashSet<>(reach.machines());
		for (ElectronumWire.Run run : ElectronumWire.runs(world, source)) machines.addAll(run.machines());
		return new CopperWire.Reach(reach.dust(), machines);
	}
}

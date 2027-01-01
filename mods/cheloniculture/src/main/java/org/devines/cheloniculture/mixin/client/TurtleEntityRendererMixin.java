package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.TurtleEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.util.Identifier;
import net.minecraft.item.ItemStack;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.client.Grayscale;
import org.devines.cheloniculture.client.SmoothTurn;
import org.devines.cheloniculture.client.TurtleGearFeature;
import org.devines.cheloniculture.client.TurtleTagFeature;
import org.devines.cheloniculture.client.TypeHolder;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

/** Per-type turtle textures (assets/cheloniculture/textures/entity/turtle/<type>.png; green = vanilla). */
@Mixin(TurtleEntityRenderer.class)
public class TurtleEntityRendererMixin {
	private static final Map<String, Identifier> TEXTURES = new HashMap<>();
	private static final Identifier VANILLA = Identifier.ofVanilla("textures/entity/turtle/big_sea_turtle.png");

	@Inject(method = "updateRenderState(Lnet/minecraft/entity/passive/TurtleEntity;Lnet/minecraft/client/render/entity/state/TurtleEntityRenderState;F)V", at = @At("TAIL"))
	private void chelo$readType(TurtleEntity turtle, TurtleEntityRenderState state, float tickDelta, CallbackInfo ci) {
		Genome g = TurtleHooks.genomeOf(turtle);
		String type = g == null || g.turtleType() == TurtleTypes.GREEN ? "" : g.type();
		((TypeHolder) state).chelo$setType(type);
		ItemStack tool = turtle.getAttached(ModAttachments.TOOL);
		boolean tamed = Loyalty.owner(turtle) != null;
		((TypeHolder) state).chelo$setLook(new TypeHolder.Look(Saddles.isSaddled(turtle),
			worker(type) ? hovering(turtle) : turtle.hasNoGravity() || !turtle.isOnGround() && !turtle.isTouchingWater(), tamed,
			Boolean.TRUE.equals(turtle.getAttached(ModAttachments.DRAWING)), Boolean.TRUE.equals(turtle.getAttached(ModAttachments.DIGGING)),
			Boolean.TRUE.equals(turtle.getAttached(ModAttachments.CHESTED)), tool == null ? ItemStack.EMPTY : tool));
		((TypeHolder) state).chelo$setLid(TurtleGearFeature.isContainer(type) ? org.devines.cheloniculture.client.StorageLid.progress(turtle, tickDelta) : 0f);
		Float heading = turtle.getAttached(ModAttachments.HEADING);
		if (heading != null && worker(type) && !turtle.isBaby()) {
			// the client's own body smoothing would leave it turned toward wherever it last moved
			state.bodyYaw = SmoothTurn.yaw(turtle, heading, tickDelta);
			state.yawDegrees = 0;
			state.pitch = 0;
		}
		String side = TurtleHooks.tagSide(turtle);
		((TypeHolder) state).chelo$setTagSide(side == null ? 0 : side.equals("left") ? 1 : 2);
	}

	/** Mining and farmer turtles: held in place while switched on, turned by their heading. */
	private static boolean worker(String type) { return type.equals("mining") || type.equals("farmer"); }

	/** A mining or farmer turtle never falls; with nothing to stand on (and no water) it shows little wings holding it up. */
	private static boolean hovering(TurtleEntity turtle) {
		var below = turtle.getBlockPos().down();
		return !turtle.isTouchingWater() && turtle.getWorld().getBlockState(below).getCollisionShape(turtle.getWorld(), below).isEmpty();
	}

	/** Adds the ear-tag layer to the turtle renderer. */
	@Inject(method = "<init>", at = @At("TAIL"))
	@SuppressWarnings({"unchecked", "rawtypes"})
	private void chelo$addTagLayer(EntityRendererFactory.Context context, CallbackInfo ci) {
		((LivingEntityRendererAccessor) this).chelo$addFeature(new TurtleTagFeature((FeatureRendererContext) this));
		((LivingEntityRendererAccessor) this).chelo$addFeature(new TurtleGearFeature((FeatureRendererContext) this));
	}

	@Inject(method = "getTexture(Lnet/minecraft/client/render/entity/state/TurtleEntityRenderState;)Lnet/minecraft/util/Identifier;", at = @At("HEAD"), cancellable = true)
	private void chelo$texture(TurtleEntityRenderState state, CallbackInfoReturnable<Identifier> cir) {
		String type = ((TypeHolder) state).chelo$getType();
		if (type.equals("lava") || type.equals("fire") || type.equals("water")) {
			type += "_f" + (int) (state.age / 3f) % 8; // entity textures can't animate on their own
		}
		if (!type.isEmpty()) {
			cir.setReturnValue(Grayscale.texture(TEXTURES.computeIfAbsent(type, t -> Identifier.of(Cheloniculture.MOD_ID, "textures/entity/turtle/" + t + ".png"))));
		} else if (Grayscale.isOn()) {
			cir.setReturnValue(Grayscale.texture(VANILLA));
		}
	}
}

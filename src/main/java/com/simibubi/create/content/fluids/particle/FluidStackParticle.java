package com.simibubi.create.content.fluids.particle;

import com.simibubi.create.AllParticleTypes;
import com.simibubi.create.content.fluids.FluidModelRegistration;
import com.simibubi.create.content.fluids.potion.PotionFluid;

import net.createmod.catnip.api.theme.Color;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * 26.3: {@code TextureSheetParticle} was folded into {@link SingleQuadParticle}, which now
 * takes its atlas sprite in the constructor and asks for a render
 * {@link SingleQuadParticle.Layer} instead of a {@code ParticleRenderType}. Fluid sprites
 * are resolved through the baked fluid model set (see {@link FluidModelRegistration}).
 */
public class FluidStackParticle extends SingleQuadParticle {
	private final float uo;
	private final float vo;
	private final FluidStack fluid;

	public static FluidStackParticle create(ParticleType<FluidParticleData> type, ClientLevel world, FluidStack fluid,
		double x, double y, double z, double vx, double vy, double vz) {
		if (type == AllParticleTypes.BASIN_FLUID.get())
			return new BasinFluidParticle(world, fluid, x, y, z, vx, vy, vz);
		return new FluidStackParticle(world, fluid, x, y, z, vx, vy, vz);
	}

	public FluidStackParticle(ClientLevel world, FluidStack fluid, double x, double y, double z, double vx, double vy,
		double vz) {
		super(world, x, y, z, vx, vy, vz, FluidModelRegistration.getStillSprite(fluid.getFluid()
			.defaultFluidState()));

		this.fluid = fluid;

		this.gravity = 1.0F;
		this.rCol = 0.8F;
		this.gCol = 0.8F;
		this.bCol = 0.8F;
		this.multiplyColor(FluidModelRegistration.getTintColor(fluid));

		this.xd = vx;
		this.yd = vy;
		this.zd = vz;

		this.quadSize /= 2.0F;
		this.uo = this.random.nextFloat() * 3.0F;
		this.vo = this.random.nextFloat() * 3.0F;
	}

	@Override
	protected int getLightCoords(float partialTicks) {
		int brightnessForRender = super.getLightCoords(partialTicks);
		int skyLight = brightnessForRender >> 20;
		int blockLight = (brightnessForRender >> 4) & 0xf;
		blockLight = Math.max(blockLight, fluid.getFluid()
			.getFluidType()
			.getLightLevel());
		return (skyLight << 20) | (blockLight << 4);
	}

	protected void multiplyColor(int color) {
		this.rCol *= (float) (color >> 16 & 255) / 255.0F;
		this.gCol *= (float) (color >> 8 & 255) / 255.0F;
		this.bCol *= (float) (color & 255) / 255.0F;
	}

	protected float getU0() {
		return this.sprite.getU((this.uo + 1.0F) / 4.0F);
	}

	protected float getU1() {
		return this.sprite.getU(this.uo / 4.0F);
	}

	protected float getV0() {
		return this.sprite.getV(this.vo / 4.0F);
	}

	protected float getV1() {
		return this.sprite.getV((this.vo + 1.0F) / 4.0F);
	}

	@Override
	public void tick() {
		super.tick();
		if (!canEvaporate())
			return;
		if (onGround)
			remove();
		if (!removed)
			return;
		if (!onGround && level.getRandom().nextFloat() < 1 / 8f)
			return;

		Color color = new Color(FluidModelRegistration.getTintColor(fluid));
		level.addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, color.getRedAsFloat(), color.getGreenAsFloat(), color.getBlueAsFloat()), x, y, z, 0, 0, 0);
	}

	protected boolean canEvaporate() {
		return fluid.getFluid() instanceof PotionFluid;
	}

	@Override
	public SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.bySprite(this.sprite);
	}

}

package com.simibubi.create.content.kinetics.steamEngine;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.math.Axis;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import com.simibubi.create.foundation.render.LightHelper;

public class SteamJetParticle extends SimpleAnimatedParticle {

	private float yaw, pitch;

	protected SteamJetParticle(ClientLevel world, SteamJetParticleData data, double x, double y, double z, double dx,
		double dy, double dz, SpriteSet sprite) {
		super(world, x, y, z, sprite, world.getRandom().nextFloat() * .5f);
		xd = 0;
		yd = 0;
		zd = 0;
		gravity = 0;
		quadSize = .375f;
		setLifetime(21);
		setPos(x, y, z);
		roll = oRoll = world.getRandom().nextFloat() * Mth.PI;
		yaw = (float) Mth.atan2(dx, dz) - Mth.PI;
		pitch = (float) Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) - Mth.PI / 2;
		this.setSpriteFromAge(sprite);
	}

	public SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.OPAQUE;
	}

	// mc26.3: Particle#render(VertexConsumer, Camera, float) was replaced by
	// SingleQuadParticle#extract(QuadParticleRenderState, Camera, float). Each of the 4 blades is now
	// submitted as one quad; the per-blade local (0,1,0) offset is pre-rotated into camera space so the
	// pinwheel arrangement stays identical.
	@Override
	public void extract(QuadParticleRenderState renderState, Camera pRenderInfo, float pPartialTicks) {
		Vec3 vec3 = pRenderInfo.position();
		float f = (float) (x - vec3.x);
		float f1 = (float) (y - vec3.y);
		float f2 = (float) (z - vec3.z);
		float f3 = Mth.lerp(pPartialTicks, this.oRoll, this.roll);
		float f7 = this.getU0();
		float f8 = this.getU1();
		float f5 = this.getV0();
		float f6 = this.getV1();
		float f4 = this.getQuadSize(pPartialTicks);
		int color = ARGB.colorFromFloat(this.alpha, this.rCol, this.gCol, this.bCol);
		int light = this.getLightCoords(pPartialTicks);

		for (int i = 0; i < 4; i++) {
			Quaternionf quaternion = Axis.YP.rotation(yaw);
			quaternion.mul(Axis.XP.rotation(pitch));
			quaternion.mul(Axis.YP.rotation(f3 + Mth.PI / 2 * i + roll));

			Vector3f offset = new Vector3f(0.0F, 1.0F, 0.0F).rotate(quaternion).mul(f4);

			renderState.add(getLayer(), f + offset.x(), f1 + offset.y(), f2 + offset.z(), quaternion.x(),
				quaternion.y(), quaternion.z(), quaternion.w(), f4, f7, f8, f5, f6, color, light);
		}
	}

	@Override
	public int getLightCoords(float partialTick) {
		BlockPos blockpos = BlockPos.containing(this.x, this.y, this.z);
		return this.level.isLoaded(blockpos) ? LightHelper.getLightColor(level, blockpos) : 0;
	}

	public static class Factory implements ParticleProvider<SteamJetParticleData> {
		private final SpriteSet spriteSet;

		public Factory(SpriteSet animatedSprite) {
			this.spriteSet = animatedSprite;
		}

		public Particle createParticle(SteamJetParticleData data, ClientLevel worldIn, double x, double y, double z,
			double xSpeed, double ySpeed, double zSpeed, net.minecraft.util.RandomSource random) {
			return new SteamJetParticle(worldIn, data, x, y, z, xSpeed, ySpeed, zSpeed, this.spriteSet);
		}
	}

}

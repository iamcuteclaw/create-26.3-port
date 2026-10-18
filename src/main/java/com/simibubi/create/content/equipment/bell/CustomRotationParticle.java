package com.simibubi.create.content.equipment.bell;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.util.ShadersModHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SimpleAnimatedParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class CustomRotationParticle extends SimpleAnimatedParticle {

	protected boolean mirror;
	protected int loopLength;

	public CustomRotationParticle(ClientLevel worldIn, double x, double y, double z, SpriteSet spriteSet, float yAccel) {
		super(worldIn, x, y, z, spriteSet, yAccel);
	}

	public void selectSpriteLoopingWithAge(SpriteSet sprite) {
		int loopFrame = age % loopLength;
		this.setSprite(sprite.get(loopFrame, loopLength));
	}

	public Quaternionf getCustomRotation(Camera camera, float partialTicks) {
		Quaternionf quaternion = new Quaternionf(camera.rotation());
		if (roll != 0.0F) {
			float angle = Mth.lerp(partialTicks, oRoll, roll);
			quaternion.mul(Axis.ZP.rotation(angle));
		}
		return quaternion;
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTickTime) {
		Vec3 cameraPos = camera.position();
		float originX = (float) (Mth.lerp(partialTickTime, xo, x) - cameraPos.x());
		float originY = (float) (Mth.lerp(partialTickTime, yo, y) - cameraPos.y());
		float originZ = (float) (Mth.lerp(partialTickTime, zo, z) - cameraPos.z());

		Vector3f[] vertices = new Vector3f[] {
				new Vector3f(-1.0F, -1.0F, 0.0F),
				new Vector3f(-1.0F, 1.0F, 0.0F),
				new Vector3f(1.0F, 1.0F, 0.0F),
				new Vector3f(1.0F, -1.0F, 0.0F)
		};
		float scale = getQuadSize(partialTickTime);

		Quaternionf rotation = getCustomRotation(camera, partialTickTime);
		for(int i = 0; i < 4; ++i) {
			Vector3f vertex = vertices[i];
			vertex.rotate(rotation);
			vertex.mul(scale);
			vertex.add(originX, originY, originZ);
		}

		float minU = mirror ? getU1() : getU0();
		float maxU = mirror ? getU0() : getU1();
		float minV = getV0();
		float maxV = getV1();
		int brightness = ShadersModHelper.isShaderPackInUse() ? LightCoordsUtil.pack(12, 15) : getLightCoords(partialTickTime);

		// Custom rotation: build vertex positions then add via state.add() with quaternion components
		// QuadParticleRenderState.add expects rotation as quaternion (x,y,z,w), so decompose manually
		float fx = rotation.x();
		float fy = rotation.y();
		float fz = rotation.z();
		float fw = rotation.w();

		// Render each vertex as a rotated quad corner
		for (int i = 0; i < 4; i++) {
			Vector3f v = vertices[i];
			state.add(getLayer(),
				v.x() * scale + originX, v.y() * scale + originY, v.z() * scale + originZ,
				fx, fy, fz, fw, 1.0F,
				i == 0 || i == 3 ? minU : maxU,
				i == 0 || i == 3 ? maxU : minU,
				i == 0 || i == 1 ? minV : maxV,
				i == 0 || i == 1 ? maxV : minV,
				(((int)(rCol * 255) & 0xff) << 16) | (((int)(gCol * 255) & 0xff) << 8) | ((int)(bCol * 255) & 0xff) | (((int)(alpha * 255) & 0xff) << 24),
				brightness
			);
		}
	}
}
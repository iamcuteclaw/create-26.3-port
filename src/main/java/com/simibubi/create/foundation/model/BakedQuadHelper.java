package com.simibubi.create.foundation.model;

import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import java.util.function.UnaryOperator;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.world.phys.Vec3;

/**
 * 26.3 rewrote {@link BakedQuad} as an immutable record of four {@link Vector3fc} positions and four
 * packed UVs. There is no vertex buffer to poke at any more, so every "edit" here builds a new quad.
 */
public final class BakedQuadHelper {

	public static final int VERTEX_COUNT = 4;

	private BakedQuadHelper() {}

	/* ---------------------------------------------------------------- reads */

	public static Vector3fc getPosition(BakedQuad quad, int vertex) {
		return quad.position(vertex);
	}

	public static Vec3 getVec3(BakedQuad quad, int vertex) {
		Vector3fc p = quad.position(vertex);
		return new Vec3(p.x(), p.y(), p.z());
	}

	public static float getU(BakedQuad quad, int vertex) {
		return UVPair.unpackU(quad.packedUV(vertex));
	}

	public static float getV(BakedQuad quad, int vertex) {
		return UVPair.unpackV(quad.packedUV(vertex));
	}

	public static TextureAtlasSprite getSprite(BakedQuad quad) {
		return quad.materialInfo()
			.sprite();
	}

	/* --------------------------------------------------------------- writes */

	public static BakedQuad withPositions(BakedQuad quad, Vector3fc[] positions) {
		return new BakedQuad(positions[0], positions[1], positions[2], positions[3], quad.packedUV0(), quad.packedUV1(),
			quad.packedUV2(), quad.packedUV3(), quad.direction(), quad.materialInfo(), quad.bakedNormals(),
			quad.bakedColors());
	}

	public static BakedQuad withPositions(BakedQuad quad, Vec3[] positions) {
		Vector3fc[] vecs = new Vector3fc[VERTEX_COUNT];
		for (int i = 0; i < VERTEX_COUNT; i++)
			vecs[i] = new Vector3f((float) positions[i].x, (float) positions[i].y, (float) positions[i].z);
		return withPositions(quad, vecs);
	}

	/** Rewrites all four UVs, keeping the sprite untouched. */
	public static BakedQuad withUV(BakedQuad quad, float[] us, float[] vs) {
		return withUVAndSprite(quad, us, vs, getSprite(quad));
	}

	/** Rewrites all four UVs and swaps the sprite. */
	public static BakedQuad withUVAndSprite(BakedQuad quad, float[] us, float[] vs, TextureAtlasSprite sprite) {
		return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(),
			UVPair.pack(us[0], vs[0]), UVPair.pack(us[1], vs[1]), UVPair.pack(us[2], vs[2]), UVPair.pack(us[3], vs[3]),
			quad.direction(), withSprite(quad.materialInfo(), sprite), quad.bakedNormals(), quad.bakedColors());
	}

	public static BakedQuad.MaterialInfo withSprite(BakedQuad.MaterialInfo info, TextureAtlasSprite sprite) {
		if (info.sprite() == sprite)
			return info;
		return new BakedQuad.MaterialInfo(sprite, info.layer(), info.itemRenderType(), info.itemGlintRenderType(),
			info.itemGlintSpecialRenderType(), info.tintIndex(), info.shadeDirectionOverride(), info.lightEmission(),
			info.ambientOcclusion());
	}

	/** Emulates the old {@code QuadTransformers.settingMaxEmissivity()} by flagging the quad as full-bright. */
	public static BakedQuad withMaxEmissivity(BakedQuad quad) {
		BakedQuad.MaterialInfo info = quad.materialInfo();
		if (info.lightEmission() >= 15)
			return quad;
		BakedQuad.MaterialInfo emissive = new BakedQuad.MaterialInfo(info.sprite(), info.layer(),
			info.itemRenderType(), info.itemGlintRenderType(), info.itemGlintSpecialRenderType(), info.tintIndex(),
			info.shadeDirectionOverride(), 15, info.ambientOcclusion());
		return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), quad.packedUV0(),
			quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), quad.direction(), emissive, quad.bakedNormals(),
			quad.bakedColors());
	}

	/** Replaces the facing direction, discarding any pre-computed normals (they follow the new direction). */
	public static BakedQuad withDirection(BakedQuad quad, net.minecraft.core.Direction direction) {
		return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), quad.packedUV0(),
			quad.packedUV1(), quad.packedUV2(), quad.packedUV3(), direction, quad.materialInfo(),
			net.neoforged.neoforge.client.model.quad.BakedNormals.UNSPECIFIED, quad.bakedColors());
	}

	public static BakedQuad withPositionsAndDirection(BakedQuad quad, Vec3[] positions,
		net.minecraft.core.Direction direction) {
		return withDirection(withPositions(quad, positions), direction);
	}

	/** Applies a per-coordinate UV transform, leaving the sprite alone. */
	public static BakedQuad remapUV(BakedQuad quad, UnaryOperator<Float> uFunction, UnaryOperator<Float> vFunction) {
		float[] us = new float[VERTEX_COUNT];
		float[] vs = new float[VERTEX_COUNT];
		for (int i = 0; i < VERTEX_COUNT; i++) {
			us[i] = uFunction.apply(getU(quad, i));
			vs[i] = vFunction.apply(getV(quad, i));
		}
		return withUV(quad, us, vs);
	}

	/** Shifts UVs through a {@link SpriteShiftEntry}, swapping to the target sprite. */
	public static BakedQuad shift(BakedQuad quad, SpriteShiftEntry shift) {
		return shift(quad, shift, -1);
	}

	/** Shifts UVs through a {@link SpriteShiftEntry}, using {@code index} for connected-texture variants. */
	public static BakedQuad shift(BakedQuad quad, SpriteShiftEntry shift, int index) {
		TextureAtlasSprite original = getSprite(quad);
		float[] us = new float[VERTEX_COUNT];
		float[] vs = new float[VERTEX_COUNT];
		for (int i = 0; i < VERTEX_COUNT; i++) {
			float u = getU(quad, i);
			float v = getV(quad, i);
			// mc26.3: catnip's SpriteShiftEntry only has the index-free overload, the indexed one
			// lives on Create's CTSpriteShiftEntry
			if (shift instanceof CTSpriteShiftEntry ct && index >= 0) {
				us[i] = ct.getTargetU(u, index);
				vs[i] = ct.getTargetV(v, index);
			} else {
				us[i] = shift.getTargetU(u);
				vs[i] = shift.getTargetV(v);
			}
		}
		TextureAtlasSprite target = shift.getTarget();
		if (target == null)
			target = original;
		return withUVAndSprite(quad, us, vs, target);
	}

	/**
	 * Moves UVs from {@code original} to {@code target} while keeping the same relative position on the
	 * sprite sheet (the 26.3 equivalent of the old "copy vertex data, patch the U/V ints" trick).
	 */
	public static BakedQuad swapSprite(BakedQuad quad, TextureAtlasSprite original, TextureAtlasSprite target) {
		if (target == null || original == target)
			return quad;
		float[] us = new float[VERTEX_COUNT];
		float[] vs = new float[VERTEX_COUNT];
		for (int i = 0; i < VERTEX_COUNT; i++) {
			us[i] = target.getU(SpriteShiftEntry.getUnInterpolatedU(original, getU(quad, i)));
			vs[i] = target.getV(SpriteShiftEntry.getUnInterpolatedV(original, getV(quad, i)));
		}
		return withUVAndSprite(quad, us, vs, target);
	}

}

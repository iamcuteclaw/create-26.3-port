package com.simibubi.create.foundation.model;

import static net.createmod.catnip.api.client.render.SpriteShiftEntry.getUnInterpolatedU;
import static net.createmod.catnip.api.client.render.SpriteShiftEntry.getUnInterpolatedV;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Quad surgery helpers. Everything here used to work by mutating the {@code int[]} vertex data of a
 * {@code BakedQuad}; on 26.3 a quad is an immutable record, so each operation rebuilds it instead.
 */
public class BakedModelHelper {

	private BakedModelHelper() {}

	/**
	 * Clips every vertex of {@code quad} into {@code crop} and then translates it by {@code move},
	 * compensating the UVs so the texture appears to stay put.
	 */
	public static BakedQuad cropAndMove(BakedQuad quad, AABB crop, Vec3 move) {
		TextureAtlasSprite sprite = BakedQuadHelper.getSprite(quad);

		Vec3 xyz0 = BakedQuadHelper.getVec3(quad, 0);
		Vec3 xyz1 = BakedQuadHelper.getVec3(quad, 1);
		Vec3 xyz2 = BakedQuadHelper.getVec3(quad, 2);
		Vec3 xyz3 = BakedQuadHelper.getVec3(quad, 3);

		Vec3 uAxis = xyz3.add(xyz2)
			.scale(.5);
		Vec3 vAxis = xyz1.add(xyz2)
			.scale(.5);
		Vec3 center = xyz3.add(xyz2)
			.add(xyz0)
			.add(xyz1)
			.scale(.25);

		float u0 = BakedQuadHelper.getU(quad, 0);
		float u3 = BakedQuadHelper.getU(quad, 3);
		float v0 = BakedQuadHelper.getV(quad, 0);
		float v1 = BakedQuadHelper.getV(quad, 1);

		float uScale = (float) Math
			.round((getUnInterpolatedU(sprite, u3) - getUnInterpolatedU(sprite, u0)) / xyz3.distanceTo(xyz0));
		float vScale = (float) Math
			.round((getUnInterpolatedV(sprite, v1) - getUnInterpolatedV(sprite, v0)) / xyz1.distanceTo(xyz0));

		if (uScale == 0) {
			float v3 = BakedQuadHelper.getV(quad, 3);
			float u1 = BakedQuadHelper.getU(quad, 1);
			uAxis = xyz1.add(xyz2)
				.scale(.5);
			vAxis = xyz3.add(xyz2)
				.scale(.5);
			uScale = (float) Math
				.round((getUnInterpolatedU(sprite, u1) - getUnInterpolatedU(sprite, u0)) / xyz1.distanceTo(xyz0));
			vScale = (float) Math
				.round((getUnInterpolatedV(sprite, v3) - getUnInterpolatedV(sprite, v0)) / xyz3.distanceTo(xyz0));
		}

		uAxis = uAxis.subtract(center)
			.normalize();
		vAxis = vAxis.subtract(center)
			.normalize();

		Vec3 min = new Vec3(crop.minX, crop.minY, crop.minZ);
		Vec3 max = new Vec3(crop.maxX, crop.maxY, crop.maxZ);

		Vec3[] positions = new Vec3[BakedQuadHelper.VERTEX_COUNT];
		float[] us = new float[BakedQuadHelper.VERTEX_COUNT];
		float[] vs = new float[BakedQuadHelper.VERTEX_COUNT];

		for (int vertex = 0; vertex < BakedQuadHelper.VERTEX_COUNT; vertex++) {
			Vec3 xyz = BakedQuadHelper.getVec3(quad, vertex);
			Vec3 newXyz = VecHelper.componentMin(max, VecHelper.componentMax(xyz, min));
			Vec3 diff = newXyz.subtract(xyz);

			float u = BakedQuadHelper.getU(quad, vertex);
			float v = BakedQuadHelper.getV(quad, vertex);
			if (diff.lengthSqr() > 0) {
				float uDiff = (float) uAxis.dot(diff) * uScale;
				float vDiff = (float) vAxis.dot(diff) * vScale;
				u = sprite.getU(getUnInterpolatedU(sprite, u) + uDiff);
				v = sprite.getV(getUnInterpolatedV(sprite, v) + vDiff);
			}

			positions[vertex] = newXyz.add(move);
			us[vertex] = u;
			vs[vertex] = v;
		}

		return BakedQuadHelper.withPositions(BakedQuadHelper.withUV(quad, us, vs), positions);
	}

	/** Returns a copy of {@code template} whose sprite usages go through {@code spriteSwapper}. */
	public static BlockStateModel generateModel(BlockStateModel template,
		UnaryOperator<TextureAtlasSprite> spriteSwapper) {
		return new SpriteSwappedModel(template, spriteSwapper);
	}

	public static List<BakedQuad> swapSprites(List<BakedQuad> quads,
		UnaryOperator<TextureAtlasSprite> spriteSwapper) {
		List<BakedQuad> newQuads = new ArrayList<>(quads.size());
		for (BakedQuad quad : quads) {
			TextureAtlasSprite sprite = BakedQuadHelper.getSprite(quad);
			TextureAtlasSprite newSprite = spriteSwapper.apply(sprite);
			newQuads.add(newSprite == null || newSprite == sprite ? quad
				: BakedQuadHelper.swapSprite(quad, sprite, newSprite));
		}
		return newQuads;
	}

	/** Model wrapper that swaps every quad's sprite through a lookup function. */
	public static class SpriteSwappedModel extends WrappedBlockModel {

		private final UnaryOperator<TextureAtlasSprite> spriteSwapper;

		public SpriteSwappedModel(BlockStateModel original, UnaryOperator<TextureAtlasSprite> spriteSwapper) {
			super(original);
			this.spriteSwapper = spriteSwapper;
		}

		@Override
		public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
			for (BlockStateModelPart part : collectOriginal(random))
				output.add(SimpleModelPart.transform(part, this::swap));
		}

		@Override
		public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random,
			List<BlockStateModelPart> output) {
			for (BlockStateModelPart part : collectOriginal(level, pos, state, random))
				output.add(SimpleModelPart.transform(part, this::swap));
		}

		private BakedQuad swap(BakedQuad quad) {
			TextureAtlasSprite sprite = BakedQuadHelper.getSprite(quad);
			TextureAtlasSprite newSprite = spriteSwapper.apply(sprite);
			return newSprite == null || newSprite == sprite ? quad : BakedQuadHelper.swapSprite(quad, sprite, newSprite);
		}
	}

}

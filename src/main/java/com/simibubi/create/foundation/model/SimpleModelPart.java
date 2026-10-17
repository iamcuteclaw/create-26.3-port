package com.simibubi.create.foundation.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;

/**
 * A plain, mutable-from-outside {@link BlockStateModelPart} used whenever Create rewrites the geometry of
 * an existing part. 26.3 deleted <code>SimpleBakedModel</code>; this is the replacement we actually need.
 */
public class SimpleModelPart implements BlockStateModelPart {

	private static final Direction[] CULLED = {
		Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN
	};

	private final QuadCollection quads;
	private final boolean ambientOcclusion;
	private final Material.Baked particleMaterial;

	public SimpleModelPart(QuadCollection quads, boolean ambientOcclusion, Material.Baked particleMaterial) {
		this.quads = quads;
		this.ambientOcclusion = ambientOcclusion;
		this.particleMaterial = particleMaterial;
	}

	@Override
	public List<BakedQuad> getQuads(@Nullable Direction direction) {
		return quads.getQuads(direction);
	}

	@Override
	public boolean useAmbientOcclusion() {
		return ambientOcclusion;
	}

	@Override
	public Material.Baked particleMaterial() {
		return particleMaterial;
	}

	@Override
	public int materialFlags() {
		return quads.materialFlags();
	}

	public QuadCollection quads() {
		return quads;
	}

	/* ------------------------------------------------------------- building */

	/**
	 * Applies {@code transform} to every quad of {@code original}, preserving which faces were culled
	 * against which neighbour.
	 */
	public static SimpleModelPart transform(BlockStateModelPart original, UnaryOperator<BakedQuad> transform) {
		return new SimpleModelPart(gather(original, transform), original.useAmbientOcclusion(),
			original.particleMaterial());
	}

	/** Rebuilds the part with a forced ambient-occlusion flag. */
	public static SimpleModelPart withAmbientOcclusion(BlockStateModelPart original, boolean ambientOcclusion) {
		return new SimpleModelPart(gather(original, UnaryOperator.identity()), ambientOcclusion,
			original.particleMaterial());
	}

	private static QuadCollection gather(BlockStateModelPart original, UnaryOperator<BakedQuad> transform) {
		QuadCollection.Builder builder = new QuadCollection.Builder();
		for (BakedQuad quad : original.getQuads(null))
			builder.addUnculledFace(transform.apply(quad));
		for (Direction direction : CULLED) {
			for (BakedQuad quad : original.getQuads(direction))
				builder.addCulledFace(direction, transform.apply(quad));
		}
		return builder.build();
	}

	/**
	 * Same as {@link #transform}, but the particle material may be replaced as well.
	 */
	public static SimpleModelPart transform(BlockStateModelPart original, UnaryOperator<BakedQuad> transform,
		Material.Baked particleMaterial) {
		SimpleModelPart part = transform(original, transform);
		return new SimpleModelPart(part.quads, part.ambientOcclusion, particleMaterial);
	}

	/** Rebuilds a part from a flat quad list, inferring the cull direction from each quad's facing. */
	public static SimpleModelPart of(List<BakedQuad> quads, boolean ambientOcclusion,
		Material.Baked particleMaterial) {
		QuadCollection.Builder builder = new QuadCollection.Builder();
		for (BakedQuad quad : quads) {
			Direction direction = quad.direction();
			if (direction == null)
				builder.addUnculledFace(quad);
			else
				builder.addCulledFace(direction, quad);
		}
		return new SimpleModelPart(builder.build(), ambientOcclusion, particleMaterial);
	}

	/** Rebuilds a part from a per-direction quad lookup, keeping the exact culling layout. */
	public static SimpleModelPart of(@Nullable List<BakedQuad> unculled, Map<Direction, List<BakedQuad>> culled,
		boolean ambientOcclusion, Material.Baked particleMaterial) {
		QuadCollection.Builder builder = new QuadCollection.Builder();
		if (unculled != null)
			for (BakedQuad quad : unculled)
				builder.addUnculledFace(quad);
		culled.forEach((direction, list) -> {
			for (BakedQuad quad : list)
				builder.addCulledFace(direction, quad);
		});
		return new SimpleModelPart(builder.build(), ambientOcclusion, particleMaterial);
	}

	/** Convenience: copies a part's quads into a fresh mutable per-direction map. */
	public static Map<Direction, List<BakedQuad>> copyCulledFaces(BlockStateModelPart original) {
		Map<Direction, List<BakedQuad>> map = new EnumMap<>(Direction.class);
		for (Direction direction : CULLED)
			map.put(direction, new ArrayList<>(original.getQuads(direction)));
		return map;
	}

}

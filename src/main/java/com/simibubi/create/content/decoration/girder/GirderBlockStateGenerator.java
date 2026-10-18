package com.simibubi.create.content.decoration.girder;

import com.simibubi.create.foundation.data.AssetLookup;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;

import net.createmod.catnip.api.data.Iterate;
import com.simibubi.create.foundation.data.BlockStateGen;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.Block;


public class GirderBlockStateGenerator {

	public static void blockStateWithShaft(DataGenContext<Block, GirderEncasedShaftBlock> c,
		RegistrateBlockModelGenerator p) {
		MultiPartGenerator builder = BlockStateGen.multipart(p, c.get());

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderEncasedShaftBlock.HORIZONTAL_AXIS, Axis.Z),
			AssetLookup.partialBaseModel(c, p));

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderEncasedShaftBlock.HORIZONTAL_AXIS, Axis.X),
			BlockStateGen.rotateY(AssetLookup.partialBaseModel(c, p), 90));

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderEncasedShaftBlock.TOP, true),
			AssetLookup.partialBaseModel(c, p, "top"));

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderEncasedShaftBlock.BOTTOM, true),
			AssetLookup.partialBaseModel(c, p, "bottom"));

		BlockStateGen.accept(p, c.get(), builder);
	}

	public static void blockState(DataGenContext<Block, GirderBlock> c, RegistrateBlockModelGenerator p) {
		MultiPartGenerator builder = BlockStateGen.multipart(p, c.get());

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderBlock.X, false)
			.term(GirderBlock.Z, false),
			AssetLookup.partialBaseModel(c, p, "pole"));

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderBlock.X, true),
			AssetLookup.partialBaseModel(c, p, "x"));

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderBlock.Z, true),
			AssetLookup.partialBaseModel(c, p, "z"));

		for (boolean x : Iterate.trueAndFalse) {
			builder = builder.with(BlockStateGen.condition(p)
				.term(GirderBlock.TOP, true)
				.term(GirderBlock.X, x)
				.term(GirderBlock.Z, !x),
				AssetLookup.partialBaseModel(c, p, "top"));

			builder = builder.with(BlockStateGen.condition(p)
				.term(GirderBlock.BOTTOM, true)
				.term(GirderBlock.X, x)
				.term(GirderBlock.Z, !x),
				AssetLookup.partialBaseModel(c, p, "bottom"));
		}

		builder = builder.with(BlockStateGen.condition(p)
			.term(GirderBlock.X, true)
			.term(GirderBlock.Z, true),
			AssetLookup.partialBaseModel(c, p, "cross"));

		BlockStateGen.accept(p, c.get(), builder);
	}

}

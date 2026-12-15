package com.simibubi.create.foundation.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 修复 26.3 下"结构文件里的方块全部变成空气"。
 *
 * <h3>原因</h3>
 * 26.3 的 {@code NbtUtils#readBlockState} 读的是 palette 条目里的 <b>{@code id}</b> 字段：
 * <pre>
 * tag.read("id", BLOCK_NAME_CODEC).flatMap(...).orElseGet(() -> Blocks.AIR.defaultBlockState())
 * </pre>
 * 而结构文件（含 Create 自己的 {@code assets/create/ponder/*.nbt}）用的是旧格式的
 * <b>{@code Name}</b> 字段。于是每个 palette 条目都解析不到 ⇒ 干脆返回 air ⇒
 * <b>位置/尺寸都对，唯独方块全是空气</b>（实测：bounds 正确、45 个条目全是 minecraft:air），
 * 表现为思索界面里看不到任何方块。
 *
 * <h3>做法</h3>
 * 在原方法执行前，把 {@code Name} 补一份为 {@code id}（不取消原方法，让它照常解析）。
 * 这样一处修复即可覆盖所有旧格式结构文件，不需要改动资产本身。
 */
@Mixin(NbtUtils.class)
public class NbtUtilsMixin {

	@Inject(method = "readBlockState(Lnet/minecraft/core/HolderGetter;Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/level/block/state/BlockState;",
			at = @At("HEAD"))
	private static void create$acceptLegacyBlockName(HolderGetter<Block> blocks, CompoundTag tag,
												   CallbackInfoReturnable<BlockState> cir) {
		// 26.3 的 CompoundTag#getString 返回 Optional<String>
		if (!tag.contains("id"))
			tag.getString("Name")
				.ifPresent(name -> tag.putString("id", name));
		// 旧 ponder schematic（assets/create/ponder/*.nbt）的 palette 条目用大写 Properties，
		// 而 26.3 的 readBlockState 读小写 properties。不补的话每个方块的
		// facing/axis/连接属性全部退成默认值 ⇒ 管道/储罐不连接、构件朝向错、传送带方向乱。
		if (!tag.contains("properties"))
			tag.getCompound("Properties")
				.ifPresent(props -> tag.put("properties", props));
	}

}

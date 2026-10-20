package com.simibubi.create.foundation.mixin.compat.mc26;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * mc26.3：恢复 Create 方块的「可选取性」。
 *
 * <p>26.3 给 {@link BlockBehaviour} 新增了 {@code getInteractionShape}（选中/交互框），
 * 而它的<b>默认实现直接返回空形状</b>：
 * <pre>
 * protected VoxelShape getInteractionShape(BlockState state, BlockGetter level, BlockPos pos) {
 *     return Shapes.empty();
 * }
 * </pre>
 *
 * <p>1.21.1 时代方块的选中框就是 {@code getShape}，所以 Create 里大量只重写了
 * {@code getShape} 的方块（87 个文件）在 26.3 下会<b>完全无法被选中</b> ——
 * 典型症状是「铜管道看得见却点不到」。
 *
 * <p>这里只对 <b>Create 自己的方块</b>恢复 1.21.1 的行为（交互框 = getShape），
 * 不影响原版方块（它们要么自己重写了 getInteractionShape，要么本来就该是空的）。
 */
@Mixin(BlockBehaviour.class)
public abstract class BlockBehaviourMixin {

	@Shadow
	protected abstract VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
										   CollisionContext context);

	/** 按类缓存判定，避免每次调用都做字符串比较。 */
	/** TEMP 诊断开关（默认关）。 */
	private static final boolean DEBUG_LOG = Boolean.parseBoolean(
		System.getProperty("create.debug.interactionShape", "false"));

	private static final java.util.Set<Class<?>> LOGGED_CLASSES = java.util.concurrent.ConcurrentHashMap.newKeySet();

	private static final ClassValue<Boolean> IS_CREATE_BLOCK = new ClassValue<>() {
		@Override
		protected Boolean computeValue(Class<?> type) {
			return type.getPackageName()
				.startsWith("com.simibubi.create");
		}
	};

	@Inject(method = "getInteractionShape", at = @At("HEAD"), cancellable = true)
	private void create$useShapeAsInteractionShape(BlockState state, BlockGetter level, BlockPos pos,
												   CallbackInfoReturnable<VoxelShape> cir) {
		if (!IS_CREATE_BLOCK.get(state.getBlock()
			.getClass()))
			return;
		VoxelShape shape = getShape(state, level, pos, CollisionContext.empty());
		// TEMP 诊断：每个方块类只打一次，确认 mixin 是否真的在跑、返回的形状是否为空
		if (DEBUG_LOG && LOGGED_CLASSES.add(state.getBlock()
			.getClass())) {
			com.simibubi.create.Create.LOGGER.info("[vulkan-fix] interaction shape for {}: {}",
				state.getBlock(), shape.isEmpty() ? "EMPTY" : shape.toAabbs());
		}
		cir.setReturnValue(shape);
	}
}

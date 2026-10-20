package com.simibubi.create.foundation.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.api.client.render.CachedBuffers;
import net.createmod.catnip.api.client.render.SuperBufferFactory;
import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.client.render.SuperByteBufferCache;
import net.createmod.catnip.api.math.AngleHelper;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 26.3 的 {@link CachedBuffers} 只剩 {@code block}/{@code blockStateModel} 两个入口，
 * Create 里大量使用的 {@code partial}/{@code partialFacing} 在这里补齐。
 * <p>
 * 朝向旋转现在必须写进缓冲区自带的 {@link PoseStack}（{@code getTransforms()}），
 * 因为 {@link SuperByteBuffer} 已不再提供 {@code rotateToFace} 之类的链式方法。
 */
public class CreateBuffers {

	/**
	 * 26.3 的 {@code CachedBuffers#blockStateModel} 只把 {@code BlockStateModel} 当缓存 key：
	 * <pre>
	 * get(compartment, toRender, () -&gt; createForBlock(toRender, referenceState))
	 * </pre>
	 * {@code referenceState} 参与烘焙却不进 key。而 {@link #partial} 的语义正是「用某个
	 * {@link BlockState} 去烘焙一个 partial model」—— 同一个 partial model 配不同的
	 * referenceState 会烘焙出<b>不同朝向</b>的几何，共用缓存条目就会取到别人的朝向。
	 * <p>
	 * Create 源码里这类调用有 148 处（contraption actor / 传动部件 / 装饰件），
	 * 所以现象是广泛的部件朝向错乱，看起来像旋转轴被互换。
	 * <p>
	 * <b>注意</b>：自建 compartment 必须先在客户端初始化时
	 * {@code SuperByteBufferCache#getInstance().registerCompartment(...)} 注册，
	 * 否则 {@code get} 会抛 {@code IllegalArgumentException:
	 * Trying to access Buffer Cache for not registered Compartment}。
	 */
	private static final SuperByteBufferCache.Compartment<PartialModelState> PARTIAL_MODEL =
		new SuperByteBufferCache.Compartment<>();

	/** 供客户端初始化时注册，见 {@link #PARTIAL_MODEL} 的说明。 */
	public static SuperByteBufferCache.Compartment<PartialModelState> partialModelCompartment() {
		return PARTIAL_MODEL;
	}

	public static CreateBuffer partial(PartialModel model, BlockState referenceState) {
		return blockStateModel(model.get(), referenceState);
	}

	public static CreateBuffer block(BlockState state) {
		return wrap(CachedBuffers.block(state));
	}

	public static CreateBuffer blockStateModel(BlockStateModel model, BlockState referenceState) {
		// mc26.3 二次修复：181bf054 加了 PARTIAL_MODEL 这层外层缓存（key = (model, state)），
		// 但它内部的 CachedBuffers.blockStateModel(model, state) **自己也缓存了一份**，
		// 而那层的 key 只有 model（反编译确认：
		//     get(BLOCK_STATE_MODEL, model, () -> createForBlock(model, state))
		//                       ^^^^^ key      ^^^^^^^^^^^^^^^ state 只在闭包里）。
		//
		// 于是内层会先按 model 返回**上一个 referenceState** 烘焙出来的几何，
		// 外层拿到它再缓存起来 —— 朝向错乱依旧。
		//
		// 这里绕开内层：直接用 SuperBufferFactory.createForBlock(model, state)，
		// 由我们自己的 PARTIAL_MODEL 缓存（key 含 state）独家持有。
		return wrap(SuperByteBufferCache.getInstance()
			.get(PARTIAL_MODEL, new PartialModelState(model, referenceState),
				() -> SuperBufferFactory.getInstance().createForBlock(model, referenceState)));
	}

	public static CreateBuffer partialFacing(PartialModel model, BlockState referenceState, Direction facing) {
		// 模型自身轴沿 +Z（如 shaft_half：几何 from[6,6,8] to[10,10,16]）
		CreateBuffer buffer = rotateToFace(partial(model, referenceState), facing, 0, Direction.SOUTH);
		// 上游 1.21.1 用的是 catnip 的 CachedBuffers.partialFacing(partial, state)，
		// 它**只做朝向、不记录模型自身轴**。于是 KineticBlockEntityRenderer#kineticRotationTransform
		// 里的旋转动画会绕「世界轴正方向」转（= 与实际旋转同向）。
		//
		// 我们端口的 rotateToFace 会顺手 setModelAxis(SOUTH)，而这类模型是被摆到
		// facing.getOpposite() 的（手摇曲柄手柄就是），于是动画绕的是 **-facing** 方向
		// → **渲染方向与实际旋转相反**（手摇曲柄转反）。
		// 这里清掉模型轴，恢复上游语义。
		buffer.setModelAxis(null);
		return buffer;
	}

	public static CreateBuffer partialFacingVertical(PartialModel model, BlockState referenceState, Direction facing) {
		// 齿轮类模型（SHAFTLESS_*_COGWHEEL / COGWHEEL_SHAFT）自身轴沿 +Y，
		// extraVertical=90 正是把 +Y 摆到 facing 上
		return rotateToFace(partial(model, referenceState), facing, 90, Direction.UP);
	}

	public static CreateBuffer rotateToFace(CreateBuffer buffer, Direction facing, float extraVertical) {
		// 未显式给出模型自身轴时，按 extraVertical 推断：
		// 90° 对应竖直轴模型（+Y），否则 +Z。
		return rotateToFace(buffer, facing, extraVertical,
			Math.abs(extraVertical - 90f) < 1e-3f ? Direction.UP : Direction.SOUTH);
	}

	public static CreateBuffer rotateToFace(CreateBuffer buffer, Direction facing, float extraVertical,
											Direction modelAxis) {
		PoseStack transforms = buffer.getTransforms();
		transforms.translate(0.5, 0.5, 0.5);
		transforms.rotateDegrees(Axis.YP, AngleHelper.horizontalAngle(facing));
		transforms.rotateDegrees(Axis.XP, AngleHelper.verticalAngle(facing) + extraVertical);
		transforms.translate(-0.5, -0.5, -0.5);
		// 记录模型自身轴：此后旋转动画要绕它（**模型空间**）转，见 CreateBuffer#getModelAxis。
		//
		// 关键：这里记录的是「模型自身轴被 rotateToFace 摆正后**在世界中的方向**」，
		// 也就是 **facing 本身**（rotateToFace 把模型自身轴摆到了 facing）。
		// 之前写死成 SOUTH(+Z) / UP(+Y) —— 那是**摆正之前**的模型局部轴，
		// 于是所有用 partialFacing 的方块都绕 +Z 转：
		//   X+2Z+ / Y+2Z+ / Y-2Z- / X-2Z+ 全错，只有 Z 轴方块碰巧对。
		buffer.setModelAxis(facing);
		return buffer;
	}

	public static CreateBuffer wrap(SuperByteBuffer buffer) {
		return buffer instanceof CreateBuffer createBuffer ? createBuffer : new CreateBuffer(buffer);
	}

	/** partial model 烘焙缓存的联合 key：模型 + 参考方块状态。 */
	public record PartialModelState(BlockStateModel model, BlockState state) {}

}

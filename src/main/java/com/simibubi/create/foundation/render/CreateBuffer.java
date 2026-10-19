package com.simibubi.create.foundation.render;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.createmod.catnip.api.client.render.SuperByteBuffer;
import net.createmod.catnip.api.theme.Color;
import net.createmod.catnip.api.client.render.SpriteShiftEntry;
import net.minecraft.world.level.Level;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.phys.Vec3;

/**
 * 26.3 的 {@link SuperByteBuffer} 只剩渲染状态设置，所有链式几何变换被移除。
 * 这里包一层 {@link CreateBuffer}：几何操作写进 {@code getTransforms()} 这个
 * {@link PoseStack}（实现里会把它乘进模型矩阵），其余状态直接委托，
 * 从而让 Create 里上千处旧写法保持原样。
 */
public class CreateBuffer implements SuperByteBuffer {
	private final SuperByteBuffer delegate;

	public CreateBuffer(SuperByteBuffer delegate) {
		this.delegate = delegate;
	}

	public SuperByteBuffer delegate() {
		return delegate;
	}

	public PoseStack transforms() {
		return delegate.getTransforms();
	}

	/**
	 * 26.3 的 catnip {@code SuperByteBuffer} no longer carries a normal-matrix transform, so the
	 * normal component of the buffer's pose is scaled directly here instead.
	 */
	public CreateBuffer mulNormal(Matrix3f matrix) {
		transforms().last()
			.normal()
			.mul(matrix);
		return this;
	}

	// ==== 几何变换 ====

	public CreateBuffer translate(double x, double y, double z) {
		transforms().translate(x, y, z);
		return this;
	}

	public CreateBuffer translate(float x, float y, float z) {
		transforms().translate(x, y, z);
		return this;
	}

	public CreateBuffer translate(Vec3 offset) {
		return translate(offset.x, offset.y, offset.z);
	}

	public CreateBuffer translate(Direction axis, float amount) {
		Vec3 vec = Vec3.atLowerCornerOf(axis.getUnitVec3i());
		return translate(vec.scale(amount));
	}

	public CreateBuffer center() {
		return translate(0.5, 0.5, 0.5);
	}

	public CreateBuffer uncenter() {
		return translate(-0.5, -0.5, -0.5);
	}

	public CreateBuffer scale(float x, float y, float z) {
		transforms().scale(x, y, z);
		return this;
	}

	public CreateBuffer scale(float factor) {
		return scale(factor, factor, factor);
	}

	public CreateBuffer mulPose(Matrix4f matrix) {
		transforms().last()
			.pose()
			.mul(matrix);
		// 法线矩阵同步，避免缩放/镜像后法线方向错误
		Matrix3f normal = new Matrix3f(matrix);
		transforms().last()
			.normal()
			.mul(normal.invert()
				.transpose());
		return this;
	}

	public CreateBuffer mulPose(Quaternionf quaternion) {
		transforms().rotate(quaternion);
		return this;
	}

	public CreateBuffer rotate(Quaternionf quaternion) {
		transforms().rotate(quaternion);
		return this;
	}

	/** 绕给定方向轴旋转 radians 弧度。 */
	public CreateBuffer rotate(float radians, Direction axis) {
		transforms().rotate(new Quaternionf().rotateAxis(radians, axisVec(axis)));
		return this;
	}

	public CreateBuffer rotate(Direction axis, float radians) {
		return rotate(radians, axis);
	}

	public CreateBuffer rotateX(float radians) {
		return rotate(radians, Direction.EAST);
	}

	public CreateBuffer rotateY(float radians) {
		return rotate(radians, Direction.UP);
	}

	public CreateBuffer rotateZ(float radians) {
		return rotate(radians, Direction.SOUTH);
	}

	public CreateBuffer rotateXDegrees(float degrees) {
		transforms().rotateDegrees(Axis.XP, degrees);
		return this;
	}

	public CreateBuffer rotateYDegrees(float degrees) {
		transforms().rotateDegrees(Axis.YP, degrees);
		return this;
	}

	public CreateBuffer rotateZDegrees(float degrees) {
		transforms().rotateDegrees(Axis.ZP, degrees);
		return this;
	}

	public CreateBuffer rotateCentered(float radians, Direction axis) {
		// 绕方块中心 (0.5,0.5,0.5) 旋转，正确公式是 R(v-C)+C。
		//
		// 不能用 PoseStack.rotateAround(quat, .5,.5,.5)：JOML 那个方法的中心参数语义是
		// T(-C)·R·T(+C)，即 R(v+C)-C，与正确的 R(v-C)+C 正好相反。实测 90° 绕 Y，
		// 点 (1,0.5,0.5)：正确结果 (0.5,0.5,0)，rotateAround 给的是 (0,0.5,0.5)。
		//也不能写成 center().rotate().uncenter()，那同样是 R(v+C)-C。
		//
		// 显式写 T(+C)·R·T(-C) 才是对的。
		transforms().translate(0.5, 0.5, 0.5);
		transforms().rotate(new Quaternionf().rotateAxis(radians, axisVec(axis)));
		transforms().translate(-0.5, -0.5, -0.5);
		return this;
	}

	public CreateBuffer rotateCentered(Direction facing, float radians) {
		return rotateCentered(radians, facing);
	}

	public CreateBuffer rotateCentered(Quaternionf quaternion) {
		// 同 rotateCentered(float, Direction)：必须显式 T(+C)·R·T(-C)，
		// PoseStack.rotateAround 的中心参数是反的。
		transforms().translate(0.5, 0.5, 0.5);
		transforms().rotate(quaternion);
		transforms().translate(-0.5, -0.5, -0.5);
		return this;
	}

	/** 把模型从朝 {@code target} 转向朝 {@code face}。 */
	public CreateBuffer rotateToFace(Direction face, Direction target) {
		return rotateCentered(new Quaternionf().rotateTo(vecOf(target), vecOf(face)));
	}

	public CreateBuffer rotateToFace(Direction face) {
		return rotateToFace(face, Direction.SOUTH);
	}

	public CreateBuffer transform(Matrix4f matrix) {
		return mulPose(matrix);
	}

	public CreateBuffer transform(PoseStack stack) {
		if (stack == null)
			return this;
		transforms().last()
			.pose()
			.mul(stack.last()
				.pose());
		transforms().last()
			.normal()
			.mul(stack.last()
				.normal());
		return this;
	}

	public CreateBuffer applyInstance(PoseStack stack) {
		return transform(stack);
	}

	private static Vector3fc axisVec(Direction direction) {
		return new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
	}

	private static Vector3fc vecOf(Direction direction) {
		return new Vector3f(direction.getStepX(), direction.getStepY(), direction.getStepZ());
	}

	// ==== 渲染状态：直接委托 ====

	/**
	 * mc26.3 修复：blockstate 的朝向变换（blockstate json 里的 x/y 旋转）在调用方给的
	 * {@code ms} 上，而 catnip 的 {@code ShadeSeparatingSuperByteBuffer#renderInto} 第一步是
	 * {@code ms.last().pose().set(modelMat)} —— 它用模型矩阵**整个覆盖**掉 ms 的矩阵，
	 * 于是 blockstate 的旋转被丢弃，所有部件渲染出来的朝向都不对（马达、齿轮、皮带…全部）。
	 *
	 * <p>catnip 内部的合并顺序是 {@code 结果 = modelMat × buffer.transforms}，
	 * 也就是 ms 的矩阵被当作「起点」参与乘法。既然它会被 set 覆盖，
	 * 那就先把 ms 的矩阵乘进 buffer 的变换，再把 buffer 的变换**降级为相对量**，
	 * 最后把 ms 重置为单位阵 —— 这样 {@code 单位阵 × buffer.transforms} 就等于
	 * 原本 ms 上的完整变换。
	 *
	 * <p>注意：buffer 来自 {@code SuperByteBufferCache}、是共享实例，
	 * 所以这里**绝不能**就地改它的 transforms（会污染其他调用方）；
	 * 只能在本次调用期间用完即还原。
	 */
	@Override
	public void renderInto(PoseStack ms, VertexConsumer consumer) {
		PoseStack.Pose pose = ms.last();
		Matrix4f outer = new Matrix4f(pose.pose());
		Matrix3f outerNormal = new Matrix3f(pose.normal());

		// 把外层变换烘进 buffer 自身的 transforms（临时）
		PoseStack.Pose self = transforms().last();
		Matrix4f selfPose = new Matrix4f(self.pose());
		Matrix3f selfNormal = new Matrix3f(self.normal());
		self.pose().set(outer).mul(selfPose);
		self.normal().set(outerNormal).mul(selfNormal);

		// 把 ms 重置为单位阵，让 catnip 的 set(modelMat) 不再丢掉外层变换
		pose.pose().identity();
		pose.normal().identity();

		delegate.renderInto(ms, consumer);

		// 还原 buffer 的 transforms，避免污染共享缓存
		self.pose().set(selfPose);
		self.normal().set(selfNormal);
	}

	/**
	 * 26.3 没有「立即绘制」了，几何体必须先写进 {@link DeferredBufferSource} 再随
	 * {@link net.minecraft.client.renderer.SubmitNodeCollector} 一起提交。
	 */
	public void submit(net.minecraft.client.renderer.SubmitNodeCollector collector, PoseStack ms) {
		DeferredBufferSource buffers = new DeferredBufferSource(collector);
		renderInto(ms, buffers.getBuffer(renderType()));
		buffers.submit(collector, ms);
	}

	private RenderType renderType() {
		return com.simibubi.create.foundation.render.RenderTypes.cutoutMipped();
	}

	@Override
	public boolean isEmpty() {
		return delegate.isEmpty();
	}

	@Override
	public PoseStack getTransforms() {
		return delegate.getTransforms();
	}

	@Override
	public CreateBuffer reset() {
		delegate.reset();
		return this;
	}

	@Override
	public CreateBuffer color(int color) {
		delegate.color(color);
		return this;
	}

	@Override
	public CreateBuffer color(int r, int g, int b, int a) {
		delegate.color(r, g, b, a);
		return this;
	}

	@Override
	public CreateBuffer disableDiffuse() {
		delegate.disableDiffuse();
		return this;
	}

	@Override
	public CreateBuffer shiftUV(SpriteShiftEntry entry) {
		delegate.shiftUV(entry);
		return this;
	}

	@Override
	public CreateBuffer shiftUVScrolling(SpriteShiftEntry entry, float scrollU, float scrollV) {
		delegate.shiftUVScrolling(entry, scrollU, scrollV);
		return this;
	}

	@Override
	public CreateBuffer shiftUVtoSheet(SpriteShiftEntry entry, float uTarget, float vTarget, int sheetSize) {
		delegate.shiftUVtoSheet(entry, uTarget, vTarget, sheetSize);
		return this;
	}

	@Override
	public CreateBuffer overlay(int overlay) {
		delegate.overlay(overlay);
		return this;
	}

	@Override
	public CreateBuffer light(int packedLight) {
		delegate.light(packedLight);
		return this;
	}

	@Override
	public CreateBuffer useLevelLight(BlockAndTintGetter level) {
		delegate.useLevelLight(level);
		return this;
	}

	@Override
	public CreateBuffer useLevelLight(BlockAndTintGetter level, Matrix4f lightTransform) {
		delegate.useLevelLight(level, lightTransform);
		return this;
	}

	/**
	 * mc26.3: {@code Level} no longer implements {@link BlockAndTintGetter}, so the renderer call
	 * sites that only have a {@link Level} (e.g. {@code MovementContext#world}) can no longer pass it
	 * directly. At render time those levels are always a {@code ClientLevel} or a
	 * {@code VirtualRenderWorld}, both of which do implement the interface.
	 */
	public CreateBuffer useLevelLight(Level level, Matrix4f lightTransform) {
		return useLevelLight(asBlockAndTintGetter(level), lightTransform);
	}

	private static BlockAndTintGetter asBlockAndTintGetter(Level level) {
		return level instanceof BlockAndTintGetter batg ? batg : BlockAndTintGetter.EMPTY;
	}

	@Override
	public CreateBuffer color(Color color) {
		delegate.color(color);
		return this;
	}

	@Override
	public CreateBuffer shiftUVScrolling(SpriteShiftEntry entry, float scrollV) {
		delegate.shiftUVScrolling(entry, scrollV);
		return this;
	}
}

package com.simibubi.create.foundation.render;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;

/// 26.3 移除了 `MultiBufferSource` 的即时绘制：自定义几何体只能通过
/// {@link SubmitNodeCollector#submitCustomGeometry} 提交。
///
/// 为了继续沿用 Create 大量「拿到缓冲区、立刻写顶点」的旧代码，这个类先把顶点记录到内存，
/// 等 {@link #submit(SubmitNodeCollector, PoseStack)} 时按 {@link RenderType} 分组回放。
///
/// 顶点坐标在记录时已经过 pose 变换，因此回放必须使用与记录时相同的 PoseStack。
public class DeferredBufferSource {

	private final Map<RenderType, Recorder> buffers = new LinkedHashMap<>();
	private final List<Consumer<SubmitNodeCollector>> delayed = new ArrayList<>();
	private final SubmitNodeCollector frameCollector;

	public DeferredBufferSource() {
		this(null);
	}

	public DeferredBufferSource(SubmitNodeCollector frameCollector) {
		this.frameCollector = frameCollector;
	}

	/// 当前帧的提交器（若有）。catnip 26.3 的 {@code Outline#render} 与文字提交都直接要 collector，
	/// 而 Create 的渲染链仍以「缓冲区」为参数，这里作为桥接出口。
	public SubmitNodeCollector collector() {
		return frameCollector;
	}

	public VertexConsumer getBuffer(RenderType type) {
		return buffers.computeIfAbsent(type, Recorder::new);
	}

	/// 26.3 的物品渲染必须走 `ItemStackRenderState#submit`，而它需要 {@link SubmitNodeCollector}。
	/// 方块实体渲染器里只有这个缓冲区，因此先把「提交动作」记下来，等真正 submit 时再执行。
	public void defer(Consumer<SubmitNodeCollector> action) {
		delayed.add(action);
	}

	/// 复制一份当前的 pose，供延迟提交使用（原 PoseStack 会继续被 push/pop）。
	public static PoseStack copyPose(PoseStack ms) {
		PoseStack copy = new PoseStack();
		copy.last()
			.pose()
			.set(ms.last()
				.pose());
		copy.last()
			.normal()
			.set(ms.last()
				.normal());
		return copy;
	}

	public void renderItem(PoseStack ms, ItemStackRenderState state, int light, int overlay) {
		PoseStack snapshot = copyPose(ms);
		defer(collector -> state.submit(snapshot, collector, light, overlay, 0));
	}

	/// TODO 临时诊断：各 Recorder 已录顶点数（确认后删除）
	public int recordedVertexCount() {
		int total = 0;
		for (Recorder recorder : buffers.values())
			total += recorder.vertexCount();
		return total;
	}

	public boolean isEmpty() {
		for (Recorder recorder : buffers.values())
			if (!recorder.isEmpty())
				return false;
		return true;
	}

	/// 按 RenderType 分组提交到 collector，随后清空。
	public void submit(SubmitNodeCollector collector, PoseStack ms) {
		if (collector == null) {
			buffers.clear();
			delayed.clear();
			return;
		}
		for (Map.Entry<RenderType, Recorder> entry : buffers.entrySet()) {
			Recorder recorder = entry.getValue();
			recorder.flush();
			if (recorder.isEmpty())
				continue;
			collector.submitCustomGeometry(ms, entry.getKey(), (pose, buffer) -> recorder.replay(buffer));
		}
		buffers.clear();
		for (Consumer<SubmitNodeCollector> action : delayed)
			action.accept(collector);
		delayed.clear();
	}

	/// 记录型 VertexConsumer：把顶点属性暂存起来，稍后原样回放。
	///
	/// 26.3 的写入顺序仍是 `addVertex(...).setColor(...).setUv(...)`：setter 填的是「当前顶点」，
	/// 下一个 `addVertex` 才把当前顶点落盘。因此这里维护一个 pending 顶点，`addVertex` 时 flush。
	/// 同时按位记录真正被调用过的属性，回放时只写这些——线条管线没有 UV/overlay，多写会抛异常。
	public static final class Recorder implements VertexConsumer {
		// 每个顶点：x y z | r g b a | u v | u1 v1 | u2 v2 | u3 v3 | nx ny nz | lineWidth | flags
		private static final int STRIDE = 20;
		private static final int F_COLOR = 1;
		private static final int F_UV = 2;
		private static final int F_UV1 = 4;
		private static final int F_UV2 = 8;
		private static final int F_UV3 = 16;
		private static final int F_NORMAL = 32;
		private static final int F_LINE = 64;

		private final RenderType type;

		private float[] data = new float[STRIDE * 256];
		private int vertices;

		private boolean pending;
		private int mask;
		private float px, py, pz;

		private float curR = 1, curG = 1, curB = 1, curA = 1;
		private int packedColor;
		private boolean packedColorSet;
		private float curU, curV, curU1, curV1, curU2, curV2, curU3, curV3;
		private float curNX, curNY = 1, curNZ;
		private float curLineWidth = 1;

		Recorder(RenderType type) {
			this.type = type;
		}

		public RenderType type() {
			return type;
		}

		public boolean isEmpty() {
			return vertices == 0 && !pending;
		}
		/// TODO 临时诊断（确认后删除）
		public int vertexCount() {
			return vertices + (pending ? 1 : 0);
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			flush();
			pending = true;
			px = x;
			py = y;
			pz = z;
			return this;
		}

		@Override
		public VertexConsumer setColor(int red, int green, int blue, int alpha) {
			this.curR = red / 255f;
			this.curG = green / 255f;
			this.curB = blue / 255f;
			this.curA = alpha / 255f;
			this.packedColorSet = false;
			this.mask |= F_COLOR;
			return this;
		}

		@Override
		public VertexConsumer setColor(int color) {
			this.packedColor = color;
			this.packedColorSet = true;
			this.mask |= F_COLOR;
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			this.curU = u;
			this.curV = v;
			this.mask |= F_UV;
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			this.curU1 = u;
			this.curV1 = v;
			this.mask |= F_UV1;
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			this.curU2 = u;
			this.curV2 = v;
			this.mask |= F_UV2;
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			this.curU3 = u;
			this.curV3 = v;
			this.mask |= F_UV3;
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			this.curNX = x;
			this.curNY = y;
			this.curNZ = z;
			this.mask |= F_NORMAL;
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			this.curLineWidth = width;
			this.mask |= F_LINE;
			return this;
		}

		/// 把 pending 顶点落盘。
		void flush() {
			if (!pending)
				return;
			pending = false;

			int base = vertices * STRIDE;
			if (base + STRIDE > data.length) {
				float[] grown = new float[data.length * 2];
				System.arraycopy(data, 0, grown, 0, data.length);
				data = grown;
			}
			data[base] = px;
			data[base + 1] = py;
			data[base + 2] = pz;
			if ((mask & F_COLOR) != 0) {
				if (packedColorSet) {
					data[base + 3] = ((packedColor >> 16) & 0xFF) / 255f;
					data[base + 4] = ((packedColor >> 8) & 0xFF) / 255f;
					data[base + 5] = (packedColor & 0xFF) / 255f;
					data[base + 6] = ((packedColor >>> 24) & 0xFF) / 255f;
				} else {
					data[base + 3] = curR;
					data[base + 4] = curG;
					data[base + 5] = curB;
					data[base + 6] = curA;
				}
			}
			data[base + 7] = curU;
			data[base + 8] = curV;
			data[base + 9] = curU1;
			data[base + 10] = curV1;
			data[base + 11] = curU2;
			data[base + 12] = curV2;
			data[base + 13] = curU3;
			data[base + 14] = curV3;
			data[base + 15] = curNX;
			data[base + 16] = curNY;
			data[base + 17] = curNZ;
			data[base + 18] = curLineWidth;
			data[base + 19] = mask;

			vertices++;
			mask = 0;
			packedColorSet = false;
		}

		/// 把记录下来的顶点写入真实缓冲区。
		///
		/// **必须按目标 {@link RenderType#format()} 逐元素写全**：{@code BufferBuilder}
		/// 在 {@code endLastVertex} 里会检查格式里每个元素是否都填过，少写一个就抛
		/// {@code IllegalStateException: Missing elements in vertex}（拿扳手时崩的就是这个：
		/// 那条渲染管线要求 Color，而记录端从没调用过 setColor）。
		/// 记录过就用记录值，没记录就用默认值（白 / 0 / 朝上 / 线宽 1）。
		public void replay(VertexConsumer out) {
			flush();
			com.mojang.renderpearl.api.vertex.VertexFormat format = type.format();
			boolean wantColor = format.contains("Color");
			boolean wantUv = format.contains("UV0");
			boolean wantUv1 = format.contains("UV1");
			boolean wantUv2 = format.contains("UV2");
			boolean wantNormal = format.contains("Normal");
			boolean wantLine = format.contains("LineWidth");
			for (int i = 0; i < vertices; i++) {
				int base = i * STRIDE;
				int m = (int) data[base + 19];
				out.addVertex(data[base], data[base + 1], data[base + 2]);
				if (wantColor) {
					if ((m & F_COLOR) != 0)
						out.setColor(data[base + 3], data[base + 4], data[base + 5], data[base + 6]);
					else
						out.setColor(1f, 1f, 1f, 1f);
				}
				if (wantUv) {
					if ((m & F_UV) != 0)
						out.setUv(data[base + 7], data[base + 8]);
					else
						out.setUv(0f, 0f);
				}
				if (wantUv1) {
					if ((m & F_UV1) != 0)
						out.setUv1((int) data[base + 9], (int) data[base + 10]);
					else
						out.setUv1(0, 0);
				}
				if (wantUv2) {
					if ((m & F_UV2) != 0)
						out.setUv2((int) data[base + 11], (int) data[base + 12]);
					else
						out.setUv2(0, 0);
				}
				if ((m & F_UV3) != 0)
					out.setUv3(data[base + 13], data[base + 14]);
				if (wantNormal) {
					if ((m & F_NORMAL) != 0)
						out.setNormal(data[base + 15], data[base + 16], data[base + 17]);
					else
						out.setNormal(0f, 1f, 0f);
				}
				if (wantLine)
					out.setLineWidth((m & F_LINE) != 0 ? data[base + 18] : 1f);
			}
		}
	}
}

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

/**
 * 26.3 移除了 {@code DeferredBufferSource}：自定义几何体只能通过
 * {@link SubmitNodeCollector#submitCustomGeometry} 提交。
 * <p>
 * 为了继续沿用 Create 大量「拿到缓冲区、立刻写顶点」的旧代码，这个类先把顶点记录到内存，
 * 等 {@link #submit(SubmitNodeCollector, PoseStack)} 时按 {@link RenderType} 分组回放。
 * <p>
 * 顶点坐标在记录时已经过 pose 变换，因此回放必须使用与记录时相同的 PoseStack。
 */
public class DeferredBufferSource {

	private final Map<RenderType, Recorder> buffers = new LinkedHashMap<>();
	private final List<Consumer<SubmitNodeCollector>> delayed = new ArrayList<>();

	public VertexConsumer getBuffer(RenderType type) {
		return buffers.computeIfAbsent(type, Recorder::new);
	}

	/**
	 * 26.3 的物品渲染必须走 {@code ItemStackRenderState#submit}，而它需要 {@link SubmitNodeCollector}。
	 * 方块实体渲染器里只有这个缓冲区，因此先把「提交动作」记下来，等真正 submit 时再执行。
	 */
	public void defer(Consumer<SubmitNodeCollector> action) {
		delayed.add(action);
	}

	/** 复制一份当前的 pose，供延迟提交使用（原 PoseStack 会继续被 push/pop）。 */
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

	public boolean isEmpty() {
		for (Recorder recorder : buffers.values())
			if (!recorder.isEmpty())
				return false;
		return true;
	}

	/** 按 RenderType 分组提交到 collector，随后清空。 */
	public void submit(SubmitNodeCollector collector, PoseStack ms) {
		if (collector == null) {
			buffers.clear();
			delayed.clear();
			return;
		}
		for (Map.Entry<RenderType, Recorder> entry : buffers.entrySet()) {
			Recorder recorder = entry.getValue();
			if (recorder.isEmpty())
				continue;
			collector.submitCustomGeometry(ms, entry.getKey(), (pose, buffer) -> recorder.replay(buffer));
		}
		buffers.clear();
		for (Consumer<SubmitNodeCollector> action : delayed)
			action.accept(collector);
		delayed.clear();
	}

	/** 记录型 VertexConsumer：把顶点属性暂存起来，稍后原样回放。 */
	public static final class Recorder implements VertexConsumer {
		// 每个顶点：x y z | r g b a | u v | u1 v1 | u2 v2 | u3 v3 | nx ny nz | lineWidth
		private static final int STRIDE = 18;

		private final RenderType type;
		private float[] data = new float[STRIDE * 256];
		private int vertices;

		private boolean hasColor;
		private float curR = 1, curG = 1, curB = 1, curA = 1;
		private int packedColor = -1;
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
			return vertices == 0;
		}

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			int base = vertices * STRIDE;
			if (base + STRIDE > data.length) {
				float[] grown = new float[data.length * 2];
				System.arraycopy(data, 0, grown, 0, data.length);
				data = grown;
			}
			data[base] = x;
			data[base + 1] = y;
			data[base + 2] = z;
			if (hasColor) {
				data[base + 3] = curR;
				data[base + 4] = curG;
				data[base + 5] = curB;
				data[base + 6] = curA;
			} else {
				int c = packedColor;
				data[base + 3] = ((c >> 16) & 0xFF) / 255f;
				data[base + 4] = ((c >> 8) & 0xFF) / 255f;
				data[base + 5] = (c & 0xFF) / 255f;
				data[base + 6] = ((c >>> 24) & 0xFF) / 255f;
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
			vertices++;
			return this;
		}

		@Override
		public VertexConsumer setColor(int red, int green, int blue, int alpha) {
			this.hasColor = true;
			this.curR = red / 255f;
			this.curG = green / 255f;
			this.curB = blue / 255f;
			this.curA = alpha / 255f;
			return this;
		}

		@Override
		public VertexConsumer setColor(int color) {
			this.packedColor = color;
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			this.curU = u;
			this.curV = v;
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			this.curU1 = u;
			this.curV1 = v;
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			this.curU2 = u;
			this.curV2 = v;
			return this;
		}

		@Override
		public VertexConsumer setUv3(float u, float v) {
			this.curU3 = u;
			this.curV3 = v;
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			this.curNX = x;
			this.curNY = y;
			this.curNZ = z;
			return this;
		}

		@Override
		public VertexConsumer setLineWidth(float width) {
			this.curLineWidth = width;
			return this;
		}

		/** 把记录下来的顶点原样写入真实缓冲区。 */
		public void replay(VertexConsumer out) {
			for (int i = 0; i < vertices; i++) {
				int base = i * STRIDE;
				out.addVertex(data[base], data[base + 1], data[base + 2]);
				out.setColor(data[base + 3], data[base + 4], data[base + 5], data[base + 6]);
				out.setUv(data[base + 7], data[base + 8]);
				out.setUv1((int) data[base + 9], (int) data[base + 10]);
				out.setUv2((int) data[base + 11], (int) data[base + 12]);
				out.setUv3(data[base + 13], data[base + 14]);
				out.setNormal(data[base + 15], data[base + 16], data[base + 17]);
				if (curLineWidth != 1)
					out.setLineWidth(curLineWidth);
			}
		}
	}
}

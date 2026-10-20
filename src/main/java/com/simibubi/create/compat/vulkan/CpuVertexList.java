package com.simibubi.create.compat.vulkan;

import dev.engine_room.flywheel.api.vertex.MutableVertexList;

/**
 * CPU 端的顶点列表实现。
 *
 * <p>Flywheel 的 {@code MutableVertexList} 是接口，backend 里的实现都是 GL 专用的
 * （Vulkan 下用不了）。但它是纯接口，我们可以自己实现一份，把烘焙好的顶点收进
 * 堆外数组，再喂给 renderpearl 的顶点缓冲。
 *
 * <p>属性布局与 Flywheel 一致：
 * <ul>
 *   <li>位置 x/y/z</li>
 *   <li>颜色 r/g/b/a</li>
 *   <li>UV u/v</li>
 *   <li>光照 light / 叠加 overlay（打包整数）</li>
 *   <li>法线 normalX/Y/Z</li>
 * </ul>
 */
public class CpuVertexList implements MutableVertexList {

	private final float[] positions;
	private final float[] normals;
	private final float[] colors;
	private final float[] uvs;
	private final int[] lights;
	private final int[] overlays;

	public CpuVertexList(int vertexCount) {
		this.positions = new float[vertexCount * 3];
		this.normals = new float[vertexCount * 3];
		this.colors = new float[vertexCount * 4];
		this.uvs = new float[vertexCount * 2];
		this.lights = new int[vertexCount];
		this.overlays = new int[vertexCount];
	}

	@Override
	public int vertexCount() {
		return positions.length / 3;
	}

	// ---------------- 位置 ----------------

	@Override
	public float x(int index) {
		return positions[index * 3];
	}

	@Override
	public float y(int index) {
		return positions[index * 3 + 1];
	}

	@Override
	public float z(int index) {
		return positions[index * 3 + 2];
	}

	@Override
	public void x(int index, float value) {
		positions[index * 3] = value;
	}

	@Override
	public void y(int index, float value) {
		positions[index * 3 + 1] = value;
	}

	@Override
	public void z(int index, float value) {
		positions[index * 3 + 2] = value;
	}

	// ---------------- 法线 ----------------

	@Override
	public float normalX(int index) {
		return normals[index * 3];
	}

	@Override
	public float normalY(int index) {
		return normals[index * 3 + 1];
	}

	@Override
	public float normalZ(int index) {
		return normals[index * 3 + 2];
	}

	@Override
	public void normalX(int index, float value) {
		normals[index * 3] = value;
	}

	@Override
	public void normalY(int index, float value) {
		normals[index * 3 + 1] = value;
	}

	@Override
	public void normalZ(int index, float value) {
		normals[index * 3 + 2] = value;
	}

	// ---------------- 颜色 ----------------

	@Override
	public float r(int index) {
		return colors[index * 4];
	}

	@Override
	public float g(int index) {
		return colors[index * 4 + 1];
	}

	@Override
	public float b(int index) {
		return colors[index * 4 + 2];
	}

	@Override
	public float a(int index) {
		return colors[index * 4 + 3];
	}

	@Override
	public void r(int index, float value) {
		colors[index * 4] = value;
	}

	@Override
	public void g(int index, float value) {
		colors[index * 4 + 1] = value;
	}

	@Override
	public void b(int index, float value) {
		colors[index * 4 + 2] = value;
	}

	@Override
	public void a(int index, float value) {
		colors[index * 4 + 3] = value;
	}

	// ---------------- UV ----------------

	@Override
	public float u(int index) {
		return uvs[index * 2];
	}

	@Override
	public float v(int index) {
		return uvs[index * 2 + 1];
	}

	@Override
	public void u(int index, float value) {
		uvs[index * 2] = value;
	}

	@Override
	public void v(int index, float value) {
		uvs[index * 2 + 1] = value;
	}

	// ---------------- 光照 / 叠加 ----------------

	@Override
	public int light(int index) {
		return lights[index];
	}

	@Override
	public void light(int index, int value) {
		lights[index] = value;
	}

	@Override
	public int overlay(int index) {
		return overlays[index];
	}

	@Override
	public void overlay(int index, int value) {
		overlays[index] = value;
	}

	// ---------------- 导出 ----------------

	public float[] positions() {
		return positions;
	}

	public float[] normals() {
		return normals;
	}

	public float[] colors() {
		return colors;
	}

	public float[] uvs() {
		return uvs;
	}

	public int[] lights() {
		return lights;
	}
}

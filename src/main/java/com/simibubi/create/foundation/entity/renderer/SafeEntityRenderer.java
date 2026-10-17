package com.simibubi.create.foundation.entity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.render.DeferredBufferSource;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Bridges the pre-1.21.6 immediate-mode entity rendering API onto the new
 * {@code extractRenderState} / {@code submit} pipeline.
 *
 * <p>The render state keeps a reference to the live entity, and the actual drawing is deferred into
 * {@link #submit}, where a {@link DeferredBufferSource} collects the vertices emitted by
 * {@link #render(Entity, float, float, PoseStack, DeferredBufferSource, int)} and replays them through
 * the submit node collector. This is <b>not</b> how a 26.3 renderer should be written long term, but it
 * keeps the whole port moving; individual renderers can migrate to proper render states later.
 */
public abstract class SafeEntityRenderer<T extends Entity> extends EntityRenderer<T, SafeEntityRenderer.State<T>> {

	public static class State<T extends Entity> extends EntityRenderState {
		public T entity;
		public float partialTicks;
		public float yRot;
	}

	protected SafeEntityRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State<T> createRenderState() {
		return new State<>();
	}

	@Override
	public void extractRenderState(T entity, State<T> state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.entity = entity;
		state.partialTicks = partialTick;
		state.yRot = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
	}

	@Override
	public void submit(State<T> state, PoseStack ms, SubmitNodeCollector collector, CameraRenderState camera) {
		DeferredBufferSource buffer = new DeferredBufferSource();
		if (state.entity != null)
			render(state.entity, state.yRot, state.partialTicks, ms, buffer, state.lightCoords);
		buffer.submit(collector, ms);
		super.submit(state, ms, collector, camera);
	}

	public void render(T entity, float yaw, float partialTicks, PoseStack ms, DeferredBufferSource buffer, int light) {
	}

}

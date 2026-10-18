package com.simibubi.create.content.trains;



import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public class CubeParticle extends SingleQuadParticle {

	/**
	 * 26.3 的粒子必须携带一张贴图；Create 的蒸汽烟雾原本是不着色的立方体，这里取粒子图集里的
	 * 白色「缺失贴图」，视觉效果与原来的纯白立方体一致。
	 * mc26.3: SpriteSet 多了 {@code get(RandomSource)}，TextureManager#getTexture 也只剩单参版，
	 * 图集要自己强转成 TextureAtlas 再取 sprite。
	 */
	private static final SpriteSet BLANK_SPRITE = new SpriteSet() {
		@Override
		public TextureAtlasSprite get(int index, int max) {
			return first();
		}

		@Override
		public TextureAtlasSprite get(RandomSource random) {
			return first();
		}

		@Override
		public TextureAtlasSprite first() {
			return ((TextureAtlas) Minecraft.getInstance()
				.getTextureManager()
				.getTexture(TextureAtlas.LOCATION_PARTICLES))
					.getSprite(Identifier.withDefaultNamespace("missing"));
		}
	};


	public static final Vec3[] CUBE = {
		// TOP
		new Vec3(1, 1, -1), new Vec3(1, 1, 1), new Vec3(-1, 1, 1), new Vec3(-1, 1, -1),

		// BOTTOM
		new Vec3(-1, -1, -1), new Vec3(-1, -1, 1), new Vec3(1, -1, 1), new Vec3(1, -1, -1),

		// FRONT
		new Vec3(-1, -1, 1), new Vec3(-1, 1, 1), new Vec3(1, 1, 1), new Vec3(1, -1, 1),

		// BACK
		new Vec3(1, -1, -1), new Vec3(1, 1, -1), new Vec3(-1, 1, -1), new Vec3(-1, -1, -1),

		// LEFT
		new Vec3(-1, -1, -1), new Vec3(-1, 1, -1), new Vec3(-1, 1, 1), new Vec3(-1, -1, 1),

		// RIGHT
		new Vec3(1, -1, 1), new Vec3(1, 1, 1), new Vec3(1, 1, -1), new Vec3(1, -1, -1) };

	// 26.3 的 ParticleRenderType 只剩一个名称记录，自定义顶点格式钩子被移除，
	// 这里退回标准粒子渲染：烟雾仍会显示，但形状从立方体退化为单个四边形。
	private static final ParticleRenderType RENDER_TYPE = ParticleRenderType.SINGLE_QUADS;

	protected float scale;
	protected boolean hot;

	public CubeParticle(ClientLevel world, double x, double y, double z, double motionX, double motionY, double motionZ) {
		super(world, x, y, z, BLANK_SPRITE.first());
		this.xd = motionX;
		this.yd = motionY;
		this.zd = motionZ;

		setScale(0.2F);
	}

	public void setScale(float scale) {
		this.scale = scale;
		this.setSize(scale * 0.5f, scale * 0.5f);
	}

	public void averageAge(int age) {
		this.lifetime = (int) (age + (random.nextDouble() * 2D - 1D) * 8);
	}

	public void setHot(boolean hot) {
		this.hot = hot;
	}

	private boolean billowing = false;

	@Override
	public void tick() {
		if (this.hot && this.age > 0) {
			if (this.yo == this.y) {
				billowing = true;
				// mc26.3: Particle#stoppedByCollision 变成 private 且没有 setter，无法再手动复位
				if (this.xd == 0 && this.zd == 0) {
					Vec3 diff = Vec3.atLowerCornerOf(BlockPos.containing(x, y, z))
						.add(0.5, 0.5, 0.5)
						.subtract(x, y, z);
					this.xd = -diff.x * 0.1;
					this.zd = -diff.z * 0.1;
				}
				this.xd *= 1.1;
				this.yd *= 0.9;
				this.zd *= 1.1;
			} else if (billowing) {
				this.yd *= 1.2;
			}
		}
		super.tick();
	}

	@Override
	public ParticleRenderType getGroup() {
		return RENDER_TYPE;
	}

	// mc26.3: SingleQuadParticle 改为 abstract getLayer()，粒子落到哪个图集/管线由 Layer 决定。
	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return SingleQuadParticle.Layer.TRANSLUCENT;
	}

	@Override
	public float getQuadSize(float a) {
		return scale;
	}

	public static class Factory implements ParticleProvider<CubeParticleData> {

		// mc26.3: ParticleProvider#createParticle 末尾多了 RandomSource。
		@Override
		public Particle createParticle(CubeParticleData data, ClientLevel world, double x, double y, double z, double motionX,
			double motionY, double motionZ, RandomSource random) {
			CubeParticle particle = new CubeParticle(world, x, y, z, motionX, motionY, motionZ);
			particle.setColor(data.r, data.g, data.b);
			particle.setScale(data.scale);
			particle.averageAge(data.avgAge);
			particle.setHot(data.hot);
			return particle;
		}
	}
}

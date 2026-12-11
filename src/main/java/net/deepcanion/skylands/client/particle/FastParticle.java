
package net.deepcanion.skylands.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.api.distmarker.Dist;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;

@OnlyIn(Dist.CLIENT)
public class FastParticle extends TextureSheetParticle {
	private static final float MAX_VIEW_TILT_DEGREES = 12.0F;
	private final FacingCameraMode limitedPitch = this::setStreakRotation;

	private void setStreakRotation(Quaternionf rotation, Camera camera, float partialTick) {
		// Face the actual camera position horizontally, not the camera's view plane.
		// This also gives radially oriented streaks when looking straight down.
		Vec3 eye = camera.getPosition();
		double dx = eye.x - Mth.lerp((double) partialTick, this.xo, this.x);
		double dy = eye.y - Mth.lerp((double) partialTick, this.yo, this.y);
		double dz = eye.z - Mth.lerp((double) partialTick, this.zo, this.z);
		double horizontal = Math.hypot(dx, dz);
		float yaw = horizontal > 1.0E-6
				? (float) Math.atan2(dx, dz)
				: (180.0F - camera.getYRot()) * Mth.DEG_TO_RAD;
		// Only a small fraction of the actual elevation angle is applied.
		// The quad's local up vector therefore stays within 12 degrees of world Y.
		double elevation = Math.atan2(dy, horizontal);
		float pitch = (float) (-elevation * (MAX_VIEW_TILT_DEGREES / 90.0F));
		rotation.rotationYXZ(yaw, pitch, 0.0F);
	}

	public static FastParticleProvider provider(SpriteSet spriteSet) {
		return new FastParticleProvider(spriteSet);
	}

	public static class FastParticleProvider implements ParticleProvider<SimpleParticleType> {
		private final SpriteSet spriteSet;

		public FastParticleProvider(SpriteSet spriteSet) {
			this.spriteSet = spriteSet;
		}

		public Particle createParticle(SimpleParticleType typeIn, ClientLevel worldIn, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
			return new FastParticle(worldIn, x, y, z, xSpeed, ySpeed, zSpeed, this.spriteSet);
		}
	}

	private final SpriteSet spriteSet;

	protected FastParticle(ClientLevel world, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet) {
		super(world, x, y, z);
		this.spriteSet = spriteSet;
		this.setSize(0.4f, 0.4f);
		this.quadSize *= 3f;
		this.lifetime = 10 + this.random.nextInt(9);
		this.gravity = 0f;
		this.hasPhysics = false;
		this.friction = 1.0F;
		this.xd = vx * 1;
		this.yd = vy * 1;
		this.zd = vz * 1;
		this.pickSprite(spriteSet);
	}

	@Override
	public FacingCameraMode getFacingCameraMode() {
		// Keep the orientation hook correct for renderers that use it directly.
		return this.limitedPitch;
	}

	@Override
	public void render(VertexConsumer buffer, Camera camera, float partialTick) {
		// Do not delegate orientation to the inherited camera-facing render method.
		// The standard quad renderer still handles UVs, light, tint and alpha.
		Quaternionf rotation = new Quaternionf();
		this.setStreakRotation(rotation, camera, partialTick);
		this.renderRotatedQuad(buffer, camera, rotation, partialTick);
	}

	@Override
	public ParticleRenderType getRenderType() {
		return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	public void tick() {
		super.tick();
		this.alpha = Math.max(0.0F, Math.min(1.0F, Math.min(age / 2.0F, (lifetime - age) / 4.0F)));
	}
}

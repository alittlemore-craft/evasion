package io.github.alittlemorecraft.smoke_screens;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

record ExhaustPuff(BlockPos source, Direction facing) implements ParticleOptions {
  static final MapCodec<ExhaustPuff> CODEC =
      RecordCodecBuilder.mapCodec(
          instance ->
              instance
                  .group(
                      BlockPos.CODEC.fieldOf("source").forGetter(ExhaustPuff::source),
                      Direction.CODEC.fieldOf("facing").forGetter(ExhaustPuff::facing))
                  .apply(instance, ExhaustPuff::new));
  static final StreamCodec<RegistryFriendlyByteBuf, ExhaustPuff> STREAM_CODEC =
      StreamCodec.composite(
          BlockPos.STREAM_CODEC,
          ExhaustPuff::source,
          Direction.STREAM_CODEC,
          ExhaustPuff::facing,
          ExhaustPuff::new);

  @Override
  public ParticleType<ExhaustPuff> getType() {
    return SmokeGenerator.EXHAUST_PUFF.get();
  }
}

package io.github.alittlemorecraft.smoke_screens;

record GeneratorSettings(int distance, int radius, boolean emergency) {
  static final int STEPS = 8;
  static final GeneratorSettings DEFAULT = new GeneratorSettings(3, STEPS, false);
  static final int BURST_INTERVAL = 200;

  GeneratorSettings {
    if (distance < 0 || distance > STEPS || radius < 0 || radius > STEPS) {
      throw new IllegalArgumentException("Invalid generator setting");
    }
  }

  GeneratorSettings withDistance(int value) {
    return new GeneratorSettings(value, radius, emergency);
  }

  GeneratorSettings withRadius(int value) {
    return new GeneratorSettings(distance, value, emergency);
  }

  GeneratorSettings withMode(boolean value) {
    return new GeneratorSettings(distance, radius, value);
  }

  int distanceTenths() {
    return 10 + 5 * distance;
  }

  int radiusTenths(boolean advanced) {
    int normal = 10 + Math.round(radius * (advanced ? 35F : 15F) / STEPS);
    return emergency ? 20 + 2 * normal : normal;
  }

  record Changes(int distance, int radius, int mode) {
    private static final int KEEP = -1;

    static Changes between(GeneratorSettings before, GeneratorSettings after) {
      return new Changes(
          before.distance == after.distance ? KEEP : after.distance,
          before.radius == after.radius ? KEEP : after.radius,
          before.emergency == after.emergency ? KEEP : after.emergency ? 1 : 0);
    }

    boolean valid() {
      return distance >= KEEP
          && distance <= STEPS
          && radius >= KEEP
          && radius <= STEPS
          && mode >= KEEP
          && mode <= 1;
    }

    GeneratorSettings apply(GeneratorSettings current) {
      if (!valid()) throw new IllegalArgumentException("Invalid generator changes");
      return new GeneratorSettings(
          distance == KEEP ? current.distance : distance,
          radius == KEEP ? current.radius : radius,
          mode == KEEP ? current.emergency : mode == 1);
    }
  }
}

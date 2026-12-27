package io.github.alittlemorecraft.smoke_screens;

final class GeneratorSettingsTest {
  private GeneratorSettingsTest() {}

  public static void main(String[] args) {
    visit(GeneratorSettings.DEFAULT, GeneratorSettings.DEFAULT, 0);
    var emergency = new GeneratorSettings(0, 0, true);
    visit(emergency, emergency, 0);
    for (int invalid : new int[] {-2, 9, 127}) {
      if (new GeneratorSettings.Changes(invalid, 2, 1).valid()
          || new GeneratorSettings.Changes(2, invalid, 1).valid()
          || new GeneratorSettings.Changes(2, 2, invalid).valid()) {
        throw new AssertionError("Invalid edit accepted");
      }
    }
  }

  private static void visit(GeneratorSettings initial, GeneratorSettings draft, int mask) {
    var changes = GeneratorSettings.Changes.between(initial, draft);
    var committed = changes.apply(initial);
    var expected =
        new GeneratorSettings(
            (mask & 1) == 0 ? initial.distance() : 5,
            (mask & 2) == 0 ? initial.radius() : 4,
            (mask & 4) == 0 ? initial.emergency() : !initial.emergency());
    if (!expected.equals(committed)) throw new AssertionError("Lost edits for " + mask);
    if ((mask & 1) == 0) visit(initial, draft.withDistance(8).withDistance(5), mask | 1);
    if ((mask & 2) == 0) visit(initial, draft.withRadius(1).withRadius(4), mask | 2);
    if ((mask & 4) == 0) visit(initial, draft.withMode(!initial.emergency()), mask | 4);
  }
}

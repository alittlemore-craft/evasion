package io.github.alittlemorecraft.smoke_screens;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.alittlemorecraft.smoke_screens.mixin.GeneratorSettingsScreenMixin;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

final class GeneratorScreen extends Screen {
  private static final int TRACK = 0xFF382319;
  private static final int FRAME = 0xFF906141;
  private static final int SAVED = 0xFF805737;
  private static final int HIGHLIGHT = 0xFFE9B669;
  private static final int PALE = 0xFFFFEDC5;
  private static final int TEXT = 0xFF331B0C;
  private static final int PANEL = 0xFF1D2026;
  private final KineticBlockEntity target;
  private final SmokeGenerator.ChamberData data;
  private final UUID revision;
  private final GeneratorSettings initial;
  private GeneratorSettings draft;
  private int left;
  private int top;
  private int track;
  private int right;
  private int cancel;
  private boolean firePrompt;

  static void open(ScreenEvent.Opening event) {
    if (event.getNewScreen() instanceof GeneratorSettingsScreenMixin screen
        && screen.evasion$getBoard().formatter() instanceof GeneratorSettingsFormatter generator
        && generator.target() instanceof KineticBlockEntity target
        && target instanceof SmokeGenerator.FluidChamber chamber) {
      event.setNewScreen(new GeneratorScreen(target, chamber.data()));
    }
  }

  private GeneratorScreen(KineticBlockEntity target, SmokeGenerator.ChamberData data) {
    super(label("label"));
    this.target = target;
    this.data = data;
    revision = data.revision();
    initial = data.settings();
    draft = initial;
  }

  private static Component label(String key, Object... args) {
    return Component.translatable("block.evasion.generator.settings." + key, args);
  }

  @Override
  protected void init() {
    left = Math.max(10, (width - 400) / 2);
    top = height / 2 - 48;
    track = left + 76;
    right = width - left;
    cancel = width / 2 - 119;
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  @Override
  public void tick() {
    if (target.isRemoved()
        || target.getLevel() != minecraft.level
        || !revision.equals(data.revision())) {
      if (minecraft.player != null) minecraft.player.displayClientMessage(label("changed"), true);
      onClose();
    }
  }

  private int stepX(int step) {
    return track + 24 + Math.round((right - track - 48) * step / (float) GeneratorSettings.STEPS);
  }

  private int step(double x) {
    return Mth.clamp(
        (int) Math.round((x - track - 24) * GeneratorSettings.STEPS / (right - track - 48)),
        0,
        GeneratorSettings.STEPS);
  }

  private boolean edited() {
    return !draft.equals(initial);
  }

  @Override
  public boolean mouseClicked(double x, double y, int button) {
    if (button != 0) return super.mouseClicked(x, y, button);
    double row = y - top;
    if (x >= track && x < right) {
      if (row >= 2 && row < 13) draft = draft.withDistance(step(x));
      else if (row >= 13 && row < 25) draft = draft.withRadius(step(x));
      else if (row >= 29 && row < 48) draft = draft.withMode(x >= (track + right) / 2);
    }
    if (row >= 93 && row < 107) {
      if (x >= cancel && x < cancel + 100) onClose();
      else if (edited() && x >= cancel + 104 && x < cancel + 238) {
        // Do not confirm a newly eligible shot before its price has actually been displayed.
        if (firePrompt != ready()) return true;
        PacketDistributor.sendToServer(
            new GeneratorEdit(
                target.getBlockPos(),
                revision,
                GeneratorSettings.Changes.between(initial, draft),
                firePrompt));
        onClose();
      }
    }
    return true;
  }

  private boolean blocked() {
    return SmokeCoordinates.generatorExhaust(
            target.getLevel(),
            target.getBlockPos(),
            target.getBlockState().getValue(SmokeGenerator.FACING),
            draft.distanceTenths() / 10.0)
        == null;
  }

  private boolean ready() {
    return draft.emergency()
        && target.getSpeed() != 0
        && data.supplied()
        && data.cooldown(target.getLevel().getGameTime()) == 0
        && !blocked();
  }

  private Component status() {
    boolean turning = target.getSpeed() != 0;
    if (!draft.emergency()) return label(turning ? "trail" : "idle");
    int cost = data.burstCost();
    long remaining = data.cooldown(target.getLevel().getGameTime());
    if (remaining > 0) {
      String status =
          !turning
              ? "stopped_timer"
              : !data.supplied() ? "empty_timer" : blocked() ? "blocked_timer" : "cooldown";
      return label(status, (remaining + 19) / 20, cost);
    }
    if (!turning) return label("stopped", cost);
    if (!data.supplied()) return label("empty", cost);
    if (firePrompt) return label("warning", cost);
    return label(blocked() ? "blocked" : "automatic", cost);
  }

  @Override
  public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    super.render(g, mouseX, mouseY, partialTick);
    Component distance = GeneratorSmokeSettings.blocks(draft.distanceTenths());
    Component radius = GeneratorSmokeSettings.blocks(draft.radiusTenths(data.advanced()));
    g.fill(left - 8, top - 16, right + 8, top - 2, PANEL);
    centered(g, label("current", distance, radius), width / 2, top - 13, 0xFFFFF4DF);
    frame(g, left, top, track - 8, top + 27, 0xFFD29B55);
    frame(g, track, top, right, top + 27, TRACK);
    g.drawString(font, label("distance"), left + 6, top + 4, TEXT, false);
    g.drawString(font, label("radius"), left + 6, top + 15, TEXT, false);
    boolean over = mouseX >= track && mouseX < right;
    drawTrack(
        g,
        top + 8,
        distance,
        draft.distance(),
        initial.distance(),
        over && mouseY >= top + 2 && mouseY < top + 13 ? step(mouseX) : -1);
    drawTrack(
        g,
        top + 19,
        radius,
        draft.radius(),
        initial.radius(),
        over && mouseY >= top + 13 && mouseY < top + 25 ? step(mouseX) : -1);
    frame(g, left, top + 29, track - 8, top + 48, 0xFFD29B55);
    g.drawString(font, label("mode"), left + 6, top + 35, TEXT, false);
    frame(g, track, top + 29, right, top + 48, TRACK);
    int mid = (track + right) / 2;
    int selected = draft.emergency() == initial.emergency() ? SAVED : HIGHLIGHT;
    button(
        g,
        track + 3,
        32,
        mid - 1,
        45,
        label("normal"),
        draft.emergency() ? TRACK : selected,
        mouseX,
        mouseY);
    button(
        g,
        mid + 1,
        32,
        right - 3,
        45,
        label("emergency"),
        draft.emergency() ? selected : TRACK,
        mouseX,
        mouseY);
    g.fill(left - 8, top + 53, right + 8, top + 88, PANEL);
    firePrompt = edited() && ready();
    centered(g, status(), width / 2, top + 56, firePrompt ? 0xFFFFD16E : 0xFFFFF4DF);
    centered(g, label(edited() ? "unsaved" : "saved"), width / 2, top + 67, 0xFFF7F1E5);
    centered(
        g,
        label(
            edited() ? "cancel_hint" : "close_hint",
            minecraft.options.keyUse.getTranslatedKeyMessage()),
        width / 2,
        top + 77,
        0xFFC6D3E3);
    button(
        g,
        cancel,
        93,
        cancel + 100,
        107,
        label(edited() ? "cancel" : "close"),
        TRACK,
        mouseX,
        mouseY);
    if (edited())
      button(
          g,
          cancel + 104,
          93,
          cancel + 238,
          107,
          label(firePrompt ? "fire" : "apply"),
          HIGHLIGHT,
          mouseX,
          mouseY);
  }

  private void frame(GuiGraphics g, int x, int y, int end, int bottom, int fill) {
    g.fill(x, y, end, bottom, TRACK);
    g.fill(x + 1, y + 1, end - 1, bottom - 1, HIGHLIGHT);
    g.fill(x + 2, y + 2, end - 2, bottom - 2, FRAME);
    g.fill(x + 3, y + 3, end - 3, bottom - 3, fill);
  }

  private void drawTrack(GuiGraphics g, int y, Component value, int chosen, int saved, int hover) {
    for (int x = track + 5; x < right - 4; x += 2) g.fill(x, y - 3, x + 1, y + 3, 0xFF704833);
    for (int i = 0; i <= GeneratorSettings.STEPS; i++) {
      int x = stepX(i);
      g.fill(x - 3, y - 3, x + 3, y + 3, i == hover ? PALE : 0xFFB68050);
      g.fill(x - 2, y - 2, x + 2, y + 2, TRACK);
    }
    int x = stepX(chosen);
    int half = font.width(value) / 2 + 3;
    boolean changed = chosen != saved;
    g.fill(x - half, y - 5, x + half, y + 5, changed ? HIGHLIGHT : SAVED);
    centered(g, value, x, y - 4, changed ? TEXT : PALE);
  }

  private void button(
      GuiGraphics g,
      int x,
      int y,
      int end,
      int bottom,
      Component title,
      int fill,
      int mouseX,
      int mouseY) {
    boolean hover = mouseX >= x && mouseX < end && mouseY >= top + y && mouseY < top + bottom;
    g.fill(x, top + y, end, top + bottom, hover || fill == HIGHLIGHT ? PALE : FRAME);
    g.fill(x + 1, top + y + 1, end - 1, top + bottom - 1, fill);
    centered(g, title, (x + end) / 2, top + (y + bottom) / 2 - 4, fill == HIGHLIGHT ? TEXT : PALE);
  }

  private void centered(GuiGraphics g, Component text, int x, int y, int color) {
    g.drawString(font, text, x - font.width(text) / 2, y, color, false);
  }
}

package ru.nefthelp.cs2knifes;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;

import ru.nefthelp.cs2knifes.KnifeArchive.Knife;
import ru.nefthelp.cs2knifes.mixin.GuiGraphicsExtractorAccess;

public final class KnifeScreen extends Screen {
    static final ItemStack VANILLA_PREVIEW = new ItemStack(Items.IRON_SWORD);
    private Knife draft = KnifesClient.selected();
    private KnifeGeometry.Clip clip;
    private long clipStarted;
    private int nextClip;
    private boolean importFailed;
    private float yaw = 0.06f;
    private float pitch = 0.28f;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int previewBottom;
    private boolean rotating;
    private boolean saveFailed;

    public KnifeScreen() {
        super(Component.literal("CS2 Knifes"));
    }

    @Override
    protected void init() {
        rotating = false;
        panelWidth = Math.min(290, width - 16);
        panelHeight = Math.min(246, height - 12);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int buttonY = panelY + panelHeight - 29;
        previewBottom = buttonY - 61;
        var families = new LinkedHashMap<String, Knife>();
        for (Knife knife : KnifesClient.knives()) {
            families.merge(knife.family(), knife, (first, next) -> next.id().equals(next.family()) ? next : first);
        }

        int controlsX = panelX + 10;
        int controlsWidth = panelWidth - 20;
        int halfWidth = (controlsWidth - 6) / 2;
        var selector = addRenderableWidget(CycleButton.builder(KnifeScreen::familyLabel, families.get(draft.family()))
                .withValues(new ArrayList<>(families.values()))
                .displayOnlyValue()
                .create(controlsX, buttonY - 48, halfWidth, 20, label("model"), (button, value) -> {
                    choose(value);
                    rebuildWidgets();
                }));
        selector.active = families.size() > 1;
        var variants = KnifesClient.knives().stream().filter(knife -> knife.family().equals(draft.family())).toList();
        var skins = addRenderableWidget(CycleButton.builder(KnifeScreen::skinLabel, draft)
                .withValues(variants)
                .displayOnlyValue()
                .create(controlsX + halfWidth + 6, buttonY - 48, halfWidth, 20, label("skin"), (button, value) -> choose(value)));
        skins.active = variants.size() > 1;

        var play = addRenderableWidget(Button.builder(label("play"), button -> {
            var clips = draft.geometry().inspections();
            clip = clips.get(Math.floorMod(nextClip++, clips.size()));
            clipStarted = System.nanoTime();
        }).bounds(controlsX, buttonY - 24, controlsWidth, 20).build());
        play.active = draft.geometry() != null && !draft.geometry().inspections().isEmpty();
        int buttonWidth = (panelWidth - 26) / 2;
        addRenderableWidget(Button.builder(label("apply"), button -> {
            if (KnifesClient.select(draft)) {
                onClose();
            } else {
                saveFailed = true;
            }
        }).bounds(panelX + 10, buttonY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(label("cancel"), button -> onClose())
                .bounds(panelX + 16 + buttonWidth, buttonY, buttonWidth, 20).build());
        addRenderableWidget(Button.builder(label("glow"), button -> Minecraft.getInstance().gui.setScreen(new GlowScreen(this)))
                .bounds(panelX + panelWidth - 82, panelY + 4, 72, 16).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xB0101218);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF202633);
        graphics.outline(panelX, panelY, panelWidth, panelHeight, 0xFF4A5C71);

        int centerX = panelX + panelWidth / 2;
        int previewTop = panelY + 27;
        graphics.centeredText(font, title, centerX, panelY + 9, 0xFFF2F6FC);
        if (previewBottom > previewTop) {
            graphics.fillGradient(panelX + 10, previewTop, panelX + panelWidth - 10, previewBottom,
                    0xFF141922, 0xFF333F50);
            if (draft.geometry() == null) {
                graphics.fakeItem(VANILLA_PREVIEW, centerX - 8, (previewTop + previewBottom) / 2 - 8);
            } else if (KnifesClient.loadTexture(draft)) {
                float elapsed = KnifesClient.secondsSince(clipStarted);
                if (clip != null && elapsed >= clip.duration()) clip = null;
                var frame = new KnifeRenderer.Frame(draft, clip, elapsed);
                var state = new KnifePreviewRenderer.State(panelX + 10, previewTop, panelX + panelWidth - 10,
                        previewBottom, (previewBottom - previewTop) * 1.03f, previewTransform(), frame);
                ((GuiGraphicsExtractorAccess) graphics).cs2Knifes$getGuiRenderState().addPicturesInPictureState(state);
            }
        }
        String hint = importFailed ? "import_failed" : saveFailed ? "save_failed"
                : KnifesClient.knives().size() == 1 ? "import" : "drag";
        graphics.centeredText(font, label(hint), centerX, previewBottom + 2,
                importFailed || saveFailed ? 0xFFFF9A9A : 0xFFC6D2E0);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // The panel draws its own backdrop.
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.x() >= panelX + 10 && event.x() < panelX + panelWidth - 10
                && event.y() >= panelY + 27 && event.y() < previewBottom) {
            rotating = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (rotating) {
            yaw = (yaw + (float) deltaX * 0.035f) % ((float) Math.PI * 2);
            pitch = Math.clamp(pitch + (float) deltaY * 0.035f, -1.5f, 1.5f);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (rotating && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            rotating = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private Matrix4f previewTransform() {
        var result = new Matrix4f().rotateX(pitch).rotateY(yaw).rotateZ(-0.74f);
        return draft.geometry().lengthAlongX() ? result.rotateZ(1.57f) : result.rotateY(1.21f).rotateX(1.57f);
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (files.size() != 1) return;
        try {
            KnifesClient.importArchive(files.getFirst());
            var imported = KnifesClient.knives();
            choose(imported.stream().filter(knife -> knife.id().equals("cs2_wt_butterfly"))
                    .findFirst().orElse(imported.get(1)));
            rebuildWidgets();
        } catch (IOException error) {
            importFailed = true;
        }
    }

    private void choose(Knife knife) {
        draft = knife;
        clip = null;
        nextClip = 0;
        saveFailed = false;
        importFailed = false;
    }

    private static Component familyLabel(Knife knife) {
        return knife == Knife.VANILLA ? knife.name() : Component.literal(knife.label().split(" \\| ", 2)[0]);
    }

    private static Component skinLabel(Knife knife) {
        if (knife == Knife.VANILLA) return label("default_skin");
        var parts = knife.label().split(" \\| ", 2);
        return parts.length == 1 ? label("default_skin") : Component.literal(parts[1]);
    }

    private static Component label(String name) {
        return Component.translatable("cs2_knifes.menu." + name);
    }
}

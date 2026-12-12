package ru.nefthelp.cs2knifes;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

public final class KnifeScreen extends Screen {
    private Knife draft = KnifesClient.selected();
    private ItemStack preview = previewStack(draft);
    private float yaw = 0.46f;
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
        panelHeight = Math.min(222, height - 12);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int buttonY = panelY + panelHeight - 29;
        previewBottom = buttonY - 38;
        var selector = addRenderableWidget(CycleButton.builder(Knife::label, draft)
                .withValues(Knife.values())
                .create(panelX + 10, buttonY - 25, panelWidth - 20, 20, label("model"), (button, value) -> {
                    draft = value;
                    preview = previewStack(value);
                    saveFailed = false;
                }));
        setInitialFocus(selector);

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
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xB0101218);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF202633);
        graphics.outline(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF4A5C71);

        int centerX = panelX + panelWidth / 2;
        int previewTop = panelY + 27;
        graphics.centeredText(font, title, centerX, panelY + 9, 0xFFF2F6FC);
        if (previewBottom > previewTop) {
            graphics.fillGradient(panelX + 10, previewTop, panelX + panelWidth - 10, previewBottom,
                    0xFF141922, 0xFF333F50);
            float scale = Math.max(1f, Math.min(6f, (previewBottom - previewTop) / 17f));
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(centerX, (previewTop + previewBottom) / 2f);
            pose.scale(scale);
            graphics.fakeItem(preview, -8, -8);
            pose.popMatrix();
        }
        graphics.centeredText(font, label(saveFailed ? "save_failed" : "drag"),
                centerX, previewBottom + 3, saveFailed ? 0xFFFF9A9A : 0xFFC6D2E0);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // The panel draws its own backdrop.
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && event.x() >= panelX + 10 && event.x() < panelX + panelWidth - 10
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
        if (rotating && event.button() == 0) {
            rotating = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public boolean isPreview(ItemStack stack) {
        return stack == preview;
    }

    public Matrix4f previewTransform() {
        return new Matrix4f().rotateX(pitch).rotateY(yaw);
    }

    private static ItemStack previewStack(Knife knife) {
        var stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, knife.model());
        return stack;
    }

    private static Component label(String name) {
        return Component.translatable("cs2_knifes.menu." + name);
    }
}

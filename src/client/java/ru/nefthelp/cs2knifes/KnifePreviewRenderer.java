package ru.nefthelp.cs2knifes;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4fc;

final class KnifePreviewRenderer extends PictureInPictureRenderer<KnifePreviewRenderer.State> {
    record State(int x0, int y0, int x1, int y1, float scale, Matrix4fc transform,
                 KnifeRenderer.Frame frame) implements PictureInPictureRenderState {
        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }

        @Override
        public ScreenRectangle bounds() {
            return PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea());
        }
    }

    @Override
    public Class<State> getRenderStateClass() {
        return State.class;
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height * 0.5f;
    }

    @Override
    protected void renderToTexture(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.scale(1, -1, 1);
        pose.mulPose(state.transform());
        KnifeRenderer.INSTANCE.submitPreview(state.frame(), pose, collector, 0x00F000F0, OverlayTexture.NO_OVERLAY);
    }

    @Override
    protected String getTextureLabel() {
        return "CS2 Knifes preview";
    }
}

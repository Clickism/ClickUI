package de.clickism.clickui.elements;

import com.mojang.blaze3d.systems.RenderSystem;
import de.clickism.clickui.UiElement;
import de.clickism.clickui.layout.Size;
import de.clickism.clickui.render.RenderContext;
import net.minecraft.resources.Identifier;

/**
 * A UI element that displays an image from a specified texture resource.
 */
public class Image extends UiElement<Image> {
    private Identifier texture;
    private final int width;
    private final int height;

    private boolean keepAspectRatio = false;

    /**
     * Creates a new Image element with the specified texture.
     *
     * @param texture the resource location of the texture to display
     */
    public Image(Identifier texture, int width, int height) {
        this.texture = texture;
        this.width = width;
        this.height = height;
    }

    /**
     * Sets whether to keep the aspect ratio of the image when growing.
     *
     * @param keepAspectRatio true to keep the aspect ratio, false otherwise
     * @return this Image element for method chaining
     */
    public Image keepAspectRatio(boolean keepAspectRatio) {
        this.keepAspectRatio = keepAspectRatio;
        return this;
    }

    /**
     * Sets the texture of the image.
     *
     * @param texture the new texture resource location
     * @return this Image element for method chaining
     */
    public Image texture(Identifier texture) {
        this.texture = texture;
        invalidateLayout();
        return this;
    }

    @Override
    public Size intrinsicSize() {
        if (texture == null || width <= 0 || height <= 0) {
            return Size.ZERO;
        }
        if (keepAspectRatio) {
            // Get current width from bounds if laid out, otherwise fall back to natural width
            var currentWidth = bounds().width() - padding().horizontal();
            if (currentWidth <= 0) {
                currentWidth = width;
            }
            // Calculate height based on aspect ratio
            var aspectRatio = (double) height / width;
            var calculatedHeight = (int) Math.round(currentWidth * aspectRatio);
            // Check that height is less than maxHeight
            int maxHeight = effectiveMaxSize().height() - padding().vertical();
            if (maxHeight > 0 && calculatedHeight > maxHeight) {
                calculatedHeight = maxHeight;
                // Recalculate width based on new height
                currentWidth = (int) Math.round(calculatedHeight / aspectRatio);
            }
            return new Size(Math.max(0, currentWidth), Math.max(0, calculatedHeight));
        }
        return new Size(width, height);
    }

    @Override
    public Size defaultMinSize() {
        // Don't shrink by default; include padding to match layout contract
        var intrinsic = intrinsicSize();
        return new Size(
            intrinsic.width() + padding().horizontal(),
            intrinsic.height() + padding().vertical()
        );
    }

    @Override
    public void render(RenderContext context) {
        if (texture == null) return;
        var graphics = context.graphics();
        var bounds = bounds();
        var padding = padding();
        var renderWidth = bounds.width() - padding.horizontal();
        var renderHeight = bounds.height() - padding.vertical();
        if (renderWidth <= 0 || renderHeight <= 0) return;
        // Override render to enable blending for semi-transparent textures
        // TODO: Check if transparency works!
        //? if < 26.1 {
        /*RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        *///?}
        // Render image
        graphics.renderImage(
            texture,
            bounds.x() + padding.left(),
            bounds.y() + padding.top(),
            renderWidth,
            renderHeight
        );
        // Revert blending
        //? if < 26.1
        //RenderSystem.disableBlend();
    }
}

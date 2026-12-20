package de.clickism.clickui.elements;

import de.clickism.clickui.UiElement;
import de.clickism.clickui.layout.Rect;
import de.clickism.clickui.layout.Size;
import de.clickism.clickui.layout.Sizing;
import de.clickism.clickui.render.RenderContext;
import net.minecraft.resources.Identifier;
//? if <26.1
//import com.mojang.blaze3d.systems.RenderSystem;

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
            double aspectRatio = (double) height / width;
            var max = effectiveMaxSize();
            int maxWidth = max.width() == Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : Math.max(0, max.width() - padding().horizontal());
            int maxHeight = max.height() == Integer.MAX_VALUE
                ? Integer.MAX_VALUE
                : Math.max(0, max.height() - padding().vertical());

            // Natural width constrained by explicit sizing, without reading stale bounds().width()
            int intrinsicWidth = width;
            if (height().type() == Sizing.Type.FIXED) {
                int fixedHeight = Math.max(0, height().fixed() - padding().vertical());
                intrinsicWidth = (int) Math.round(fixedHeight / aspectRatio);
            }
            if (intrinsicWidth > maxWidth) {
                intrinsicWidth = maxWidth;
            }
            int naturalHeight = (int) Math.round(intrinsicWidth * aspectRatio);
            if (naturalHeight > maxHeight) {
                naturalHeight = maxHeight;
                intrinsicWidth = (int) Math.round(naturalHeight / aspectRatio);
            }

            // Height follows the laid-out width (resolved before measureIntrinsicHeights) when available
            int layoutWidth = bounds().width() - padding().horizontal();
            int widthForHeight = layoutWidth > 0
                ? layoutWidth
                : intrinsicWidth;
            int intrinsicHeight = (int) Math.round(widthForHeight * aspectRatio);
            if (intrinsicHeight > maxHeight) {
                intrinsicHeight = maxHeight;
            }
            return new Size(Math.max(0, intrinsicWidth), Math.max(0, intrinsicHeight));
        }
        return new Size(width, height);
    }

    @Override
    public Size defaultMinSize() {
        if (texture == null || width <= 0 || height <= 0) {
            return Size.ZERO;
        }
        if (keepAspectRatio) {
            // Allow aspect-ratio images to shrink to fit smaller containers
            return new Size(padding().horizontal(), padding().vertical());
        }
        // Don't shrink by default; include padding to match layout contract
        return new Size(
            width + padding().horizontal(),
            height + padding().vertical()
        );
    }

    /**
     * Returns the rectangle in which the texture itself is actually drawn in layout coordinates,
     * accounting for padding and aspect-ratio fitting when {@code keepAspectRatio} is enabled.
     *
     * @return the drawn image rectangle, or {@link Rect#ZERO} if the image has no drawable area
     */
    public Rect imageBounds() {
        var bounds = bounds();
        var padding = padding();
        int renderWidth = bounds.width() - padding.horizontal();
        int renderHeight = bounds.height() - padding.vertical();
        if (renderWidth <= 0 || renderHeight <= 0) {
            return Rect.ZERO;
        }
        int drawX = bounds.x() + padding.left();
        int drawY = bounds.y() + padding.top();
        int drawWidth = renderWidth;
        int drawHeight = renderHeight;
        if (keepAspectRatio && width > 0 && height > 0) {
            double scale = Math.min((double) renderWidth / width, (double) renderHeight / height);
            drawWidth = Math.min(renderWidth, Math.max(1, (int) Math.round(width * scale)));
            drawHeight = Math.min(renderHeight, Math.max(1, (int) Math.round(height * scale)));
            drawX += (renderWidth - drawWidth) / 2;
            drawY += (renderHeight - drawHeight) / 2;
        }
        return new Rect(drawX, drawY, drawWidth, drawHeight);
    }

    /**
     * Returns the rectangle in which the texture itself is actually drawn in screen coordinates,
     * accounting for ancestor scroll offsets, padding, and aspect-ratio fitting.
     *
     * @return the drawn image rectangle in screen coordinates, or {@link Rect#ZERO} if not drawable
     */
    public Rect imageRenderBounds() {
        var local = imageBounds();
        if (local.isEmpty()) {
            return Rect.ZERO;
        }
        var screenPos = renderPosition();
        int offsetX = local.x() - bounds().x();
        int offsetY = local.y() - bounds().y();
        return new Rect(screenPos.x() + offsetX, screenPos.y() + offsetY, local.width(), local.height());
    }

    @Override
    public void render(RenderContext context) {
        if (texture == null) return;
        var rect = imageBounds();
        if (rect.isEmpty()) return;
        var graphics = context.graphics();
        // Override render to enable blending for semi-transparent textures
        // TODO: Check if transparency works!
        //? if <26.1 {
        /*RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        *///?}
        // Render image
        graphics.renderImage(
            texture,
            rect.x(),
            rect.y(),
            rect.width(),
            rect.height()
        );
        // Revert blending
        //? if <26.1
        //RenderSystem.disableBlend();
    }
}

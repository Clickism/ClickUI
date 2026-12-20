package de.clickism.clickui.render.style;

import de.clickism.clickui.UiColor;
import de.clickism.clickui.UiElement;
import de.clickism.clickui.render.RenderContext;
import de.clickism.clickui.style.*;

public class StyleRenderer {
    private final UiElement<?> element;
    private final RenderContext context;

    public StyleRenderer(UiElement<?> element, RenderContext context) {
        this.element = element;
        this.context = context;
    }

    public void renderElement() {
        var style = element.elementStyle().resolve(StyleContext.of(element));
        context.graphics().withAlpha(style.get(StyleProperty.ALPHA), () -> {
            // Render background only if visible
            var background = style.get(StyleProperty.BACKGROUND_COLOR);
            if (background != null && background.alpha() > 0f) {
                renderBackground(background.color());
            }

            // Render pre-hooks
            var hooks = style.renderHooks();
            for (var hook : hooks) {
                if (hook.type() == RenderHook.Type.PRE) {
                    hook.renderer().render(context, element);
                }
            }

            // Render element itself
            element.render(context);

            // Render overlay only if visible
            var overlay = style.get(StyleProperty.OVERLAY_COLOR);
            if (overlay != null && overlay.alpha() > 0f) {
                renderBackground(overlay.color());
            }

            // Render border only if at least one side has visible color
            var borderColor = style.get(StyleProperty.BORDER_COLOR);
            if (hasVisibleBorderColor(borderColor)) {
                var borderWidth = style.get(StyleProperty.BORDER_WIDTH);
                var borderPosition = style.get(StyleProperty.BORDER_POSITION);

                var border = FourSided.of(
                    new Border(borderWidth.top(), borderPosition.top(), borderColor.top()),
                    new Border(borderWidth.right(), borderPosition.right(), borderColor.right()),
                    new Border(borderWidth.bottom(), borderPosition.bottom(), borderColor.bottom()),
                    new Border(borderWidth.left(), borderPosition.left(), borderColor.left())
                );

                new BorderRenderer(context, element.bounds(), border).render();
            }

            // Render post-hooks
            for (var hook : hooks) {
                if (hook.type() == RenderHook.Type.POST) {
                    hook.renderer().render(context, element);
                }
            }
        });
    }

    private static boolean hasVisibleBorderColor(FourSided<UiColor> borderColor) {
        return (borderColor.top() != null && borderColor.top().alpha() > 0f)
               || (borderColor.right() != null && borderColor.right().alpha() > 0f)
               || (borderColor.bottom() != null && borderColor.bottom().alpha() > 0f)
               || (borderColor.left() != null && borderColor.left().alpha() > 0f);
    }

    protected void renderBackground(int color) {
        context.graphics().fill(
            element.bounds().x(),
            element.bounds().y(),
            element.bounds().x() + element.bounds().width(),
            element.bounds().y() + element.bounds().height(),
            color
        );
    }
}

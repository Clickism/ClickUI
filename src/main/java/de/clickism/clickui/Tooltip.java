package de.clickism.clickui;

import de.clickism.clickui.elements.Box;
import de.clickism.clickui.elements.Text;
import de.clickism.clickui.render.RenderContext;
import net.minecraft.network.chat.Component;

import java.util.function.Function;
import java.util.function.Supplier;

public abstract class Tooltip {
    public static final int DEFAULT_MAX_WIDTH = 200;
    private int delay = 0;
    private boolean background = true;

    private UiElement<?> cachedElement = null;

    public int delay() {
        return delay;
    }

    public Tooltip delay(int delay) {
        this.delay = delay;
        return this;
    }

    public boolean background() {
        return background;
    }

    public Tooltip background(boolean background) {
        this.background = background;
        return this;
    }

    /**
     * Returns the layout-cached element for this tooltip, or creates a new one if it doesn't exist.
     *
     * @param context the render context
     * @return the cached element
     */
    public UiElement<?> cachedElement(RenderContext context) {
        var element = element(context);
        if (cachedElement != null && cachedElement != element) {
            cachedElement.invalidateLayout();
        }
        cachedElement = element;
        return cachedElement;
    }

    /**
     * Returns the element of this tooltip.
     *
     * @param context the render context
     * @return the element
     */
    protected abstract UiElement<?> element(RenderContext context);

    public static Tooltip of(Function<RenderContext, UiElement<?>> elementSupplier) {
        return new Tooltip() {
            @Override
            public UiElement<?> element(RenderContext context) {
                return elementSupplier.apply(context);
            }
        };
    }

    public static Tooltip of(UiElement<?> element) {
        return of(context -> element);
    }

    public static Tooltip of(Supplier<UiElement<?>> elementSupplier) {
        return of(context -> elementSupplier.get());
    }

    public static Tooltip of(String text) {
        return of(Component.literal(text));
    }

    public static Tooltip of(Component text) {
        return of(context -> componentTooltip(text));
    }

    private static UiElement<?> componentTooltip(Component component) {
        return new Box()
            .maxWidth(DEFAULT_MAX_WIDTH)
            .children(
                new Text(component)
            );
    }
}

package de.clickism.clickui.event;

import de.clickism.clickui.UiElement;
import de.clickism.clickui.layout.Point;
import org.jetbrains.annotations.Nullable;

/**
 * A utility class for performing hit testing on UI elements.
 */
public class HitTester {

    // TODO: Use optional hit test result to avoid nulls
    @Nullable
    public HitTestResult hitTest(UiElement<?> element, int mouseX, int mouseY) {
        return hitTest(element, new Point(mouseX, mouseY));
    }

    @Nullable
    private HitTestResult hitTest(UiElement<?> element, Point mouse) {
        var bounds = element.bounds();
        var containsMouse = bounds.contains(mouse);

        if (element.clipsChildren() && !containsMouse) {
            return null;
        }

        // If this element renders on top of its children, hit-test it before its children
        if (element.renderChildrenFirst() && containsMouse && element.hitTestable()) {
            return new HitTestResult(element, mouse.x(), mouse.y());
        }

        // Search children in reverse order
        var children = element.children();
        var childMouse = element.toChildRenderCoordinates(mouse);
        for (int i = children.size() - 1; i >= 0; i--) {
            var child = children.get(i);
            var result = hitTest(child, childMouse);

            if (result != null) {
                return result;
            }
        }

        if (!containsMouse) return null;

        // If no child was hit, take this element as the target.
        if (element.hitTestable()) {
            return new HitTestResult(element, mouse.x(), mouse.y());
        }
        return null;
    }
}

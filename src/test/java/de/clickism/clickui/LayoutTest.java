package de.clickism.clickui;

import de.clickism.clickui.elements.Grid;
import de.clickism.clickui.elements.Image;
import de.clickism.clickui.layout.*;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LayoutTest implements BaseComponents {

    private final LayoutEngine engine = new LayoutEngine();

    @Test
    void growPreservesMinMaxRegardlessOfCallOrder() {
        var boxA = box().maxWidth(200).minWidth(50).growWidth();
        var boxB = box().growWidth().maxWidth(200).minWidth(50);

        assertEquals(Sizing.Type.GROW, boxA.width().type());
        assertEquals(50, boxA.width().min());
        assertEquals(200, boxA.width().max());
        assertEquals(boxB.width(), boxA.width());

        var root = box().width(400).height(100).horizontal().children(boxA);
        engine.layout(root);
        assertEquals(200, boxA.bounds().width());
    }

    @Test
    void wrappedHorizontalContainerDoesNotCorruptWidthOrAddPhantomGap() {
        var c1 = box().width(60).height(40);
        var c2 = box().width(60).height(40);
        var c3 = box().width(60).height(40);

        // Available inner width is 150 -> c1 (60) + gap (10) + c2 (60) = 130 fits on line 1;
        // c3 (60) wraps to line 2 with NO leading gap (so line 2 mainSize is 60, not 70).
        var container = box()
            .horizontal()
            .width(150)
            .wrapChildren(true)
            .childGap(10)
            .mainAlign(Align.END)
            .children(c1, c2, c3);

        engine.layout(container);

        // Width must stay 150
        assertEquals(150, container.bounds().width());
        // Two lines of height 40 + 10 gap = 90
        assertEquals(90, container.bounds().height());
        // Line 1 right-aligned in 150: remaining = 150 - 130 = 20 -> c1 at x=20, c2 at x=90
        assertEquals(20, c1.bounds().x());
        assertEquals(90, c2.bounds().x());
        // Line 2 right-aligned in 150: remaining = 150 - 60 = 90 -> c3 at x=90
        assertEquals(90, c3.bounds().x());
        assertEquals(50, c3.bounds().y());
    }

    @Test
    void wrappedContainerRespectsMaxHeight() {
        var container = box()
            .horizontal()
            .width(100)
            .maxHeight(50)
            .wrapChildren(true)
            .childGap(10)
            .children(
                box().size(60),
                box().size(60)
            );

        engine.layout(container);
        assertEquals(50, container.bounds().height());
    }

    @Test
    void leadingAbsoluteChildDoesNotInjectPhantomGap() {
        var abs = box().absolute(5, 5).size(10);
        var first = box().size(30);
        var second = box().size(30);

        var container = box()
            .horizontal()
            .width(100)
            .childGap(10)
            .mainAlign(Align.START)
            .children(abs, first, second);

        engine.layout(container);

        assertEquals(5, abs.bounds().x());
        assertEquals(0, first.bounds().x());
        assertEquals(40, second.bounds().x());
    }

    @Test
    void horizontalScrollableBoxDoesNotShrinkChildrenVertically() {
        var tallChild = box().width(50).height(300);
        var scrollBox = box()
            .horizontal()
            .scrollable(true)
            .width(200)
            .height(100)
            .children(tallChild);

        engine.layout(scrollBox);
        assertEquals(300, tallChild.bounds().height());
    }

    @Test
    void centeredScrollableBoxDoesNotPushOverflowingContentAboveOrigin() {
        var tallChild = box().width(50).height(300);
        var scrollBox = box()
            .vertical()
            .scrollable(true)
            .alignCenter()
            .width(200)
            .height(100)
            .children(tallChild);

        engine.layout(scrollBox);
        assertTrue(tallChild.bounds().y() >= scrollBox.bounds().y(),
            "Overflowing child y=" + tallChild.bounds().y() + " should not be above container y=" + scrollBox.bounds().y());
    }

    @Test
    void uiElementTreePrepareRenderDetachesTemporaryScreenWrapper() {
        var root = box().grow();
        var tree = new UiElementTree(root);

        tree.prepareRender(800, 600);

        assertNull(root.parent(), "Root should be detached from temporary screen wrapper after layout");
        assertSame(root, root.root());
        assertFalse(root.dirtyLayout());
        assertEquals(800, root.bounds().width());
        assertEquals(600, root.bounds().height());
    }

    @Test
    void gridValidationClearAndRebuild() {
        assertThrows(IllegalArgumentException.class, () -> new Grid(0));
        assertThrows(IllegalArgumentException.class, () -> new Grid(-2));

        var g = grid(2);
        assertThrows(IllegalArgumentException.class, () -> g.columns(0));

        var a = box().size(10);
        var b = box().size(10);
        var c = box().size(10);
        g.children(a, b, c).childGap(6);

        assertEquals(2, g.children().size()); // 2 rows
        assertEquals(6, g.children().get(0).childGap());

        // addFirst prepends before existing elements
        var first = box().size(10);
        g.addFirst(first);
        assertSame(first, g.children().get(0).children().get(0));

        // clear() must also clear internal gridChildren so old children don't come back
        g.clear();
        assertTrue(g.children().isEmpty());
        var fresh = box().size(10);
        g.add(fresh);
        assertEquals(1, g.children().size());
        assertEquals(1, g.children().get(0).children().size());
        assertSame(fresh, g.children().get(0).children().get(0));
    }

    @Test
    void imageKeepAspectRatioWorksOnFirstLayoutPass() {
        //? if >= 1.21.1 {
        var texture = Identifier.withDefaultNamespace("textures/block/stone.png");
        //?} else
        //var texture = Identifier.tryParse("textures/block/stone.png");
        var img = new Image(texture, 64, 32)
            .keepAspectRatio(true);

        var root = box().width(200).height(200).children(img);
        engine.layout(root);

        assertEquals(64, img.bounds().width());
        assertEquals(32, img.bounds().height());

        // Zero-dimension image should not divide by zero
        var emptyImg = new Image(texture, 0, 0)
            .keepAspectRatio(true);
        assertEquals(Size.ZERO, emptyImg.intrinsicSize());
    }

    @Test
    void rectIsEmptyHandlesZeroAndNegativeDimensions() {
        assertTrue(Rect.ZERO.isEmpty());
        assertTrue(new Rect(0, 0, -5, 10).isEmpty());
        assertTrue(new Rect(0, 0, 10, -5).isEmpty());
        assertTrue(new Rect(0, 0, -5, -5).isEmpty());
        assertFalse(new Rect(0, 0, 1, 1).isEmpty());
    }
}

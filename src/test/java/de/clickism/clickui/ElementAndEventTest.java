package de.clickism.clickui;

import de.clickism.clickui.event.EventListener;
import de.clickism.clickui.event.EventManager;
import de.clickism.clickui.event.EventState;
import de.clickism.clickui.event.HitTester;
import de.clickism.clickui.event.events.MouseClickEvent;
import de.clickism.clickui.layout.Rect;
import de.clickism.clickui.render.RenderContext;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ElementAndEventTest implements BaseComponents {

    @Test
    void addFirstAddLastAndCycleProtection() {
        var parent = box();
        var a = box();
        var b = box();
        var c = box();

        parent.addLast(b);
        parent.addFirst(a);
        parent.addLast(c);

        assertEquals(List.of(a, b, c), parent.children());

        // Re-adding existing child moves it without duplicating
        parent.addFirst(c);
        assertEquals(List.of(c, a, b), parent.children());
        assertEquals(3, parent.children().size());

        // Self-parenting and ancestor cycles are rejected
        assertThrows(IllegalArgumentException.class, () -> parent.add(parent));
        assertThrows(IllegalArgumentException.class, () -> a.add(parent));
    }

    @Test
    void disabledStateInheritsFromAncestors() {
        var parent = box();
        var child = box();
        var grandChild = box();
        parent.add(child.add(grandChild));

        assertFalse(grandChild.disabled());

        parent.disabled(true);
        assertTrue(parent.disabledSelf());
        assertFalse(grandChild.disabledSelf());
        assertTrue(child.disabled());
        assertTrue(grandChild.disabled());

        parent.disabled(false);
        assertFalse(grandChild.disabled());
    }

    @Test
    void hitTesterRespectsRenderChildrenFirstAndClipping() {
        var hitTester = new HitTester();

        var parent = new TestOverlayElement();
        var child = box();
        parent.add(child);
        parent.bounds(new Rect(0, 0, 100, 100));
        child.bounds(new Rect(10, 10, 50, 50));

        // Normal order: child wins
        assertSame(child, hitTester.hitTest(parent, 20, 20).target());

        // renderChildrenFirst(true): parent renders on top, so parent wins
        parent.renderChildrenFirst(true);
        assertSame(parent, hitTester.hitTest(parent, 20, 20).target());

        // Clipped scrollable parent blocks hits outside its own bounds
        var scroller = box().scrollable(true);
        var outsideChild = box();
        scroller.add(outsideChild);
        scroller.bounds(new Rect(0, 0, 50, 50));
        outsideChild.bounds(new Rect(0, 60, 50, 50));
        assertNull(hitTester.hitTest(scroller, 25, 75));
    }

    @Test
    void eventManagerHandlesMutationDuringDispatch() {
        var manager = new EventManager();
        var calls = new ArrayList<String>();
        var box = box();

        @SuppressWarnings("unchecked")
        EventListener<MouseClickEvent>[] selfRef = new EventListener[1];
        selfRef[0] = event -> {
            calls.add("first");
            manager.removeListener(MouseClickEvent.class, selfRef[0]);
            manager.registerListener(MouseClickEvent.class, e -> calls.add("added"));
        };
        manager.registerListener(MouseClickEvent.class, selfRef[0]);
        manager.registerListener(MouseClickEvent.class, e -> calls.add("second"));

        assertTrue(manager.hasListeners(MouseClickEvent.class));
        assertDoesNotThrow(() -> manager.fireEvent(new MouseClickEvent(box, 0, 0, 1, new EventState())));
        assertEquals(List.of("first", "second"), calls);
    }

    @Test
    void stateSkipsCallbackWhenValueUnchanged() {
        var calls = new AtomicInteger();
        var state = new State<>("hello", v -> calls.incrementAndGet());

        state.update("hello");
        assertEquals(0, calls.get());

        state.update("world");
        assertEquals(1, calls.get());
        assertEquals("world", state.get());
    }

    @Test
    void uiComponentRebuildsAndMemoizes() {
        var component = new TestCounterComponent();
        component.rebuildIfNeeded();
        assertEquals(1, component.buildCount);
        var memoizedFirst = component.memoizedBox;

        // No-op update does not rebuild
        component.count.update(0);
        component.rebuildIfNeeded();
        assertEquals(1, component.buildCount);

        // Actual state update triggers rebuild while keeping memoized instance
        component.count.update(1);
        component.rebuildIfNeeded();
        assertEquals(2, component.buildCount);
        assertSame(memoizedFirst, component.memoizedBox);
    }

    @Test
    void dragSurvivesComponentRebuildDetachingElement() {
        var events = new ArrayList<String>();
        var parentComponent = new TestDraggableRebuildComponent(events);
        parentComponent.rebuildIfNeeded();

        var tracker = new UiEventHandler.DragTracker(parentComponent);
        var initialChild = parentComponent.childLeaf;

        // Start dragging the non-memoized child leaf, then rebuild the parent component
        tracker.start(initialChild, 10, 10, 0);
        parentComponent.invalidateTree();
        parentComponent.rebuildIfNeeded();
        assertNotSame(initialChild, parentComponent.childLeaf);
        assertNull(initialChild.parent());

        // Dragging and releasing should still propagate to the element and its captured parent
        assertTrue(tracker.drag(25, 30, 15, 20, 0));
        tracker.end(25, 30, 0);
        assertFalse(tracker.drag(30, 35, 5, 5, 0));

        assertEquals(List.of(
            "child:start", "parent:start",
            "child:drag", "parent:drag",
            "child:end", "parent:end"
        ), events);
    }

    private static class TestDraggableRebuildComponent extends UiComponent<TestDraggableRebuildComponent> {
        private final List<String> events;
        UiElement<?> childLeaf;

        TestDraggableRebuildComponent(List<String> events) {
            this.events = events;
            onDragStart(e -> events.add("parent:start"));
            onDrag(e -> events.add("parent:drag"));
            onDragEnd(e -> events.add("parent:end"));
        }

        @Override
        protected void build() {
            childLeaf = box()
                .onDragStart(e -> events.add("child:start"))
                .onDrag(e -> events.add("child:drag"))
                .onDragEnd(e -> events.add("child:end"));
            add(childLeaf);
        }
    }

    private static class TestOverlayElement extends UiElement<TestOverlayElement> {
        @Override
        public void render(RenderContext context) {
        }
    }

    private static class TestCounterComponent extends UiComponent<TestCounterComponent> {
        final State<Integer> count = state(0);
        int buildCount = 0;
        UiElement<?> memoizedBox;

        @Override
        protected void build() {
            buildCount++;
            memoizedBox = memo("box", this::box);
            add(memoizedBox);
        }
    }
}

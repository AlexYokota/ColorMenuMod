package ColorMenu.modclass.patch;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;

public class TileDrawContext {

    public static class Entry {

        public final GameObject object;
        public final int layerID;

        public Entry(GameObject object, int layerID) {
            this.object = object;
            this.layerID = layerID;
        }
    }

    public static class Frame {

        public final Level level;
        public final int tileX;
        public final int tileY;
        public final List<Entry> candidates;

        public Frame(Level level, int tileX, int tileY, List<Entry> candidates) {
            this.level = level;
            this.tileX = tileX;
            this.tileY = tileY;
            this.candidates = candidates;
        }
    }

    private static final ThreadLocal<Deque<Frame>> STACK = ThreadLocal.withInitial(ArrayDeque::new);

    public static void push(Frame frame) {
        STACK.get().push(frame);
    }

    public static void pop() {
        Deque<Frame> stack = STACK.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
    }

    public static Frame current() {
        return STACK.get().peek();
    }
}

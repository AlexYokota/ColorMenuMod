package ColorMenu.modclass.patch;

import java.util.List;
import necesse.level.gameObject.WallObject;

public class ObjectDrawSwapState {

    public final List<WallObject> lockedWallObjects;

    public ObjectDrawSwapState(List<WallObject> lockedWallObjects) {
        this.lockedWallObjects = lockedWallObjects;
    }
}
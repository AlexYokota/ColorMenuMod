package ColorMenu.modclass.patch;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import ColorMenu.modclass.color.TileColorStore;
import ColorMenu.modclass.color.TileColorWorldContext;
import necesse.engine.Settings;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.window.WindowManager;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawOptions.texture.TextureDrawOptionsEnd;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTexture.GameTextureSection;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.WallDoorObject;
import necesse.level.gameObject.WallObject;
import necesse.level.maps.Level;
import necesse.level.maps.light.GameLight;
import necesse.level.maps.multiTile.MultiTile;

public class DoorRecolorSupport {

    private static volatile Field wallObjectField;
    private static volatile Method rotateTowardsAttachmentMethod;
    public static boolean isWallDoor(GameObject object) {
        return object instanceof WallDoorObject && object.getID() != 0;
    }

    public static boolean hasPendingColor(GameObject object, Level level, int layerID, int tileX, int tileY) {
        if (!(object instanceof WallDoorObject) || object.getID() == 0) {
            return false;
        }
        return resolveColors((WallDoorObject) object, level, layerID, tileX, tileY) != null;
    }

    public static void addColoredOverlay(WallDoorObject door, Level level, int layerID, int tileX, int tileY, GameCamera camera, PlayerMob perspective, List<LevelSortedDrawable> list) {
        if (door.getID() == 0) {
            return;
        }
        Color[] regionColors = resolveColors(door, level, layerID, tileX, tileY);
        if (regionColors == null) {
            return;
        }
        WallObject wallObject = getWallObject(door);
        if (wallObject == null || wallObject.wallTexture == null) {
            return;
        }
        int rotation = rotateTowardsAttachment(door, level, tileX, tileY);
        boolean shouldMirror = door.shouldMirror(level, tileX, tileY, rotation);
        boolean open = isOpenVariant(door);
        DoorGeometry geometry = open
                ? computeOpenGeometry(level, tileX, tileY, rotation, shouldMirror)
                : computeClosedGeometry(rotation, shouldMirror);

        GameTexture recoloredWall = WallRecolorSupport.getRecoloredWallComponent(wallObject, regionColors, level, tileX, tileY);
        if (recoloredWall == null) {
            return;
        }
        GameTextureSection recoloredWallFull = new GameTextureSection(recoloredWall);
        GameTextureSection wallPiece = recoloredWallFull.sprite(geometry.spriteIndex, 0, 32, 128);

        GameTextureSection outlinePiece = null;
        if (wallObject.outlineTexture != null) {
            GameTexture recoloredOutline = WallRecolorSupport.getRecoloredOutlineComponent(wallObject, regionColors, level, tileX, tileY);
            if (recoloredOutline != null) {
                GameTextureSection recoloredOutlineFull = new GameTextureSection(recoloredOutline);
                outlinePiece = recoloredOutlineFull.sprite(geometry.spriteIndex, 0, 32, 128);
            }
        }

        int drawX = camera.getTileDrawX(tileX);
        int drawY = camera.getTileDrawY(tileY) - 96 + geometry.drawYOffset;
        float alpha = open
                ? computeOpenAlpha(tileX, tileY, camera, perspective)
                : computeClosedAlpha(tileX, tileY, rotation, camera, perspective);
        GameLight light = level.getLightLevelWall(tileX, tileY);

        final TextureDrawOptionsEnd preparedWallDraw = wallPiece.initDraw().mirror(geometry.mirrorWall, false).alpha(alpha).light(light).pos(drawX, drawY);
        final TextureDrawOptionsEnd preparedOutlineDraw = outlinePiece == null ? null : outlinePiece.initDraw().mirror(geometry.mirrorOutline, false).alpha(alpha).light(light).pos(drawX, drawY);
        final int sortY = geometry.sortY;

        list.add(new LevelSortedDrawable(door, tileX, tileY) {
            @Override
            public int getSortY() {
                return sortY;
            }

            @Override
            public void draw(TickManager tickManager) {
                preparedWallDraw.draw();
                if (preparedOutlineDraw != null) {
                    preparedOutlineDraw.draw();
                }
            }
        });
    }

    private static DoorGeometry computeClosedGeometry(int rotation, boolean shouldMirror) {
        if (rotation == 0) {
            return new DoorGeometry(3, 0, 29, shouldMirror, false);
        }
        if (rotation == 1) {
            return new DoorGeometry(5, 0, 21, false, false);
        }
        if (rotation == 2) {
            return new DoorGeometry(7, 0, 29, shouldMirror, false);
        }
        return new DoorGeometry(9, 0, 21, false, false);
    }

    private static DoorGeometry computeOpenGeometry(Level level, int tileX, int tileY, int rotation, boolean shouldMirror) {
        if (rotation == 0) {
            return new DoorGeometry(4, 0, 21, shouldMirror, shouldMirror);
        }
        if (rotation == 1) {
            int drawYOffset = 0;
            if (shouldMirror) {
                GameObject below = level.getObject(tileX, tileY + 1);
                if (below.isWall && !below.isDoor) {
                    drawYOffset += 8;
                }
                drawYOffset += 26;
            }
            int sortY = shouldMirror ? 29 : 5;
            return new DoorGeometry(6, drawYOffset, sortY, false, false);
        }
        if (rotation == 2) {
            return new DoorGeometry(8, 0, 21, shouldMirror, shouldMirror);
        }
        int drawYOffset = 0;
        GameObject below = level.getObject(tileX, tileY + 1);
        if (below.isWall && !below.isDoor) {
            drawYOffset += 8;
        }
        if (shouldMirror) {
            drawYOffset -= 26;
        }
        int sortY = shouldMirror ? 5 : 29;
        return new DoorGeometry(10, drawYOffset, sortY, false, false);
    }

    private static float computeClosedAlpha(int tileX, int tileY, int rotation, GameCamera camera, PlayerMob perspective) {
        float alpha = 1.0f;
        if (perspective != null && !Settings.hideUI && !Settings.hideCursor) {
            Rectangle alphaRec = new Rectangle(tileX * 32 - 16, tileY * 32 - 48, 64, 80);
            if (rotation == 0) {
                alphaRec.height -= 26;
            } else if (rotation == 2) {
                alphaRec.y += 28;
                alphaRec.height -= 28;
            }
            if (perspective.getCollision().intersects(alphaRec)) {
                alpha = 0.5f;
            } else if (alphaRec.contains(camera.getX() + WindowManager.getWindow().mousePos().sceneX, camera.getY() + WindowManager.getWindow().mousePos().sceneY)) {
                alpha = 0.5f;
            }
        }
        return alpha;
    }

    private static float computeOpenAlpha(int tileX, int tileY, GameCamera camera, PlayerMob perspective) {
        float alpha = 1.0f;
        if (perspective != null) {
            Rectangle alphaRec = new Rectangle(tileX * 32 - 16, tileY * 32 - 48, 64, 80);
            if (perspective.getCollision().intersects(alphaRec)) {
                alpha = 0.5f;
            } else if (alphaRec.contains(camera.getX() + WindowManager.getWindow().mousePos().sceneX, camera.getY() + WindowManager.getWindow().mousePos().sceneY)) {
                alpha = 0.5f;
            }
        }
        return alpha;
    }

    private static boolean isOpenVariant(WallDoorObject door) {
        Class<?> current = door.getClass();
        while (current != null && !current.equals(WallDoorObject.class)) {
            try {
                current.getDeclaredMethod("addDrawables", List.class, OrderableDrawables.class, Level.class, int.class, int.class, TickManager.class, GameCamera.class, PlayerMob.class);
                return current.getSimpleName().equals("WallDoorOpenObject");
            } catch (NoSuchMethodException e) {
                current = current.getSuperclass();
            }
        }
        return false;
    }

    public static WallObject getWallObject(WallDoorObject door) {
        try {
            Field field = wallObjectField;
            if (field == null) {
                field = WallDoorObject.class.getDeclaredField("wallObject");
                field.setAccessible(true);
                wallObjectField = field;
            }
            return (WallObject) field.get(door);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: DoorRecolorSupport failed to read wallObject: " + e);
            System.out.flush();
            return null;
        }
    }

    private static int rotateTowardsAttachment(WallDoorObject door, Level level, int tileX, int tileY) {
        try {
            Method method = rotateTowardsAttachmentMethod;
            if (method == null) {
                method = WallDoorObject.class.getDeclaredMethod("rotateTowardsAttachment", Level.class, int.class, int.class);
                method.setAccessible(true);
                rotateTowardsAttachmentMethod = method;
            }
            return (int) method.invoke(door, level, tileX, tileY);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: DoorRecolorSupport failed to call rotateTowardsAttachment: " + e);
            System.out.flush();
            return level.getObjectRotation(tileX, tileY);
        }
    }

    private static Color[] resolveColors(WallDoorObject door, Level level, int layerID, int tileX, int tileY) {
        int rotation = level.getObjectRotation(layerID, tileX, tileY);
        MultiTile multiTile = door.getMultiTile(rotation);
        Optional<Point> masterPos = multiTile.getMasterTilePos(tileX, tileY);
        int masterTileX = masterPos.isPresent() ? masterPos.get().x : tileX;
        int masterTileY = masterPos.isPresent() ? masterPos.get().y : tileY;
        String worldKey = TileColorWorldContext.getWorldKey(level);
        String levelStringID = level.getIdentifier().stringID;
        return TileColorStore.get(worldKey, levelStringID, door.getStringID(), layerID, masterTileX, masterTileY);
    }

    private static final class DoorGeometry {
        private final int spriteIndex;
        private final int drawYOffset;
        private final int sortY;
        private final boolean mirrorWall;
        private final boolean mirrorOutline;

        private DoorGeometry(int spriteIndex, int drawYOffset, int sortY, boolean mirrorWall, boolean mirrorOutline) {
            this.spriteIndex = spriteIndex;
            this.drawYOffset = drawYOffset;
            this.sortY = sortY;
            this.mirrorWall = mirrorWall;
            this.mirrorOutline = mirrorOutline;
        }
    }
}
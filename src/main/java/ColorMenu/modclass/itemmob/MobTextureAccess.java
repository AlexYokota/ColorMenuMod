package ColorMenu.modclass.itemmob;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.editor.SpritePieceRecorder;
import necesse.engine.registries.MobRegistry;
import necesse.entity.mobs.Mob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.LevelSortedDrawable;
import necesse.gfx.drawables.OrderableDrawables;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.maps.Level;

public class MobTextureAccess {

    private static volatile Field[] texturesClassFields;
    private static final Map<String, GameTexture> primaryTextureCache = new ConcurrentHashMap<>();
    private static final Map<String, List<GameTexture>> companionTextureCache = new ConcurrentHashMap<>();
    private static volatile boolean detecting = false;

    public static boolean isDetecting() {
        return detecting;
    }

    public static GameTexture resolveCachedPrimaryTexture(String mobStringID, Level level) {
        if (mobStringID == null) {
            return null;
        }
        GameTexture cached = primaryTextureCache.get(mobStringID);
        if (cached != null) {
            return cached;
        }
        GameTexture detected = detectPrimaryTexture(mobStringID, level);
        if (detected != null) {
            primaryTextureCache.put(mobStringID, detected);
        }
        return detected;
    }

    public static GameTexture detectPrimaryTexture(String mobStringID, Level level) {
        for (SpritePieceRecorder.RecordedPiece piece : detectPieces(mobStringID, level)) {
            if (piece.texture == null || isShadowTexture(piece.texture)) {
                continue;
            }
            return piece.texture;
        }
        return null;
    }

    public static List<GameTexture> resolveCachedCompanionTextures(String mobStringID, Level level) {
        if (mobStringID == null || level == null) {
            return Collections.emptyList();
        }
        List<GameTexture> cached = companionTextureCache.get(mobStringID);
        if (cached != null) {
            return cached;
        }
        GameTexture primary = resolveCachedPrimaryTexture(mobStringID, level);
        if (primary == null) {
            return Collections.emptyList();
        }
        List<GameTexture> detected = detectCompanionTextures(mobStringID, level, primary);
        companionTextureCache.put(mobStringID, detected);
        return detected;
    }

    public static List<GameTexture> detectCompanionTextures(String mobStringID, Level level, GameTexture primary) {
        List<GameTexture> found = new ArrayList<>();
        collectNonShadowTextures(detectPieces(mobStringID, level, false), found);
        collectNonShadowTextures(detectPieces(mobStringID, level, true), found);
        List<GameTexture> result = new ArrayList<>();
        for (GameTexture texture : found) {
            if (texture == primary) {
                continue;
            }
            if (findTexturesField(texture) == null) {
                continue;
            }
            result.add(texture);
        }
        return result;
    }

    private static void collectNonShadowTextures(List<SpritePieceRecorder.RecordedPiece> pieces, List<GameTexture> into) {
        for (SpritePieceRecorder.RecordedPiece piece : pieces) {
            GameTexture texture = piece.texture;
            if (texture == null || isShadowTexture(texture)) {
                continue;
            }
            boolean known = false;
            for (GameTexture existing : into) {
                if (existing == texture) {
                    known = true;
                    break;
                }
            }
            if (!known) {
                into.add(texture);
            }
        }
    }

    private static boolean isShadowTexture(GameTexture texture) {
        String debugName = texture.debugName;
        return debugName != null && debugName.toLowerCase().contains("shadow");
    }

    public static List<SpritePieceRecorder.RecordedPiece> detectPieces(String mobStringID, Level level) {
        return detectPieces(mobStringID, level, false);
    }

    public static List<SpritePieceRecorder.RecordedPiece> detectPieces(String mobStringID, Level level, boolean mounted) {
        List<SpritePieceRecorder.RecordedPiece> result = new ArrayList<>();
        if (mobStringID == null || level == null) {
            return result;
        }
        Mob mob;
        try {
            mob = MobRegistry.getMob(mobStringID, level);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: MobTextureAccess failed to construct mob " + mobStringID + ": " + e);
            System.out.flush();
            return result;
        }
        if (mob == null) {
            return result;
        }
        mob.setPos(0.0f, 0.0f, true);
        if (mounted) {
            mob.rider = Integer.MAX_VALUE;
        }
        List<LevelSortedDrawable> discardedList = new ArrayList<>();
        OrderableDrawables discardedTileList = new OrderableDrawables(new TreeMap<>());
        OrderableDrawables discardedTopList = new OrderableDrawables(new TreeMap<>());
        OrderableDrawables discardedOverlayList = new OrderableDrawables(new TreeMap<>());
        GameCamera dummyCamera = new GameCamera(0, 0);
        boolean wasDetecting = detecting;
        detecting = true;
        SpritePieceRecorder.startRecording();
        try {
            mob.addDrawables(discardedList, discardedTileList, discardedTopList, discardedOverlayList, level, null, dummyCamera, null);
        } catch (Exception e) {
            System.out.println("ColorMenu debug: MobTextureAccess failed to run addDrawables for " + mobStringID + ": " + e);
            System.out.flush();
        } finally {
            detecting = wasDetecting;
        }
        result.addAll(SpritePieceRecorder.stopRecording());
        return result;
    }

    public static Field findTexturesField(GameTexture texture) {
        if (texture == null) {
            return null;
        }
        for (Field field : getTexturesClassFields()) {
            try {
                if (field.get(null) == texture) {
                    return field;
                }
            } catch (IllegalAccessException e) {
                System.out.println("ColorMenu debug: MobTextureAccess failed to read Textures field " + field.getName() + ": " + e);
                System.out.flush();
            }
        }
        return null;
    }

    public static void setTexturesField(Field field, GameTexture value) {
        if (field == null) {
            return;
        }
        try {
            field.set(null, value);
        } catch (IllegalAccessException e) {
            System.out.println("ColorMenu debug: MobTextureAccess failed to set Textures field " + field.getName() + ": " + e);
            System.out.flush();
        }
    }

    private static Field[] getTexturesClassFields() {
        Field[] fields = texturesClassFields;
        if (fields != null) {
            return fields;
        }
        Class<?> texturesClass = MobRegistry.Textures.class;
        List<Field> matching = new ArrayList<>();
        for (Field field : texturesClass.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            if (field.getType() != GameTexture.class) {
                continue;
            }
            field.setAccessible(true);
            matching.add(field);
        }
        fields = matching.toArray(new Field[0]);
        texturesClassFields = fields;
        return fields;
    }
}
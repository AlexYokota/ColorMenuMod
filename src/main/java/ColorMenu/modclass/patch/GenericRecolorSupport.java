package ColorMenu.modclass.patch;

import java.awt.Point;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import necesse.gfx.gameTexture.GameTexture;
import necesse.level.gameObject.FruitBushObject;
import necesse.level.gameObject.ObjectDamagedTextureArray;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.GrassObject;
import necesse.level.maps.multiTile.MultiTile;
import ColorMenu.modclass.color.TileColorWorldContext;
import ColorMenu.modclass.recolor.RecoloredTextureCache;

public class GenericRecolorSupport {

    private static final String[] PRIMARY_TEXTURE_FIELD_NAMES = {"texture", "baseTexture"};
    private static final Map<Class<?>, Field> primaryFieldCache = new HashMap<>();
    private static final Map<Class<?>, List<Field>> allFieldsCache = new HashMap<>();
    private static Field damagedArrayTexturesField;
    private static boolean damagedArrayTexturesFieldResolved;

    public static GameTexture resolveDrawTexture(GameTexture baseTexture) {
        if (baseTexture == null) {
            return null;
        }
        TileDrawContext.Frame frame = TileDrawContext.current();
        if (frame == null) {
            return baseTexture;
        }
        for (TileDrawContext.Entry candidate : frame.candidates) {
            GameObject object = candidate.object;
            if (object == null || object.getID() == 0) {
                continue;
            }
            if (FruitBushRecolorSupport.isFruitBush(object)) {
                GameTexture resolved = FruitBushRecolorSupport.resolveDrawTexture((FruitBushObject) object, baseTexture, frame.level, candidate.layerID, frame.tileX, frame.tileY);
                if (resolved != baseTexture) {
                    return resolved;
                }
                continue;
            }
            if (PlantRecolorSupport.isPlant(object)) {
                GameTexture resolved = PlantRecolorSupport.resolveDrawTexture((GrassObject) object, baseTexture, frame.level, candidate.layerID, frame.tileX, frame.tileY);
                if (resolved != baseTexture) {
                    return resolved;
                }
                continue;
            }
            GameObject textureOwner = RecolorPatchSupport.resolveTextureOwner(object);
            if (textureOwner == null) {
                continue;
            }
            MatchedField matched = findMatch(textureOwner, baseTexture);
            if (matched == null) {
                continue;
            }
            Field matchedField = matched.field;
            String key = sourceKeyForField(textureOwner, matchedField);
            int rotation = frame.level.getObjectRotation(candidate.layerID, frame.tileX, frame.tileY);
            MultiTile multiTile = object.getMultiTile(rotation);
            Optional<Point> masterPos = multiTile.getMasterTilePos(frame.tileX, frame.tileY);
            int masterTileX = masterPos.isPresent() ? masterPos.get().x : frame.tileX;
            int masterTileY = masterPos.isPresent() ? masterPos.get().y : frame.tileY;
            ObservedTextureFieldRegistry.record(TileColorWorldContext.getWorldKey(frame.level), frame.level.getIdentifier().stringID, masterTileX, masterTileY, textureOwner.getStringID(), matchedField.getName());
            if (matched.frameIndex <= 0) {
                GameTexture original = RecoloredTextureCache.getOriginal(key);
                if (original == null) {
                    RecoloredTextureCache.registerOriginal(key, baseTexture);
                    RecolorPatchSupport.captureSnapshot(key, baseTexture);
                    original = baseTexture;
                }
                return RecolorPatchSupport.getDrawTexture(textureOwner, key, original, frame.level, candidate.layerID, masterTileX, masterTileY);
            }
            return RecolorPatchSupport.getDrawTextureForFrame(textureOwner, key, matched.frameIndex, baseTexture, frame.level, candidate.layerID, masterTileX, masterTileY);
        }
        return baseTexture;
    }

    public static boolean hasTextureField(Class<?> objectClass) {
        return getPrimaryTextureField(objectClass) != null;
    }

    public static GameTexture getCurrentTexture(GameObject object) {
        Field field = getPrimaryTextureField(object.getClass());
        if (field == null) {
            return null;
        }
        return readField(object, field);
    }

    public static String sourceKeyForField(GameObject object, Field field) {
        String name = field.getName();
        if (PRIMARY_TEXTURE_FIELD_NAMES[0].equals(name) || PRIMARY_TEXTURE_FIELD_NAMES[1].equals(name)) {
            return object.getStringID();
        }
        return object.getStringID() + "#" + name;
    }

    public static List<Field> getAllTextureFields(Class<?> objectClass) {
        List<Field> cached = allFieldsCache.get(objectClass);
        if (cached != null) {
            return cached;
        }
        List<Field> found = new ArrayList<>();
        Set<String> seenNames = new HashSet<>();
        Class<?> current = objectClass;
        while (current != null) {
            for (Field field : current.getDeclaredFields()) {
                boolean isTextureField = GameTexture.class.isAssignableFrom(field.getType()) || ObjectDamagedTextureArray.class.isAssignableFrom(field.getType());
                if (isTextureField && seenNames.add(field.getName())) {
                    field.setAccessible(true);
                    found.add(field);
                }
            }
            current = current.getSuperclass();
        }
        allFieldsCache.put(objectClass, found);
        return found;
    }

    public static GameTexture readTextureField(GameObject object, Field field) {
        return readField(object, field);
    }

    public static Field findTextureFieldByName(Class<?> objectClass, String fieldName) {
        for (Field field : getAllTextureFields(objectClass)) {
            if (field.getName().equals(fieldName)) {
                return field;
            }
        }
        return null;
    }

    private static final class MatchedField {
        final Field field;
        final int frameIndex;

        MatchedField(Field field, int frameIndex) {
            this.field = field;
            this.frameIndex = frameIndex;
        }
    }

    private static MatchedField findMatch(GameObject object, GameTexture baseTexture) {
        Field primary = getPrimaryTextureField(object.getClass());
        if (primary != null) {
            MatchedField matched = matchField(object, primary, baseTexture);
            if (matched != null) {
                return matched;
            }
        }
        for (Field field : getAllTextureFields(object.getClass())) {
            if (primary != null && field.getName().equals(primary.getName())) {
                continue;
            }
            MatchedField matched = matchField(object, field, baseTexture);
            if (matched != null) {
                return matched;
            }
        }
        return null;
    }

    private static MatchedField matchField(GameObject object, Field field, GameTexture baseTexture) {
        if (isWrapperField(field)) {
            int index = indexOf(getFrames(object, field), baseTexture);
            return index >= 0 ? new MatchedField(field, index) : null;
        }
        return readPlainField(object, field) == baseTexture ? new MatchedField(field, -1) : null;
    }

    public static boolean isWrapperField(Field field) {
        return ObjectDamagedTextureArray.class.isAssignableFrom(field.getType());
    }

    public static GameTexture[] getFrames(Object object, Field wrapperField) {
        try {
            Object wrapper = wrapperField.get(object);
            if (wrapper == null) {
                return null;
            }
            Field texturesField = getDamagedArrayTexturesField();
            if (texturesField == null) {
                return null;
            }
            return (GameTexture[]) texturesField.get(wrapper);
        } catch (IllegalAccessException e) {
            System.out.println("ColorMenu debug: GenericRecolorSupport failed to read damaged texture array on field " + wrapperField.getName() + ": " + e);
            System.out.flush();
            return null;
        }
    }

    private static Field getDamagedArrayTexturesField() {
        if (damagedArrayTexturesFieldResolved) {
            return damagedArrayTexturesField;
        }
        damagedArrayTexturesFieldResolved = true;
        try {
            Field field = ObjectDamagedTextureArray.class.getDeclaredField("textures");
            field.setAccessible(true);
            damagedArrayTexturesField = field;
        } catch (NoSuchFieldException e) {
            System.out.println("ColorMenu debug: GenericRecolorSupport could not resolve ObjectDamagedTextureArray.textures: " + e);
            System.out.flush();
        }
        return damagedArrayTexturesField;
    }

    private static int indexOf(GameTexture[] frames, GameTexture texture) {
        if (frames == null) {
            return -1;
        }
        for (int i = 0; i < frames.length; ++i) {
            if (frames[i] == texture) {
                return i;
            }
        }
        return -1;
    }

    private static GameTexture readField(GameObject object, Field field) {
        if (isWrapperField(field)) {
            GameTexture[] frames = getFrames(object, field);
            return frames != null && frames.length > 0 ? frames[0] : null;
        }
        return readPlainField(object, field);
    }

    private static GameTexture readPlainField(GameObject object, Field field) {
        try {
            return (GameTexture) field.get(object);
        } catch (IllegalAccessException e) {
            System.out.println("ColorMenu debug: GenericRecolorSupport failed to read texture field " + field.getName() + " for " + object.getStringID() + ": " + e);
            System.out.flush();
            return null;
        } catch (ClassCastException e) {
            System.out.println("ColorMenu debug: GenericRecolorSupport texture field " + field.getName() + " on " + object.getClass().getName() + " is not a GameTexture for " + object.getStringID() + ": " + e);
            System.out.flush();
            return null;
        }
    }

    private static Field getPrimaryTextureField(Class<?> objectClass) {
        if (primaryFieldCache.containsKey(objectClass)) {
            return primaryFieldCache.get(objectClass);
        }
        Class<?> current = objectClass;
        Field found = null;
        while (current != null && found == null) {
            for (String fieldName : PRIMARY_TEXTURE_FIELD_NAMES) {
                try {
                    Field candidate = current.getDeclaredField(fieldName);
                    if (!GameTexture.class.isAssignableFrom(candidate.getType()) && !ObjectDamagedTextureArray.class.isAssignableFrom(candidate.getType())) {
                        continue;
                    }
                    candidate.setAccessible(true);
                    found = candidate;
                    break;
                } catch (NoSuchFieldException e) {
                }
            }
            current = current.getSuperclass();
        }
        primaryFieldCache.put(objectClass, found);
        return found;
    }
}
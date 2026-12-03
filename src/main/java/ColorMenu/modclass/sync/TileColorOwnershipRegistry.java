package ColorMenu.modclass.sync;

import java.awt.Color;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.ColorMenuServerConfig;
import ColorMenu.modclass.color.TileColorKey;

public class TileColorOwnershipRegistry {

    private static final Map<TileColorKey, LinkedHashMap<Integer, Color[]>> entries = new ConcurrentHashMap<>();

    public static Color[] resolveFor(TileColorKey key, int viewerCharacterID) {
        LinkedHashMap<Integer, Color[]> byPlayer = entries.get(key);
        if (byPlayer == null || byPlayer.isEmpty()) {
            return null;
        }
        if (ColorMenuServerConfig.multiplayerColorOverride) {
            return lastInLine(byPlayer);
        }
        Color[] own = byPlayer.get(viewerCharacterID);
        if (own != null) {
            return own;
        }
        return firstInLine(byPlayer);
    }

    public static boolean set(TileColorKey key, int characterID, Color[] colors) {
        LinkedHashMap<Integer, Color[]> byPlayer = entries.computeIfAbsent(key, k -> new LinkedHashMap<>());
        Color[] oldResolved = resolveShared(byPlayer);
        byPlayer.remove(characterID);
        byPlayer.put(characterID, colors);
        Color[] newResolved = resolveShared(byPlayer);
        return oldResolved != newResolved;
    }

    public static boolean remove(TileColorKey key, int characterID) {
        LinkedHashMap<Integer, Color[]> byPlayer = entries.get(key);
        if (byPlayer == null) {
            return false;
        }
        Color[] oldResolved = resolveShared(byPlayer);
        byPlayer.remove(characterID);
        if (byPlayer.isEmpty()) {
            entries.remove(key);
        }
        Color[] newResolved = resolveShared(byPlayer);
        return oldResolved != newResolved;
    }

    public static boolean removeAll(TileColorKey key) {
        return entries.remove(key) != null;
    }

    public static boolean hasOwnEntry(TileColorKey key, int characterID) {
        LinkedHashMap<Integer, Color[]> byPlayer = entries.get(key);
        return byPlayer != null && byPlayer.containsKey(characterID);
    }

    public static Map<TileColorKey, LinkedHashMap<Integer, Color[]>> getAllEntries() {
        return entries;
    }

    private static Color[] resolveShared(LinkedHashMap<Integer, Color[]> byPlayer) {
        return ColorMenuServerConfig.multiplayerColorOverride ? lastInLine(byPlayer) : firstInLine(byPlayer);
    }

    private static Color[] firstInLine(LinkedHashMap<Integer, Color[]> byPlayer) {
        if (byPlayer == null || byPlayer.isEmpty()) {
            return null;
        }
        return byPlayer.values().iterator().next();
    }

    private static Color[] lastInLine(LinkedHashMap<Integer, Color[]> byPlayer) {
        if (byPlayer == null || byPlayer.isEmpty()) {
            return null;
        }
        Color[] last = null;
        for (Color[] value : byPlayer.values()) {
            last = value;
        }
        return last;
    }
}
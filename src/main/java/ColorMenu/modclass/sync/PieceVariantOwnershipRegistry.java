package ColorMenu.modclass.sync;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import ColorMenu.modclass.color.ColorMenuServerConfig;

public class PieceVariantOwnershipRegistry {

    private static final Map<String, LinkedHashMap<Integer, String>> entries = new ConcurrentHashMap<>();

    public static String resolveFor(String pieceAddress, int viewerCharacterID) {
        LinkedHashMap<Integer, String> byPlayer = entries.get(pieceAddress);
        if (byPlayer == null || byPlayer.isEmpty()) {
            return null;
        }
        if (ColorMenuServerConfig.multiplayerColorOverride) {
            return lastInLine(byPlayer);
        }
        String own = byPlayer.get(viewerCharacterID);
        if (own != null) {
            return own;
        }
        return firstInLine(byPlayer);
    }

    public static boolean set(String pieceAddress, int characterID, String variantName) {
        LinkedHashMap<Integer, String> byPlayer = entries.computeIfAbsent(pieceAddress, k -> new LinkedHashMap<>());
        String oldResolved = resolveShared(byPlayer);
        byPlayer.remove(characterID);
        byPlayer.put(characterID, variantName);
        String newResolved = resolveShared(byPlayer);
        return !Objects.equals(oldResolved, newResolved);
    }

    public static boolean remove(String pieceAddress, int characterID) {
        LinkedHashMap<Integer, String> byPlayer = entries.get(pieceAddress);
        if (byPlayer == null) {
            return false;
        }
        String oldResolved = resolveShared(byPlayer);
        byPlayer.remove(characterID);
        if (byPlayer.isEmpty()) {
            entries.remove(pieceAddress);
        }
        String newResolved = resolveShared(byPlayer);
        return !Objects.equals(oldResolved, newResolved);
    }

    public static boolean removeAll(String pieceAddress) {
        return entries.remove(pieceAddress) != null;
    }

    public static Map<String, LinkedHashMap<Integer, String>> getAllEntries() {
        return entries;
    }

    private static String resolveShared(LinkedHashMap<Integer, String> byPlayer) {
        return ColorMenuServerConfig.multiplayerColorOverride ? lastInLine(byPlayer) : firstInLine(byPlayer);
    }

    private static String firstInLine(LinkedHashMap<Integer, String> byPlayer) {
        if (byPlayer == null || byPlayer.isEmpty()) {
            return null;
        }
        return byPlayer.values().iterator().next();
    }

    private static String lastInLine(LinkedHashMap<Integer, String> byPlayer) {
        if (byPlayer == null || byPlayer.isEmpty()) {
            return null;
        }
        String last = null;
        for (String value : byPlayer.values()) {
            last = value;
        }
        return last;
    }
}
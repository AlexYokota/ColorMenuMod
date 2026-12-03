package ColorMenu.modclass.recolor;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TextureColorRegions {
    private final int width;
    private final int height;
    private final int[] regionByPixel;
    private final int regionCount;

    private TextureColorRegions(int width, int height, int[] regionByPixel, int regionCount) {
        this.width = width;
        this.height = height;
        this.regionByPixel = regionByPixel;
        this.regionCount = regionCount;
    }

    public int getWidth() {
        return this.width;
    }

    public int getHeight() {
        return this.height;
    }

    public int getRegionCount() {
        return this.regionCount;
    }

    public int getRegion(int x, int y) {
        return this.regionByPixel[x + y * this.width];
    }

    public static TextureColorRegions fromRegionByPixel(int width, int height, int[] regionByPixel, int regionCount) {
        return new TextureColorRegions(width, height, regionByPixel, regionCount);
    }

    private static double srgbToLinear(double c) {
        if (c <= 0.04045) {
            return c / 12.92;
        }
        return Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double[] rgbToOklab(float r, float g, float b) {
        double lr = srgbToLinear(r);
        double lg = srgbToLinear(g);
        double lb = srgbToLinear(b);
        double l = 0.4122214708 * lr + 0.5363325363 * lg + 0.0514459929 * lb;
        double m = 0.2119034982 * lr + 0.6806995451 * lg + 0.1073969566 * lb;
        double s = 0.0883024619 * lr + 0.2817188376 * lg + 0.6299787005 * lb;
        double l_ = Math.cbrt(l);
        double m_ = Math.cbrt(m);
        double s_ = Math.cbrt(s);
        double bigL = 0.2104542553 * l_ + 0.7936177850 * m_ - 0.0040720468 * s_;
        double a = 1.9779984951 * l_ - 2.4285922050 * m_ + 0.4505937099 * s_;
        double bb = 0.0259040371 * l_ + 0.7827717662 * m_ - 0.8086757660 * s_;
        return new double[]{bigL * 100.0, a * 100.0, bb * 100.0};
    }

    private static double normalizeHue(double degrees) {
        double result = degrees % 360.0;
        if (result < 0) {
            result += 360.0;
        }
        return result;
    }

    private static double hueDistanceDegrees(double h1, double h2) {
        double diff = Math.abs(h1 - h2) % 360.0;
        if (diff > 180.0) {
            diff = 360.0 - diff;
        }
        return diff;
    }

    private static double hueOfRegion(double[] sumCos, double[] sumSin, double[] weightSum, int root) {
        if (weightSum[root] <= 1e-6) {
            return 0.0;
        }
        return normalizeHue(Math.toDegrees(Math.atan2(sumSin[root], sumCos[root])));
    }

    private static double lightnessOfRegion(double[] sumL, int[] pixelCount, int root) {
        if (pixelCount[root] <= 0) {
            return 0.0;
        }
        return sumL[root] / pixelCount[root];
    }

    private static double effectiveHueThreshold(double baseThreshold, double chroma, float fullConfidenceChroma, float maxLeniencyDegrees) {
        double t = chroma / fullConfidenceChroma;
        if (t > 1.0) {
            t = 1.0;
        }
        if (t < 0.0) {
            t = 0.0;
        }
        return baseThreshold + maxLeniencyDegrees * (1.0 - t);
    }

    private static double effectiveLightnessThreshold(double baseThreshold, double chroma, float fullConfidenceChroma, float maxLightnessLeniency) {
        double t = chroma / fullConfidenceChroma;
        if (t > 1.0) {
            t = 1.0;
        }
        if (t < 0.0) {
            t = 0.0;
        }
        return baseThreshold + maxLightnessLeniency * t;
    }

    private static double regionCountBiasMultiplier(int currentCount, int maxRegions, float minMultiplier, float maxMultiplier, float curve) {
        double ratio = maxRegions > 0 ? (double) currentCount / (double) maxRegions : 1.0;
        if (ratio > 1.0) {
            ratio = 1.0;
        }
        if (ratio < 0.0) {
            ratio = 0.0;
        }
        double curved = curve == 1f ? ratio : Math.pow(ratio, curve);
        return minMultiplier + (maxMultiplier - minMultiplier) * curved;
    }

    private static int findRoot(int[] parent, int i) {
        int root = i;
        while (parent[root] != root) {
            root = parent[root];
        }
        while (parent[i] != root) {
            int next = parent[i];
            parent[i] = root;
            i = next;
        }
        return root;
    }

    private static void mergeRawRegions(int[] parent, double[] sumCos, double[] sumSin, double[] weightSum, double[] sumL, int[] pixelCount, int keep, int absorb) {
        sumCos[keep] += sumCos[absorb];
        sumSin[keep] += sumSin[absorb];
        weightSum[keep] += weightSum[absorb];
        sumL[keep] += sumL[absorb];
        pixelCount[keep] += pixelCount[absorb];
        parent[absorb] = keep;
    }

    private static int findNearestOtherByHue(Collection<Integer> activeRoots, int from, double[] sumCos, double[] sumSin, double[] weightSum) {
        int nearest = -1;
        double bestDistance = Double.MAX_VALUE;
        double fromHue = hueOfRegion(sumCos, sumSin, weightSum, from);
        for (int root : activeRoots) {
            if (root == from) {
                continue;
            }
            double otherHue = hueOfRegion(sumCos, sumSin, weightSum, root);
            double distance = hueDistanceDegrees(fromHue, otherHue);
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = root;
            }
        }
        return nearest;
    }

    /**
     * Per-round cache of each candidate region's scalar stats (hue, lightness, average chroma,
     * and the resulting effective merge thresholds). None of these change while we scan all
     * pairs in a single round - merges are only applied once the best pair for the round is
     * found - so computing them once per root instead of once per *pair* is a pure speedup:
     * it turns O(n^2) calls to atan2/pow into O(n) calls, with no change to which pair wins.
     */
    private static final class RegionStatsSnapshot {
        final int[] roots;
        final double[] hue;
        final double[] lightness;
        final double[] hueThreshold;
        final double[] lightThreshold;

        RegionStatsSnapshot(int[] roots, double[] hue, double[] lightness, double[] hueThreshold, double[] lightThreshold) {
            this.roots = roots;
            this.hue = hue;
            this.lightness = lightness;
            this.hueThreshold = hueThreshold;
            this.lightThreshold = lightThreshold;
        }
    }

    private static RegionStatsSnapshot snapshotRegionStats(Collection<Integer> rootsCollection, double[] sumCos, double[] sumSin, double[] weightSum, double[] sumL, int[] pixelCount, float hueThresholdDegrees, float fullConfidenceChroma, float maxLeniencyDegrees, float baseLightnessThreshold, float maxLightnessLeniency) {
        int n = rootsCollection.size();
        int[] roots = new int[n];
        double[] hue = new double[n];
        double[] lightness = new double[n];
        double[] hueThreshold = new double[n];
        double[] lightThreshold = new double[n];
        int i = 0;
        for (int root : rootsCollection) {
            double avgChroma = pixelCount[root] > 0 ? weightSum[root] / pixelCount[root] : 0.0;
            roots[i] = root;
            hue[i] = hueOfRegion(sumCos, sumSin, weightSum, root);
            lightness[i] = lightnessOfRegion(sumL, pixelCount, root);
            hueThreshold[i] = effectiveHueThreshold(hueThresholdDegrees, avgChroma, fullConfidenceChroma, maxLeniencyDegrees);
            lightThreshold[i] = effectiveLightnessThreshold(baseLightnessThreshold, avgChroma, fullConfidenceChroma, maxLightnessLeniency);
            ++i;
        }
        return new RegionStatsSnapshot(roots, hue, lightness, hueThreshold, lightThreshold);
    }

    private static void mergeUntilThreshold(int[] parent, double[] sumCos, double[] sumSin, double[] weightSum, double[] sumL, int[] pixelCount, Set<Integer> roots, int maxRegions, float hueThresholdDegrees, float fullConfidenceChroma, float maxLeniencyDegrees, float baseLightnessThreshold, float maxLightnessLeniency, float minRegionCountBiasMultiplier, float maxRegionCountBiasMultiplier, float regionCountBiasCurve) {
        while (roots.size() > 1) {
            double bias = regionCountBiasMultiplier(roots.size(), maxRegions, minRegionCountBiasMultiplier, maxRegionCountBiasMultiplier, regionCountBiasCurve);
            RegionStatsSnapshot snap = snapshotRegionStats(roots, sumCos, sumSin, weightSum, sumL, pixelCount, hueThresholdDegrees, fullConfidenceChroma, maxLeniencyDegrees, baseLightnessThreshold, maxLightnessLeniency);
            int n = snap.roots.length;
            int bestA = -1;
            int bestB = -1;
            double bestSlack = -Double.MAX_VALUE;
            for (int ai = 0; ai < n; ++ai) {
                for (int bi = ai + 1; bi < n; ++bi) {
                    double hueDistance = hueDistanceDegrees(snap.hue[ai], snap.hue[bi]);
                    double lightnessDistance = Math.abs(snap.lightness[ai] - snap.lightness[bi]);
                    double thresholdHue = Math.max(snap.hueThreshold[ai], snap.hueThreshold[bi]) * bias;
                    double thresholdLight = Math.max(snap.lightThreshold[ai], snap.lightThreshold[bi]) * bias;
                    double hueSlack = thresholdHue - hueDistance;
                    double lightSlack = thresholdLight - lightnessDistance;
                    double slack = Math.min(hueSlack, lightSlack);
                    if (slack > bestSlack) {
                        bestSlack = slack;
                        bestA = snap.roots[ai];
                        bestB = snap.roots[bi];
                    }
                }
            }
            if (bestA < 0 || bestSlack < 0) {
                break;
            }
            mergeRawRegions(parent, sumCos, sumSin, weightSum, sumL, pixelCount, bestA, bestB);
            roots.remove(bestB);
        }
    }

    private static void addAdjacency(Map<Integer, Map<Integer, Integer>> adjacency, int a, int b) {
        adjacency.computeIfAbsent(a, k -> new HashMap<>()).merge(b, 1, Integer::sum);
        adjacency.computeIfAbsent(b, k -> new HashMap<>()).merge(a, 1, Integer::sum);
    }

    private static Map<Integer, Map<Integer, Integer>> buildAdjacency(int[] parent, int[] rawRegionId, boolean[] visible, int width, int height) {
        Map<Integer, Map<Integer, Integer>> adjacency = new HashMap<>();
        for (int y = 0; y < height; ++y) {
            for (int x = 0; x < width; ++x) {
                int index = x + y * width;
                if (!visible[index]) {
                    continue;
                }
                int rootHere = findRoot(parent, rawRegionId[index]);
                if (x + 1 < width) {
                    int rIndex = index + 1;
                    if (visible[rIndex]) {
                        int rootRight = findRoot(parent, rawRegionId[rIndex]);
                        if (rootRight != rootHere) {
                            addAdjacency(adjacency, rootHere, rootRight);
                        }
                    }
                }
                if (y + 1 < height) {
                    int dIndex = index + width;
                    if (visible[dIndex]) {
                        int rootDown = findRoot(parent, rawRegionId[dIndex]);
                        if (rootDown != rootHere) {
                            addAdjacency(adjacency, rootHere, rootDown);
                        }
                    }
                }
            }
        }
        return adjacency;
    }

    private static void foldSmallRawRegions(int[] parent, double[] sumCos, double[] sumSin, double[] weightSum, double[] sumL, int[] pixelCount, Set<Integer> activeRoots, int minRegionPixels, Map<Integer, Map<Integer, Integer>> adjacency) {
        boolean changed = true;
        while (changed && activeRoots.size() > 1) {
            changed = false;
            for (int root : new ArrayList<>(activeRoots)) {
                if (pixelCount[root] >= minRegionPixels) {
                    continue;
                }
                int bestNeighbor = -1;
                int bestCount = -1;
                Map<Integer, Integer> neighbors = adjacency.get(root);
                if (neighbors != null) {
                    for (Map.Entry<Integer, Integer> entry : neighbors.entrySet()) {
                        int neighborRoot = findRoot(parent, entry.getKey());
                        if (neighborRoot == root || !activeRoots.contains(neighborRoot)) {
                            continue;
                        }
                        if (entry.getValue() > bestCount) {
                            bestCount = entry.getValue();
                            bestNeighbor = neighborRoot;
                        }
                    }
                }
                if (bestNeighbor < 0) {
                    bestNeighbor = findNearestOtherByHue(activeRoots, root, sumCos, sumSin, weightSum);
                }
                if (bestNeighbor < 0) {
                    continue;
                }
                mergeRawRegions(parent, sumCos, sumSin, weightSum, sumL, pixelCount, bestNeighbor, root);
                activeRoots.remove(root);
                changed = true;
            }
        }
    }

    private static void mergeAdjacentUntilThreshold(int[] parent, double[] sumCos, double[] sumSin, double[] weightSum, double[] sumL, int[] pixelCount, Set<Integer> activeRoots, Map<Integer, Map<Integer, Integer>> adjacency, int maxRegions, float hueThresholdDegrees, float fullConfidenceChroma, float maxLeniencyDegrees, float adjacentHueLeniencyDegrees, float baseLightnessThreshold, float maxLightnessLeniency, float adjacentLightnessLeniency, float minRegionCountBiasMultiplier, float maxRegionCountBiasMultiplier, float regionCountBiasCurve) {
        boolean changed = true;
        while (changed && activeRoots.size() > 1) {
            changed = false;
            double bias = regionCountBiasMultiplier(activeRoots.size(), maxRegions, minRegionCountBiasMultiplier, maxRegionCountBiasMultiplier, regionCountBiasCurve);
            // Cache each active root's stats once per round (see RegionStatsSnapshot) instead
            // of recomputing hueOfRegion/lightnessOfRegion for a neighbor every time it's
            // visited from a different root's adjacency list. indexOf also replaces the O(n)
            // activeRoots.contains(neighborRoot) check with an O(1) map lookup.
            RegionStatsSnapshot snap = snapshotRegionStats(activeRoots, sumCos, sumSin, weightSum, sumL, pixelCount, hueThresholdDegrees, fullConfidenceChroma, maxLeniencyDegrees, baseLightnessThreshold, maxLightnessLeniency);
            Map<Integer, Integer> indexOf = new HashMap<>();
            for (int i = 0; i < snap.roots.length; ++i) {
                indexOf.put(snap.roots[i], i);
            }
            int bestA = -1;
            int bestB = -1;
            double bestSlack = -Double.MAX_VALUE;
            for (int root : activeRoots) {
                Map<Integer, Integer> neighbors = adjacency.get(root);
                if (neighbors == null) {
                    continue;
                }
                Integer indexA = indexOf.get(root);
                if (indexA == null) {
                    continue;
                }
                double hueA = snap.hue[indexA];
                double lightA = snap.lightness[indexA];
                double thresholdHueA = snap.hueThreshold[indexA] + adjacentHueLeniencyDegrees;
                double thresholdLightA = snap.lightThreshold[indexA] + adjacentLightnessLeniency;
                for (int rawNeighborId : neighbors.keySet()) {
                    int neighborRoot = findRoot(parent, rawNeighborId);
                    if (neighborRoot <= root) {
                        continue;
                    }
                    Integer indexB = indexOf.get(neighborRoot);
                    if (indexB == null) {
                        continue;
                    }
                    double hueB = snap.hue[indexB];
                    double lightB = snap.lightness[indexB];
                    double thresholdHueB = snap.hueThreshold[indexB] + adjacentHueLeniencyDegrees;
                    double thresholdLightB = snap.lightThreshold[indexB] + adjacentLightnessLeniency;
                    double hueDistance = hueDistanceDegrees(hueA, hueB);
                    double lightnessDistance = Math.abs(lightA - lightB);
                    double thresholdHue = Math.max(thresholdHueA, thresholdHueB) * bias;
                    double thresholdLight = Math.max(thresholdLightA, thresholdLightB) * bias;
                    double hueSlack = thresholdHue - hueDistance;
                    double lightSlack = thresholdLight - lightnessDistance;
                    double slack = Math.min(hueSlack, lightSlack);
                    if (slack > bestSlack) {
                        bestSlack = slack;
                        bestA = root;
                        bestB = neighborRoot;
                    }
                }
            }
            if (bestA < 0 || bestSlack < 0) {
                break;
            }
            mergeRawRegions(parent, sumCos, sumSin, weightSum, sumL, pixelCount, bestA, bestB);
            activeRoots.remove(bestB);
            changed = true;
        }
    }

    public static TextureColorRegions analyze(TextureSnapshot texture, int maxRegions, int minRegionPixels, float hueThresholdDegrees, float fullConfidenceChroma, float maxLeniencyDegrees, float adjacentHueLeniencyDegrees, float baseLightnessThreshold, float maxLightnessLeniency, float adjacentLightnessLeniency, float minRegionCountBiasMultiplier, float maxRegionCountBiasMultiplier, float regionCountBiasCurve) {
        int width = texture.getWidth();
        int height = texture.getHeight();
        int total = width * height;
        boolean[] visible = new boolean[total];
        for (int y = 0; y < height; ++y) {
            for (int x = 0; x < width; ++x) {
                visible[x + y * width] = texture.getAlpha(x, y) > 0;
            }
        }

        float[] hueDeg = new float[total];
        float[] chroma = new float[total];
        float[] lightness = new float[total];
        for (int y = 0; y < height; ++y) {
            for (int x = 0; x < width; ++x) {
                int index = x + y * width;
                if (!visible[index]) {
                    continue;
                }
                Color c = texture.getColor(x, y);
                double[] lab = rgbToOklab(c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f);
                double a = lab[1];
                double bb = lab[2];
                chroma[index] = (float) Math.sqrt(a * a + bb * bb);
                hueDeg[index] = (float) normalizeHue(Math.toDegrees(Math.atan2(bb, a)));
                lightness[index] = (float) lab[0];
            }
        }

        int[] rawRegionId = new int[total];
        Arrays.fill(rawRegionId, -1);
        List<double[]> rawStats = new ArrayList<>();
        int[] dxs8 = {1, -1, 0, 0, 1, 1, -1, -1};
        int[] dys8 = {0, 0, 1, -1, 1, -1, 1, -1};
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int start = 0; start < total; ++start) {
            if (!visible[start] || rawRegionId[start] >= 0) {
                continue;
            }
            int regionId = rawStats.size();
            double[] stats = {0.0, 0.0, 0.0, 0.0, 0.0};
            rawStats.add(stats);
            rawRegionId[start] = regionId;
            queue.clear();
            queue.add(start);
            double w0 = chroma[start];
            stats[0] += w0 * Math.cos(Math.toRadians(hueDeg[start]));
            stats[1] += w0 * Math.sin(Math.toRadians(hueDeg[start]));
            stats[2] += w0;
            stats[3] += 1;
            stats[4] += lightness[start];
            while (!queue.isEmpty()) {
                int cur = queue.poll();
                int cx = cur % width;
                int cy = cur / width;
                for (int dir = 0; dir < 8; ++dir) {
                    int nx = cx + dxs8[dir];
                    int ny = cy + dys8[dir];
                    if (nx < 0 || nx >= width || ny < 0 || ny >= height) {
                        continue;
                    }
                    int nIndex = nx + ny * width;
                    if (!visible[nIndex] || rawRegionId[nIndex] >= 0) {
                        continue;
                    }
                    double regionL = stats[3] > 0 ? stats[4] / stats[3] : 0.0;
                    double lightnessDistance = Math.abs(regionL - lightness[nIndex]);
                    double effectiveLightnessThresh = effectiveLightnessThreshold(baseLightnessThreshold, chroma[nIndex], fullConfidenceChroma, maxLightnessLeniency);
                    boolean lightnessOk = lightnessDistance <= effectiveLightnessThresh;
                    boolean accept;
                    if (stats[2] <= 1e-6) {
                        accept = lightnessOk;
                    } else {
                        double regionHue = normalizeHue(Math.toDegrees(Math.atan2(stats[1], stats[0])));
                        double effectiveThreshold = effectiveHueThreshold(hueThresholdDegrees, chroma[nIndex], fullConfidenceChroma, maxLeniencyDegrees);
                        accept = lightnessOk && hueDistanceDegrees(regionHue, hueDeg[nIndex]) <= effectiveThreshold;
                    }
                    if (accept) {
                        rawRegionId[nIndex] = regionId;
                        double w = chroma[nIndex];
                        stats[0] += w * Math.cos(Math.toRadians(hueDeg[nIndex]));
                        stats[1] += w * Math.sin(Math.toRadians(hueDeg[nIndex]));
                        stats[2] += w;
                        stats[3] += 1;
                        stats[4] += lightness[nIndex];
                        queue.add(nIndex);
                    }
                }
            }
        }

        int regionCounter = rawStats.size();
        if (regionCounter == 0) {
            int[] empty = new int[total];
            Arrays.fill(empty, -1);
            return new TextureColorRegions(width, height, empty, 0);
        }

        double[] sumCos = new double[regionCounter];
        double[] sumSin = new double[regionCounter];
        double[] weightSum = new double[regionCounter];
        double[] sumL = new double[regionCounter];
        int[] pixelCount = new int[regionCounter];
        for (int r = 0; r < regionCounter; ++r) {
            double[] s = rawStats.get(r);
            sumCos[r] = s[0];
            sumSin[r] = s[1];
            weightSum[r] = s[2];
            pixelCount[r] = (int) s[3];
            sumL[r] = s[4];
        }
        int[] parent = new int[regionCounter];
        for (int r = 0; r < regionCounter; ++r) {
            parent[r] = r;
        }

        Set<Integer> significantRoots = new LinkedHashSet<>();
        Set<Integer> smallRoots = new LinkedHashSet<>();
        for (int r = 0; r < regionCounter; ++r) {
            if (pixelCount[r] >= minRegionPixels) {
                significantRoots.add(r);
            } else {
                smallRoots.add(r);
            }
        }

        mergeUntilThreshold(parent, sumCos, sumSin, weightSum, sumL, pixelCount, significantRoots, maxRegions, hueThresholdDegrees, fullConfidenceChroma, maxLeniencyDegrees, baseLightnessThreshold, maxLightnessLeniency, minRegionCountBiasMultiplier, maxRegionCountBiasMultiplier, regionCountBiasCurve);

        Set<Integer> activeRoots = new LinkedHashSet<>();
        activeRoots.addAll(significantRoots);
        activeRoots.addAll(smallRoots);

        Map<Integer, Map<Integer, Integer>> adjacency = buildAdjacency(parent, rawRegionId, visible, width, height);

        foldSmallRawRegions(parent, sumCos, sumSin, weightSum, sumL, pixelCount, activeRoots, minRegionPixels, adjacency);

        mergeUntilThreshold(parent, sumCos, sumSin, weightSum, sumL, pixelCount, activeRoots, maxRegions, hueThresholdDegrees, fullConfidenceChroma, maxLeniencyDegrees, baseLightnessThreshold, maxLightnessLeniency, minRegionCountBiasMultiplier, maxRegionCountBiasMultiplier, regionCountBiasCurve);

        mergeAdjacentUntilThreshold(parent, sumCos, sumSin, weightSum, sumL, pixelCount, activeRoots, adjacency, maxRegions, hueThresholdDegrees, fullConfidenceChroma, maxLeniencyDegrees, adjacentHueLeniencyDegrees, baseLightnessThreshold, maxLightnessLeniency, adjacentLightnessLeniency, minRegionCountBiasMultiplier, maxRegionCountBiasMultiplier, regionCountBiasCurve);

        mergeUntilThreshold(parent, sumCos, sumSin, weightSum, sumL, pixelCount, activeRoots, maxRegions, hueThresholdDegrees, fullConfidenceChroma, maxLeniencyDegrees, baseLightnessThreshold, maxLightnessLeniency, minRegionCountBiasMultiplier, maxRegionCountBiasMultiplier, regionCountBiasCurve);

        List<Integer> orderedRoots = new ArrayList<>(activeRoots);
        orderedRoots.sort((a, b) -> pixelCount[b] - pixelCount[a]);
        if (orderedRoots.size() > maxRegions) {
            orderedRoots = new ArrayList<>(orderedRoots.subList(0, maxRegions));
        }

        int[] slotOf = new int[regionCounter];
        Arrays.fill(slotOf, -1);
        for (int i = 0; i < orderedRoots.size(); ++i) {
            slotOf[orderedRoots.get(i)] = i;
        }
        int keptCount = orderedRoots.size();

        int[] regionByPixel = new int[total];
        Arrays.fill(regionByPixel, -1);
        for (int i = 0; i < total; ++i) {
            if (!visible[i]) {
                continue;
            }
            int root = findRoot(parent, rawRegionId[i]);
            regionByPixel[i] = slotOf[root];
        }

        int[] snappedRegionByPixel = snapToVisualPixelGrid(regionByPixel, width, height, TextureRegionConfig.visualPixelBlockSize);

        return new TextureColorRegions(width, height, snappedRegionByPixel, keptCount);
    }

    private static int[] snapToVisualPixelGrid(int[] regionByPixel, int width, int height, int blockSize) {
        if (blockSize <= 1) {
            return regionByPixel;
        }
        int[] snapped = new int[regionByPixel.length];
        Map<Integer, Integer> counts = new HashMap<>();
        for (int blockY = 0; blockY < height; blockY += blockSize) {
            int blockHeight = Math.min(blockSize, height - blockY);
            for (int blockX = 0; blockX < width; blockX += blockSize) {
                int blockWidth = Math.min(blockSize, width - blockX);
                counts.clear();
                int bestRegion = -1;
                int bestCount = -1;
                for (int dy = 0; dy < blockHeight; ++dy) {
                    int py = blockY + dy;
                    for (int dx = 0; dx < blockWidth; ++dx) {
                        int px = blockX + dx;
                        int region = regionByPixel[px + py * width];
                        int count = counts.merge(region, 1, Integer::sum);
                        if (count > bestCount) {
                            bestCount = count;
                            bestRegion = region;
                        }
                    }
                }
                for (int dy = 0; dy < blockHeight; ++dy) {
                    int py = blockY + dy;
                    for (int dx = 0; dx < blockWidth; ++dx) {
                        int px = blockX + dx;
                        snapped[px + py * width] = bestRegion;
                    }
                }
            }
        }
        return snapped;
    }

    public static TextureColorRegions analyze(TextureSnapshot texture) {
        return TextureColorRegions.analyze(texture, TextureRegionConfig.maxRegions, TextureRegionConfig.minRegionPixels, TextureRegionConfig.hueThresholdDegrees, TextureRegionConfig.fullConfidenceChroma, TextureRegionConfig.maxLeniencyDegrees, TextureRegionConfig.adjacentHueLeniencyDegrees, TextureRegionConfig.baseLightnessThreshold, TextureRegionConfig.maxLightnessLeniency, TextureRegionConfig.adjacentLightnessLeniency, TextureRegionConfig.minRegionCountBiasMultiplier, TextureRegionConfig.maxRegionCountBiasMultiplier, TextureRegionConfig.regionCountBiasCurve);
    }
}
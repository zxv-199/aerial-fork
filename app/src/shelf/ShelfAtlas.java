import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

import static java.lang.Math.*;

/**
 * Compile each reference strip to two aligned Android texture bands: ornament and coverage.
 * All coordinates are on the original 1536px grid. The opening excludes the sample buttons,
 * including the light around the selected folder. Only the live app row occupies that space.
 */
public final class ShelfAtlas {
    private static final int W = 1536;
    private final File input, output;
    private BufferedImage sheet;

    public static void main(String[] args) throws IOException {
        new ShelfAtlas(new File(args[0]), new File(args[1])).render();
    }

    private ShelfAtlas(File input, File output) {
        this.input = input;
        this.output = new File(output, "drawable-nodpi");
    }

    private void load(String name) throws IOException {
        sheet = ImageIO.read(new File(input, name + ".png"));
        if (sheet.getWidth() != W || sheet.getHeight() != 1024) throw new IOException("Unexpected sheet: " + name);
    }

    private void render() throws IOException {
        if (!output.isDirectory() && !output.mkdirs()) throw new IOException(output.toString());
        load("winter");
        focus("frost", 133, true);
        focus("lantern", 442, false);
        band("frost", 88, 308, 246, 133, 264, 1,
            "M 149 105 L 1387 105 1455 170 1455 225 1387 291 149 291 81 225 81 170 Z");
        band("lantern", 369, 623, 241, 441, 573, 2,
            "M 114 504 Q 146 441 251 413 C 380 409 362 448 508 423 Q 685 432 786 416 " +
            "C 900 418 933 442 1036 425 Q 1180 430 1250 408 Q 1366 414 1410 497 " +
            "C 1378 551 1425 566 1411 602 L 124 602 C 109 564 151 555 114 504 Z");
        band("aurora", 703, 956, 215, 760, 899, 3,
            "M 60 800 Q 67 730 180 743 C 420 703 430 770 692 747 C 960 771 1010 714 1250 738 " +
            "Q 1488 700 1473 828 Q 1460 937 1327 916 C 1115 899 1060 936 787 915 " +
            "C 548 903 355 940 160 913 Q 62 917 60 800 Z");
        load("prism");
        band("chain", 44, 334, 219, 147, 250, 0,
            "M 160 104 L 1376 104 C 1505 109 1505 282 1376 289 L 160 289 C 31 282 31 109 160 104 Z");
        band("wings", 357, 652, 221, 450, 558, 0,
            "M 295 416 Q 158 421 157 505 Q 157 590 295 594 Q 768 607 1241 594 " +
            "Q 1379 590 1379 505 Q 1378 421 1241 416 Q 768 406 295 416 Z");
        band("veil", 668, 970, 213, 762, 862, 0,
            "M 128 761 C 260 696 327 747 457 721 Q 700 729 904 720 C 1305 710 1403 675 1457 776 " +
            "Q 1437 888 1290 881 C 1114 938 1059 893 889 922 Q 721 930 540 917 " +
            "C 170 890 80 982 67 857 Q 68 804 128 761 Z");
        load("botanic");
        band("moon", 50, 314, 232, 138, 235, 0,
            "M 238 104 L 1298 104 C 1473 105 1473 265 1298 271 L 238 271 C 63 265 63 105 238 104 Z");
        band("bamboo", 345, 647, 232, 445, 545, 0,
            "M 200 400 L 1320 400 Q 1446 395 1451 519 Q 1450 574 1310 590 L 198 590 " +
            "Q 56 597 75 493 Q 94 400 200 400 Z");
        band("butterfly", 676, 944, 233, 762, 862, 0,
            "M 246 725 Q 420 717 768 720 Q 1130 718 1290 726 C 1402 730 1402 889 1290 897 " +
            "Q 1070 903 768 900 Q 450 903 246 897 C 134 889 134 730 246 725 Z");
        load("court");
        band("crown", 20, 332, 219, 136, 247, 0,
            "M 243 96 Q 360 151 464 97 Q 558 157 665 92 Q 768 143 870 92 Q 970 157 1072 97 " +
            "Q 1176 151 1293 96 C 1506 109 1506 271 1283 292 Q 1170 233 1071 291 Q 969 231 858 293 " +
            "Q 768 242 678 293 Q 567 231 465 291 Q 366 233 253 292 C 30 271 30 109 243 96 Z");
        band("sapphire", 376, 637, 221, 456, 562, 0,
            "M 127 411 L 1409 411 1411 604 125 604 Z");
        band("rose", 692, 969, 218, 778, 884, 0,
            "M 76 778 C 190 655 441 826 575 730 Q 768 790 960 730 C 1095 826 1346 655 1460 778 " +
            "Q 1388 832 1460 894 C 1360 1003 1123 844 960 929 Q 768 869 575 929 " +
            "C 412 844 176 1003 76 894 Q 148 832 76 778 Z");
    }

    /**
     * Keep the original snow crystals, corner scrolls and light falloff on a transparent layer.
     * Both focus designs have a 184 x 128 opening with 22 px of light around it. The sample
     * folder is wholly inside the empty core, so it never becomes part of a real app icon.
     */
    private void focus(String name, int top, boolean cold) throws IOException {
        int w = 228, h = 172;
        var texture = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double dx = abs(x + .5 - w / 2.0), dy = abs(y + .5 - h / 2.0);
                double radius = cold ? 34 : 30;
                double u = dx - 92 + radius, v = dy - 64 + radius;
                double distance = hypot(max(u, 0), max(v, 0)) + min(max(u, v), 0) - radius;
                double inner = smooth((distance + 38) / (cold ? 31 : 26));
                if (inner == 0) continue;
                double fringe = smooth((22 - distance) / 10);
                // Exclude the neighboring tile bevels and the two rails of the shelf.
                fringe *= smooth(min(x, w-1-x) / 6.0);
                if (!cold) {
                    fringe *= smooth((y - 11) / 8.0);
                    fringe *= smooth((h - y - 6 - min(dx / 8, 6)) / 7.0);
                }
                // Extend the inner glow without sampling any of the reference folder glyph.
                int sampleY = dx < 44 && dy < 32 ? (y < h/2 ? 54 : 118) : y;
                int c = focusSample(579 + x, top - 22 + sampleY);
                int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                double outer = smooth((distance + 3) / 6);
                int br = cold ? (int)(16 + 9*outer) : (int)(38 + 33*outer);
                int bg = cold ? (int)(38 + 25*outer) : (int)(23 - 17*outer);
                int bb = cold ? (int)(68 + 47*outer) : (int)(37 - 21*outer);
                double light = max((r-br)/(255.0-br), max((g-bg)/(255.0-bg), (b-bb)/(255.0-bb)));
                // The ink of a snowflake or gold thread must survive even on a white app tile.
                double coverage = max(light, smooth((light-.10)/.76));
                // Fade the backdrop sooner than bright ice crystals and individual gold threads.
                fringe *= 1 - smooth(distance / 20) * (1 - smooth((light - .34) / .35));
                if (abs(distance) < 2) coverage = max(coverage, .9);
                int alpha = (int) round(255 * coverage * inner * fringe);
                if (alpha <= 1) continue;
                texture.setRGB(x, y, rgba(br + (int)((r-br)/coverage), bg + (int)((g-bg)/coverage),
                    bb + (int)((b-bb)/coverage), alpha));
            }
        }
        ImageIO.write(texture, "png", new File(output, "focus_" + name + ".png"));
    }

    // A small high-pass on the source keeps one-pixel threads distinct after mesh filtering.
    // Do this at build time, before removing the backdrop, to avoid dark alpha fringes.
    private int focusSample(int x, int y) {
        int middle = sheet.getRGB(x, y);
        int left = sheet.getRGB(x - 1, y), right = sheet.getRGB(x + 1, y);
        int up = sheet.getRGB(x, y - 1), down = sheet.getRGB(x, y + 1);
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int value = (middle >> shift) & 255;
            int neighbors = ((left >> shift) & 255) + ((right >> shift) & 255)
                    + ((up >> shift) & 255) + ((down >> shift) & 255);
            int contrast = max(-26, min(42, (4 * value - neighbors) / 3));
            result |= max(0, min(255, value + contrast)) << shift;
        }
        return result;
    }

    private void band(String name, int start, int end, int inset, int top, int bottom, int winter, String mask)
            throws IOException {
        int h = end - start;
        var atlas = new BufferedImage(W, h * 2, BufferedImage.TYPE_INT_ARGB);
        // The backdrop is nearly constant over a jewel. Sample the local slate away from the
        // design's colored facets, then interpolate the estimates to avoid block boundaries.
        int[][] ground = new int[h / 16 + 2][W / 16 + 1];
        if (winter == 0) {
            for (int j = 0; j < ground.length; j++)
                for (int i = 0; i < ground[j].length; i++)
                    ground[j][i] = estimate(i * 16, start + j * 16, inset, top, bottom);
        }
        int[] row = new int[W];
        for (int y = 0; y < h; y++) {
            int v = start + y;
            sheet.getRGB(0, v, W, 1, row, 0, W);
            for (int x = 0; x < W; x++) {
                int distance = max(inset - min(x, W-x), max(top - v, v - bottom));
                int color = row[x];
                row[x] = 0;
                if (distance <= 0) continue;
                int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
                if (winter != 0) {
                    // Suppress the demo focus bloom independently of the rest of the border.
                    double window = smooth(distance / 18.0);
                    if (x < 310 || x > 1226) {
                        double side = smooth((distance + 1) / 32.0);
                        window = max(window * side, smooth(max(top-v, v-bottom) / 15.0));
                    }
                    double center = smooth((155 - abs(x - 693)) / 65.0);
                    double edge = switch (winter) {
                        case 1 -> max(117 - v, v - 278);
                        case 2 -> max(441 - v, v - 577);
                        default -> max(754 - v, v - 904);
                    };
                    window *= 1 - center * (1 - smooth(edge / 9));
                    double a = min(1, (max(r - 7, max(g - 16, b - 31)) - 4) / 36.0);
                    if (winter == 3 && v > 754 && v < 897) {
                        window *= max(smooth((distance-2) / 54.0), smooth(max(top-v,v-bottom) / 12.0));
                    }
                    if (winter == 2 && v > 438 && v < 601 && x > 148 && x < 1383) a = 1;
                    row[x] = rgba(r, g, b, (int) (255 * window * a));
                } else {
                    // Ignore the soft flare of the sample tile, keeping the central pendant.
                    int expand = name.equals("moon") || name.equals("crown") ? 6 : 14;
                    if (x > 568 && x < 804 && v > top-expand && v < bottom+expand &&
                        !(abs(x-768) < 12 && (name.equals("chain") || name.equals("moon")))) continue;
                    if (v >= top && v <= bottom && x >= inset-16 && x <= W-inset+16) {
                        if (!name.equals("veil") || v < 857 || x <= 1318) continue;
                    }
                    int i = x / 16, j = y / 16;
                    double u = (x % 16) / 16.0, t = (y % 16) / 16.0;
                    int base = (int) round((1 - t) * (ground[j][i] * (1-u) + ground[j][i+1] * u)
                        + t * (ground[j+1][i] * (1-u) + ground[j+1][i+1] * u));
                    int dr = r - base, dg = g - base - 11, db = b - base - 26;
                    int contrast = max(max(dr, dg), db);
                    int chroma = contrast - min(min(dr, dg), db);
                    int a = min(255, max((contrast - 14) * 4, (chroma - 18) * 7));
                    if (contrast < 39 && chroma < 25) a = (int) (a * smooth((contrast - 15) / 24.0));
                    if (a < 7) continue;
                    // Undo the slate contribution before Android premultiplies the texture.
                    row[x] = rgba(r + dr * (255-a) / a, g + dg * (255-a) / a, b + db * (255-a) / a, a);
                }
            }
            atlas.setRGB(0, y, W, 1, row, 0, W);
        }
        var g = atlas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(0, h - start);
        g.setColor(Color.WHITE);
        g.fill(path(mask));
        g.dispose();
        if (winter == 0) {
            // Follow the inside strand, leaving the apertures between loops transparent.
            fitGlass(atlas, inset, top - start - 1, -1);
            fitGlass(atlas, inset, bottom - start + 1, 1);
        }
        ImageIO.write(atlas, "png", new File(output, "jewel_" + name + ".png"));
    }

    private static void fitGlass(BufferedImage atlas, int inset, int opening, int direction) {
        int h = atlas.getHeight() / 2;
        int from = inset - 34;
        int[] edge = new int[W];
        for (int x = from; x < W-from; x++) {
            int covered = opening;
            while (covered > 0 && covered < h-1 && (atlas.getRGB(x, h+covered) >>> 24) >= 128)
                covered += direction;
            int y = opening;
            while (y > 0 && y < h-1 && (atlas.getRGB(x, y) >>> 24) < 150) y += direction;
            edge[x] = abs(y-covered) <= 24 ? y : covered;
        }
        int[] neighborhood = new int[5];
        for (int x = from+2; x < W-from-2; x++) {
            System.arraycopy(edge, x-2, neighborhood, 0, 5);
            Arrays.sort(neighborhood);
            int stop = neighborhood[2];
            double fade = smooth((min(x, W-x) - from) / 34.0);
            for (int y = opening; y >= 0 && y < h; y += direction) {
                int mask = atlas.getRGB(x, h+y) >>> 24;
                int target = (y-stop)*direction <= 0 ? 255 : 0;
                int alpha = (int) round(mask + (target-mask) * fade);
                atlas.setRGB(x, h+y, alpha == 0 ? 0 : (alpha << 24) | 0xffffff);
            }
        }
    }

    private int estimate(int x, int y, int inset, int upper, int lower) {
        int[] hist = new int[112];
        int count = 0;
        for (int v = max(0,y-46); v < min(1024,y+46); v+=3) {
            for (int u = max(0,x-46); u < min(W,x+46); u+=3) {
                if (u > inset && u < W-inset && v > upper-6 && v < lower+6) continue;
                int c = sheet.getRGB(u,v), r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                if (r >= hist.length || abs(g-r-11) > 10 || abs(b-r-26) > 16) continue;
                hist[r]++;
                count++;
            }
        }
        int n = count * 2 / 5;
        for (int i = 0; i < hist.length; i++) if ((n -= hist[i]) < 0) return i;
        return 44;
    }

    private static double smooth(double f) {
        double x = max(0, min(1, f));
        return x*x*(3-2*x);
    }

    private static int rgba(int r, int g, int b, int a) {
        if (a <= 0) return 0;
        return (a << 24) | (max(0,min(255,r)) << 16) | (max(0,min(255,g)) << 8) | max(0,min(255,b));
    }

    private static Path2D path(String data) {
        Path2D p = new Path2D.Double();
        var values = Arrays.asList(data.split(" ")).iterator();
        java.util.function.DoubleSupplier n = () -> Double.parseDouble(values.next());
        while (values.hasNext()) {
            String code = values.next();
            switch (code) {
                case "M" -> p.moveTo(n.getAsDouble(), n.getAsDouble());
                case "L" -> p.lineTo(n.getAsDouble(), n.getAsDouble());
                case "Q" -> p.quadTo(n.getAsDouble(), n.getAsDouble(), n.getAsDouble(), n.getAsDouble());
                case "C" -> p.curveTo(n.getAsDouble(), n.getAsDouble(), n.getAsDouble(), n.getAsDouble(),
                        n.getAsDouble(), n.getAsDouble());
                case "Z" -> p.closePath();
                default -> p.lineTo(Double.parseDouble(code), n.getAsDouble());
            }
        }
        return p;
    }
}

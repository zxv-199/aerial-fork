import javax.imageio.ImageIO;
import java.awt.BasicStroke;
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
 * Coordinates are in source pixels. The opening excludes the sample buttons,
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
        load("necklace");
        jewel("ruby", 68, 364, 198, 85, 47, 0x35121c,
            "M 173 101 L 1363 101 C 1490 102 1490 286 1363 287 L 173 287 C 46 286 46 102 173 101 Z");
        jewel("aqua", 368, 628, 505, 85, 50, 0x142938,
            "M 214 396 Q 351 427 414 389 Q 566 421 768 396 Q 969 421 1122 389 " +
            "Q 1189 427 1322 396 C 1439 404 1449 605 1328 606 L 208 606 C 87 605 97 404 214 396 Z");
        jewel("onyx", 674, 948, 815, 87, 50, 0x2b201b,
            "M 192 703 L 1344 703 C 1490 705 1490 912 1344 921 L 192 921 C 46 912 46 705 192 703 Z");
        load("garden");
        jewel("tide", 62, 323, 198, 82, 44, 0x1e3040,
            "M 261 95 C 435 130 656 96 821 111 Q 1160 127 1300 90 " +
            "C 1451 120 1510 243 1283 292 C 965 262 835 319 610 285 " +
            "Q 443 263 239 291 C 12 255 77 117 261 95 Z");
        jewel("wisteria", 360, 633, 505, 87, 50, 0x302542,
            "M 230 398 L 1306 398 C 1460 428 1460 604 1306 608 L 230 608 C 76 604 76 428 230 398 Z");
        jewel("ginkgo", 641, 961, 811, 83, 48, 0x342215,
            "M 215 695 C 516 718 969 716 1205 698 Q 1436 659 1458 810 " +
            "Q 1443 937 1252 928 C 1095 925 1002 903 759 904 " +
            "C 536 904 399 929 240 924 Q 71 928 69 817 Q 88 695 215 695 Z");

        strip("orbit", 213, 509, 310, 2024, 283, 439,
            "M 182 303 Q 234 272 381 272 L 1880 272 C 2020 272 2133 298 2133 345 " +
            "C 2133 403 1972 451 1842 451 L 353 451 Q 185 449 157 393 Z");
        strip("nebula", 208, 510, 110, 2107, 278, 444,
            "M 137 266 L 2043 266 C 2178 266 2180 458 2042 458 L 137 458 C -7 458 -5 266 137 266 Z");
        strip("plum", 152, 525, 118, 2067, 269, 457,
            "M 145 251 L 2023 251 C 2174 251 2174 475 2023 475 L 145 475 C -5 475 -5 251 145 251 Z");
        strip("surge", 180, 518, 255, 1996, 292, 449,
            "M 137 277 L 2029 277 C 2177 277 2177 477 2029 477 L 136 477 C -4 477 -4 277 137 277 Z");
        strip("manta", 195, 504, 174, 2000, 262, 441,
            "M 165 251 L 2009 251 C 2162 251 2162 458 2010 458 L 165 458 C 9 458 9 251 165 251 Z");
        strip("peacock", 201, 519, 256, 1953, 269, 451,
            "M 208 249 L 1950 249 C 2191 249 2191 475 1950 475 L 208 475 C -18 475 -18 249 208 249 Z");
    }

    /** Single-design sheets have asymmetric ends. Isolate them at source resolution, then
     * downsample the rim and its matching coverage together to the standard two-band atlas. */
    private void strip(String name, int start, int end, int left, int right, int top, int bottom,
                       String mask) throws IOException {
        BufferedImage source = ImageIO.read(new File(input, name + ".png"));
        int w = source.getWidth(), h = end - start;
        if (w != 2172 || source.getHeight() != 724) throw new IOException("Unexpected strip: " + name);
        BufferedImage layers = new BufferedImage(w, h * 2, BufferedImage.TYPE_INT_ARGB_PRE);
        var g = layers.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Path2D pane = path(mask);
        g.setColor(Color.WHITE);
        g.translate(0, -start);
        g.setStroke(new BasicStroke(7f));
        g.draw(pane);
        g.translate(0, h);
        g.fill(pane);
        g.dispose();
        for (int y = 0; y < h; y++) {
            int v = start + y;
            for (int x = 0; x < w; x++) {
                // The orbit and the eclipse bend inside the rectangular sample bounds.
                int edge = max(left - x, x - right);
                if (name.equals("nebula") && x > 2040) edge = max(edge, x - 2128 + abs(v - 362) / 2);
                int rim = max(top - v, v - bottom);
                if (name.equals("orbit") && x > 1930) {
                    rim = max(rim, v - 444 + (x - 1870) * (x - 1870) / 1000);
                    rim = max(rim, 283 + (x - 1930) / 19 - v);
                }
                if (name.equals("plum")) {
                    if (x > 185 && x < 310) rim = max(rim, 284 - v - (x - 247) * (x - 247) / 130);
                    if (x > 1974 && x < 2070) rim = max(rim, 42 - (int) hypot(x - 2026, v - 448));
                }
                int clearance = max(edge, rim);
                if (clearance <= 0) {
                    layers.setRGB(x, y, 0);
                    continue;
                }
                int c = source.getRGB(x, v), r = c >> 16 & 255, green = c >> 8 & 255, b = c & 255;
                int peak = max(r, max(green, b)), chroma = peak - min(r, min(green, b));
                // Keep the dark silver rail and fine coloured filaments, dropping the neutral
                // backdrop and tapering the reflections into the replaceable material.
                double rail = (layers.getRGB(x, y) >>> 24) / 255.0;
                double alpha = max(smooth((peak - 65) / 83.0), smooth((chroma - 26) / 57.0));
                if (name.equals("orbit") && x < 275) alpha = max(alpha, smooth((81 - hypot(x - 184, v - 354)) / 3));
                if (name.equals("plum") && (x < 566 && v < 285 || x > 1974 && v > 405)) {
                    alpha = max(alpha, smooth((r - green - 12) / 28.0));
                }
                alpha = max(alpha * max(smooth(edge / 42.0), smooth(rim / 7.0)), rail * .9);
                layers.setRGB(x, y, rgba(r, green, b, (int) round(255 * alpha)));
            }
        }
        int height = (int) round(h * (double) W / w);
        BufferedImage atlas = new BufferedImage(W, height * 2, BufferedImage.TYPE_INT_ARGB);
        var scaled = atlas.createGraphics();
        scaled.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        scaled.drawImage(layers, 0, 0, W, height * 2, null);
        scaled.dispose();
        writeBands(atlas, name);
    }

    // The software renderer consumes the mask first, then reuses its pixels for the trim.
    private void writeBands(BufferedImage atlas, String name) throws IOException {
        int height = atlas.getHeight() / 2;
        ImageIO.write(atlas.getSubimage(0, 0, W, height), "png", new File(output, "jewel_" + name + ".png"));
        ImageIO.write(atlas.getSubimage(0, height, W, height), "png", new File(output, "mask_" + name + ".png"));
    }

    private static final int COLORED = -1;

    // Trace the inner and outer edges of the dark stones. Their shadows are as dark as
    // the backdrop on the source sheet, but should remain solid even on a white screen.
    private static final Path2D RUBY_END = path(
        "M 108 114 C 117 151 116 177 71 208 C 50 179 69 135 108 114 Z " +
        "M 67 210 Q 114 225 124 265 Q 79 261 67 210 Z M 130 253 Q 164 237 198 281 Q 159 299 130 253 Z");
    private static final Path2D ONYX_END = path(
        "M 52 783 Q 53 757 113 711 Q 136 691 182 694 L 347 694 L 312 715 L 196 718 " +
        "Q 159 738 126 795 Q 104 826 144 867 L 199 883 L 357 927 L 153 927 " +
        "Q 108 916 59 862 L 52 843 Z");

    // Each matching focus is normalized to the same mesh coordinates as the winter set.
    // The sample tile is centered at x=682, with a smaller opening than winter.
    private void jewel(String name, int start, int end, int center, int rx, int ry, int base, String mask)
            throws IOException {
        band(name, start, end, 220, center - 55, center + 55, COLORED, mask);
        var texture = new BufferedImage(228, 172, BufferedImage.TYPE_INT_ARGB);
        int br = base >> 16, bg = base >> 8 & 255, bb = base & 255;
        for (int y = 0; y < 172; y++) {
            for (int x = 0; x < 228; x++) {
                double u = (x + .5 - 114) * rx / 92, v = (y + .5 - 86) * ry / 64;
                double dx = abs(u) - rx + 19, dy = abs(v) - ry + 19;
                double d = hypot(max(dx, 0), max(dy, 0)) + min(max(dx, dy), 0) - 19;
                double drop = name.equals("wisteria") ? smooth((13 - abs(abs(u) - 68)) / 5) * smooth((-v - 9) / 6) : 0;
                double inner = max(drop, smooth((d + 19) / 11));
                double fringe = inner * smooth((96 - abs(u)) / 8.0) *
                        smooth(min(y, 171-y) / 9.0);
                // Fade the soft rectangular spill from the selected sample tile, not its stones.
                if (!name.equals("ginkgo")) fringe *= smooth((13 - d) / 9);
                if (fringe == 0) continue;
                // The ginkgo fan projects beyond the normal top margin. Keep its full rays.
                if (name.equals("ginkgo") && v < -ry) v += (v + ry) * 1.28;
                int c = focusSample(682 + (int)round(u), center + (int)round(v));
                int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
                double light = max((r-br)/(255.0-br), max((g-bg)/(255.0-bg), (b-bb)/(255.0-bb)));
                double a = max(light, smooth((light-.07)/.78));
                if (drop > 0) a = max(a, drop * smooth((b - r - 24) / 40.0));
                a *= smooth((light - .065) / .19);
                if (a < .025) continue;
                texture.setRGB(x, y, rgba(br + (int)((r-br)/a), bg + (int)((g-bg)/a),
                        bb + (int)((b-bb)/a), (int)round(255 * a * fringe)));
            }
        }
        ImageIO.write(texture, "png", new File(output, "focus_" + name + ".png"));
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
                if (winter > 0) {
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
                } else if (winter == COLORED) {
                    row[x] = jewelPixel(name, x, v, r, g, b, distance);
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
        writeBands(atlas, name);
    }

    // Keep the rim separate from reflections painted into the sample pane. Otherwise the
    // original light streaks would show through every replacement material, even clear glass.
    private static int jewelPixel(String name, int x, int y, int r, int g, int b, int distance) {
        int side = min(x, W - 1 - x);
        int peak = max(r, max(g, b));
        int sum = peak + min(r, min(g, b));
        double alpha = smooth((peak - 81) / 88.0) * smooth((sum - 121) / 95.0);
        double edge = smooth(distance / 14.0);
        if (x > 560 && x < 802) edge *= smooth((distance - 12) / 15.0);
        else if (x < 260 || x > W - 260) edge *= smooth(distance / 32.0);
        switch (name) {
            case "ruby" -> {
                boolean end = side < 203 && RUBY_END.contains(side, y);
                boolean pendant = abs(x - 768) < 21 && y > 299;
                if (end) alpha = 1;
                else if (pendant || y < 121 || y > 273) {
                    double red = smooth((r - g - 14) / 38.0) * smooth((r - b + 6) / 31.0);
                    double rail = smooth(max(119 - y, y - 275) / 7.0);
                    alpha = max(alpha, red * (pendant ? 1 : rail));
                }
                if (!end && y > 121 && y < 273) {
                    if (side > 145 || side > 105 && y > 155 && y < 220) return 0;
                    alpha *= smooth((peak - 120) / 65.0);
                }
            }
            case "onyx" -> {
                if (side < 358 && ONYX_END.contains(side, y)) alpha = 1;
                else if (side > 171 && (abs(y - 703) < 6 || abs(y - 923) < 6)) alpha = 1;
                else if (side > 170 && y > 730 && y < 900) return 0;
                else if (side > 370 && y > 718 && y < 914) return 0;
                else if (side > 135 && y > 751 && y < 872) return 0;
            }
            case "aqua" -> {
                // Preserve the diagonal silver ribbons that cut into the water at the ends.
                double sideLight = smooth((230 - side) / 48.0);
                double bead = smooth((20 - abs(side - 417)) / 6.0) * smooth((460 - y) / 7.0);
                double rail = smooth(max(441 - y, y - 564) / 16.0);
                alpha *= max(max(sideLight, bead), rail);
                if (side > 159 && y > 425 && y < 587 && bead == 0) {
                    alpha *= smooth((r - 35) / 50.0);
                }
            }
            case "wisteria" -> {
                alpha *= max(smooth((234 - side) / 45.0), smooth(max(427 - y, y - 549) / 17.0));
            }
            case "ginkgo" -> {
                if (x > 565 && x < 804 && y > 724 && y < 890) return 0;
                alpha *= max(smooth((315 - side) / 90.0), smooth(max(755 - y, y - 855) / 25.0));
            }
        }
        int a = (int) round(255 * edge * alpha);
        return a > 3 ? rgba(r, g, b, a) : 0;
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

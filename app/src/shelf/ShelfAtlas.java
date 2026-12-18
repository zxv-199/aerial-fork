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

    // The source is light photographed against black. Store the light as premultiplied
    // colour plus local coverage. Black sky stays empty, coloured spray stays luminous,
    // and nearby highlights lend density to dark rock, feathers and other solid details.
    // Keep this at build time so neither full sheets nor pixel loops reach the launcher.
    private void scene(String name, int top, int end, int x, int y, int w, int h) throws IOException {
        var image = ImageIO.read(new File(input, "scenes/" + name + ".png"));
        int width = image.getWidth(), height = end - top;
        if ((width != 2021 && width != 2022) || image.getHeight() != 778)
            throw new IOException("Unexpected scene: " + name);
        var layer = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        boolean eventHorizon = name.equals("gravity");
        int[] pixels = image.getRGB(0, top, width, height, null, 0, width);
        int stride = width + 1;
        int[] energy = new int[stride * (height + 1)];
        for (int v = 0; v < height; v++) {
            int sum = 0;
            for (int u = 0; u < width; u++) {
                int c = pixels[v * width + u];
                int peak = max(c >> 16 & 255, max(c >> 8 & 255, c & 255));
                sum += peak;
                energy[(v + 1) * stride + u + 1] = sum + energy[v * stride + u + 1];
            }
        }
        for (int v = 0; v < height; v++) for (int u = 0; u < width; u++) {
            int i = v * width + u, c = pixels[i];
            int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            int peak = max(r, max(g, b));
            int l = max(u - 9, 0), t = max(v - 9, 0), p = min(u + 10, width), q = min(v + 10, height);
            double mean = (energy[q*stride+p] - energy[q*stride+l] - energy[t*stride+p] + energy[t*stride+l])
                / (double)((p-l)*(q-t));
            double solid = smooth((mean - 7) / 83) * .82;
            // Only the central disc is solid black. Keep the bright strip across its middle.
            if (eventHorizon && abs(u - 1012) <= 68 && abs(v + top - 451) <= 68) {
                double radius = hypot(u - 1012, v + top - 451);
                solid = max(solid, smooth((68 - radius) / 6));
            }
            int alpha = (int)round(peak + (255 - peak) * solid);
            if (alpha <= 1) { pixels[i] = 0; continue; }
            double fade = smooth(min(min(u, width-1-u), min(v, height-1-v)) / 10.0);
            pixels[i] = rgba((r*255+alpha/2)/alpha, (g*255+alpha/2)/alpha, (b*255+alpha/2)/alpha,
                (int)round(alpha*fade));
        }
        layer.setRGB(0, 0, width, height, pixels, 0, width);
        ImageIO.write(layer, "png", new File(output, "scene_" + name + ".png"));

        // Feather a small, separate clock / weather inlay. Never decode a desktop rail for a clock.
        var emblem = layer.getSubimage(x, y - top, w, h);
        for (int v = 0; v < h; v++) for (int u = 0; u < w; u++) {
            int c = emblem.getRGB(u, v);
            double edge = min(min(u, w-1-u), min(v, h-1-v)) / (min(w,h) * .13);
            emblem.setRGB(u, v, (c & 0xffffff) | (int)round((c >>> 24) * smooth(edge)) << 24);
        }
        cut(emblem, name, 0, 0, w, h, null);
    }

    private void load(String name) throws IOException {
        sheet = ImageIO.read(new File(input, name + ".png"));
        if (sheet.getWidth() != W || sheet.getHeight() != 1024) throw new IOException("Unexpected sheet: " + name);
    }

    private void render() throws IOException {
        if (!output.isDirectory() && !output.mkdirs()) throw new IOException(output.toString());
        moonDial();
        scene("gravity", 220, 605, 800, 257, 425, 331);
        scene("whale", 106, 590, 34, 114, 556, 348);
        scene("alpine", 174, 579, 1420, 178, 574, 280);
        scene("phoenix", 168, 600, 867, 366, 292, 217);
        scene("transit", 198, 565, 1755, 209, 259, 311);
        scene("grove", 198, 640, 8, 204, 424, 242);
        scene("metropolis", 106, 690, 32, 111, 337, 305);
        scene("shatter", 142, 562, 1475, 148, 538, 321);
        scene("hanabi", 143, 570, 39, 163, 371, 293);
        scene("dragons", 228, 662, 9, 243, 392, 331);
        originals();
        crane();
        celadon();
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
        // Small dial inlays use the very same optical surfaces as the corresponding rim.
        // Extract them at build time so displaying a clock never decodes a whole shelf.
        medallion(atlas, name);
        switch (name) {
            case "veil" -> dial(atlas, name, 110, 284, 21, 61, 0, 0, 0, 0, null);
            case "chain" -> dial(atlas, name, 362, 418, 51, 68, 718, 5, 101, 98,
                "M 768 5 L 780 42 818 55 780 67 768 103 756 67 718 55 756 42 Z");
            case "butterfly" -> dial(atlas, name, 78, 131, 47, 107, 44, 24, 125, 228,
                "M 44 24 C 118 15 160 75 169 138 Q 173 214 53 252 L 44 24 Z");
            case "crane" -> dial(atlas, name, 106, 177, 44, 124, 7, 3, 218, 155,
                "M 7 3 L 163 41 225 138 215 158 7 106 Z");
        }
    }

    // Trim the ornament, without the shelf, into a bounded transparent sprite. Coordinates
    // belong to the shelf master, so changes to lighting are shared by clock and weather.
    private void medallion(BufferedImage image, String name) throws IOException {
        switch (name) {
            case "frost" -> cut(image, name, 48, 28, 145, 163,
                "M 118 30 L 128 73 151 63 146 79 187 74 169 92 188 103 151 108 189 140 152 145 132 133 121 190 104 137 51 148 78 112 53 83 91 79 Z");
            case "lantern" -> cut(image, name, 63, 99, 84, 125,
                "M 64 136 Q 76 86 122 112 Q 170 136 121 202 L 90 224 Q 96 201 113 175 Q 133 143 114 130 Q 91 117 82 140 L 103 134 102 158 Q 64 169 64 136 Z");
            case "wings" -> cut(image, name, 30, 7, 247, 129,
                "M 31 7 L 276 47 Q 169 77 146 135 Q 52 117 31 7 Z");
            case "bamboo" -> cut(image, name, 36, 4, 258, 160,
                "M 37 130 L 47 18 225 4 208 16 97 85 86 72 39 131 Z");
            case "crown" -> cut(image, name, 661, 5, 214, 105,
                "M 662 66 L 693 57 707 28 743 37 768 6 794 34 825 28 842 56 875 69 850 82 805 90 783 109 753 109 736 88 680 79 Z");
            case "sapphire" -> cut(image, name, 33, 18, 113, 221,
                "M 34 100 L 125 19 145 123 125 238 34 160 Z");
            case "rose" -> cut(image, name, 51, 89, 51, 99,
                "M 75 101 Q 112 141 75 182 Q 38 142 75 101 Z");
            case "ruby" -> cut(image, name, 745, 231, 46, 60,
                "M 768 231 Q 814 287 769 290 Q 723 288 768 231 Z");
            case "aqua" -> cut(image, name, 47, 93, 96, 70,
                "M 50 128 Q 54 103 125 105 Q 113 152 77 157 Q 45 154 50 128 Z");
            case "onyx" -> cut(image, name, 49, 42, 114, 198,
                "M 50 94 L 157 42 Q 87 133 163 230 L 56 181 Z");
            case "tide" -> cut(image, name, 90, 127, 66, 63,
                "M 94 157 C 94 118 153 121 153 157 C 153 197 94 197 94 157 Z");
            case "wisteria" -> cut(image, name, 25, 12, 260, 230,
                "M 25 114 Q 84 22 285 15 L 234 80 131 178 108 241 70 231 Z");
            case "ginkgo" -> cut(image, name, 22, 39, 131, 142,
                "M 28 126 Q 38 26 101 42 Q 161 53 149 93 L 109 128 93 180 88 133 26 130 Z");
            case "orbit" -> cut(image, name, 16, 26, 205, 133,
                "M 20 140 L 80 26 159 34 174 55 216 46 180 94 Q 187 156 131 155 L 75 153 Z");
            case "nebula" -> cut(image, name, 1370, 16, 151, 56, null);
            case "plum" -> cut(image, name, 130, 13, 88, 81,
                "M 131 44 Q 154 -3 194 18 Q 236 37 205 77 L 178 87 Q 137 106 131 44 Z");
            case "surge" -> cut(image, name, 12, 4, 237, 206,
                "M 14 150 Q 18 11 174 8 L 247 54 173 61 Q 56 89 157 204 L 77 194 Z");
            case "manta" -> cut(image, name, 1416, 71, 81, 101,
                "M 1416 84 L 1489 72 1496 138 1464 119 1416 171 Z");
            case "peacock" -> cut(image, name, 19, 3, 181, 203,
                "M 23 109 Q 26 19 196 10 Q 146 41 154 122 L 63 206 Z");
            case "fan" -> cut(image, name, 5, 2, 177, 220,
                "M 5 112 L 87 5 182 102 182 122 87 221 Z");
            case "magnolia" -> cut(image, name, 12, 26, 157, 166,
                "M 16 119 L 37 60 63 77 76 28 125 37 146 70 167 89 145 116 165 152 127 151 116 181 81 161 49 176 49 143 11 129 Z");
            case "speedway" -> cut(image, name, 49, 38, 133, 148,
                "M 51 112 L 91 42 180 42 139 112 180 182 91 182 Z");
            case "delft" -> roundel(image, name, 103, 112, 74);
            case "koi" -> cut(image, name, 16, 9, 169, 185,
                "M 18 151 L 20 108 57 103 Q 62 57 111 54 L 120 60 180 10 183 39 145 53 185 69 111 74 103 94 164 88 174 105 134 139 Q 151 187 115 188 Q 80 191 68 143 Z");
            case "vinyl" -> roundel(image, name, 94, 112, 90);
        }
    }

    private void roundel(BufferedImage image, String name, int x, int y, int r) throws IOException {
        var circle = new java.awt.geom.Ellipse2D.Double(x-r, y-r, 2*r, 2*r);
        stamp(image, name, x-r, y-r, 2*r, 2*r, circle);
    }

    private void cut(BufferedImage image, String name, int x, int y, int w, int h, String outline) throws IOException {
        stamp(image, name, x, y, w, h, outline == null ? new java.awt.Rectangle(x,y,w,h) : path(outline));
    }

    private void stamp(BufferedImage image, String name, int x, int y, int w, int h, java.awt.Shape shape)
            throws IOException {
        double scale = min(1, 156.0 / max(w, h));
        var sprite = new BufferedImage((int)ceil(w*scale), (int)ceil(h*scale), BufferedImage.TYPE_INT_ARGB);
        var g = sprite.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.scale(scale, scale);
        g.translate(-x, -y);
        // Scene emblems are already cropped. Mapping them back to the full
        // sheet width samples only their left edge in the clock and weather.
        g.setPaint(new java.awt.TexturePaint(image, new java.awt.Rectangle(0, 0, image.getWidth(), image.getHeight())));
        g.fill(shape);
        g.dispose();
        ImageIO.write(sprite, "png", new File(output, "crest_" + name + ".png"));
    }

    private void dial(BufferedImage atlas, String name, int left, int right, int top, int bottom,
                      int x, int y, int w, int h, String cut) throws IOException {
        ImageIO.write(atlas.getSubimage(left, top, right - left, bottom - top), "png",
            new File(output, "dial_" + name + ".png"));
        if (cut == null) return;
        var gem = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        var g = gem.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(-x, -y);
        g.setPaint(new java.awt.TexturePaint(atlas, new java.awt.Rectangle(0, 0, W, atlas.getHeight())));
        g.fill(path(cut));
        g.dispose();
        ImageIO.write(gem, "png", new File(output, "inlay_" + name + ".png"));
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

    // Isolate the folded shell rather than the demonstration's app faces or backdrop.
    // The centre remains empty for live glass, and the clasps travel with the user's focus.
    private void crane() throws IOException {
        BufferedImage source = ImageIO.read(new File(input, "crane.png"));
        if (source.getWidth() != 1774 || source.getHeight() != 887) throw new IOException("Unexpected crane sheet");
        var bands = new BufferedImage(W, 408, BufferedImage.TYPE_INT_ARGB);
        var g = bands.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.translate(0, 204);
        g.setColor(Color.WHITE);
        g.fill(new java.awt.geom.RoundRectangle2D.Float(157, 35, 1222, 141, 86, 86));
        g.translate(0, -204);
        // Preserve the stepped underside, negative spaces and polished tips of the original.
        Path2D left = path("M 19 167 L 199 210 Q 210 213 219 208 Q 243 195 262 196 L 888 196 " +
            "888 388 810 369 259 372 Q 237 373 221 365 L 141 360 86 328 91 316 51 292 110 297 " +
            "78 267 12 274 76 236 106 235 116 231 Z");
        Path2D window = path("M 314 217 L 888 217 888 352 301 352 Q 251 353 233 298 " +
            "270 332 259 301 234 268 Q 244 217 314 217 Z");
        left.append(window, false);
        left.setWindingRule(Path2D.WIND_EVEN_ODD);
        var origin = g.getTransform();
        for (int side = 0; side < 2; side++) {
            g.setTransform(origin);
            if (side == 1) { g.translate(W, 0); g.scale(-1, 1); }
            g.scale(W / 1774.0, 204.0 / 232);
            g.translate(0, -162);
            // Use the curved geometry as an alpha mask, keeping antialiasing down to the smallest tips.
            g.setPaint(new java.awt.TexturePaint(source, new java.awt.Rectangle(0, 0, 1774, 887)));
            g.fill(left);
        }
        g.dispose();
        writeBands(bands, "crane");

        var clasp = new BufferedImage(51, 36, BufferedImage.TYPE_INT_ARGB);
        var c = clasp.createGraphics();
        c.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        c.setPaint(new java.awt.TexturePaint(source, new java.awt.Rectangle(-692, -217, 1774, 887)));
        c.fill(path("M 1 23 L 13 5 Q 16 2 22 2 L 49 2 44 12 26 12 20 19 26 21 " +
            "23 26 12 25 6 33 3 31 Z"));
        c.dispose();
        ImageIO.write(clasp, "png", new File(output, "crane_clasp.png"));
    }

    private void celadon() throws IOException {
        var bands = new BufferedImage(W, 388, BufferedImage.TYPE_INT_ARGB);
        var g = bands.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        var body = new java.awt.geom.RoundRectangle2D.Float(4, 4, 1528, 186, 99, 99);
        g.translate(0, 194);
        g.setColor(Color.WHITE);
        g.fill(body);
        g.translate(0, -194);
        var art = new Studio(g);
        art.line(body, 7, Studio.tint(0xe4fffc, 65));
        art.line(body, 3.5, Studio.ramp(0, 4, 0, 190, 0xfaffff, 0x99e1ef, 0xc2fcfa, 0xfffde6, 0xe2a352));
        art.line(body, 1.4, Studio.ramp(0, 4, 0, 190, 0xffffff, 0xc7eaff, 0xeefffb, 0xffffdf));
        g.dispose();
        writeBands(bands, "celadon");
    }

    /** Vector originals. The same silhouette cuts the glass and carries its bevel. */
    private void frame(String name, String outline, int recess, int highlight, int shade,
                       java.util.function.Consumer<Studio> decorate) throws IOException {
        BufferedImage bands = new BufferedImage(W, 448, BufferedImage.TYPE_INT_ARGB);
        var g = bands.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Path2D body = path(outline);
        g.translate(0, 224);
        g.setColor(Color.WHITE);
        g.fill(body);
        g.translate(0, -224);
        var art = new Studio(g);
        art.line(body, 10, Studio.tint(recess, 85));
        art.line(body, 6, Studio.ramp(0, 19, 0, 208, highlight, shade, highlight, recess, shade, highlight));
        art.line(body, 1.4, Studio.tint(highlight, 240));
        art.both(() -> decorate.accept(art));
        g.dispose();
        writeBands(bands, name);
    }

    private void originals() throws IOException {
        frame("fan", "M 152 23 L 1384 23 Q 1432 23 1499 112 Q 1432 201 1384 201 L 152 201 " +
            "Q 104 201 37 112 Q 104 23 152 23 Z", 0x381811, 0xffefbb, 0xa85921, Studio::fan);
        frame("magnolia", "M 122 29 C 409 12 577 38 768 24 C 959 38 1127 12 1414 29 " +
            "C 1546 42 1528 192 1405 194 Q 1093 214 768 194 Q 443 214 131 194 C 8 192 -10 42 122 29 Z",
            0x493043, 0xfff8e9, 0xc19180, Studio::magnolia);
        frame("speedway", "M 151 19 L 1385 19 1421 32 1459 32 1514 112 1459 192 1421 192 1385 205 " +
            "151 205 115 192 77 192 22 112 77 32 115 32 Z", 0x060923, 0x9cffff, 0x7131ff, Studio::speedway);
        frame("delft", "M 119 23 L 1417 23 C 1534 23 1534 201 1417 201 L 119 201 " +
            "C 2 201 2 23 119 23 Z", 0x0c2866, 0xf7fcff, 0x4b8fd5, Studio::delft);
        frame("koi", "M 134 27 Q 290 14 447 25 Q 608 36 768 25 Q 928 36 1089 25 Q 1246 14 1402 27 " +
            "C 1536 39 1536 187 1393 195 Q 1089 215 768 196 Q 447 215 143 195 C 0 187 0 39 134 27 Z",
            0x052533, 0xbefef3, 0x008b8f, Studio::koi);
        frame("vinyl", "M 125 23 L 1411 23 C 1532 23 1532 201 1411 201 L 125 201 C 4 201 4 23 125 23 Z",
            0x180d14, 0xffebbd, 0xb2744b, Studio::vinyl);
    }

    private static final class Studio {
        private final java.awt.Graphics2D g;
        private final java.util.Random seed = new java.util.Random(73);
        private static final int IVORY = 0xfff3ce, GOLD = 0xdf9d4e;
        private static final java.awt.Paint BRASS = ramp(20, 10, 177, 169,
            0x7c3c1e, 0xffedb8, 0xb75c24, 0xffda91, 0xfff9c6, 0xa44e24, 0xfedb89);

        Studio(java.awt.Graphics2D graphics) { g = graphics; }

        static Color tint(int rgb, int alpha) { return new Color((rgb & 0xffffff) | alpha << 24, true); }

        static java.awt.Paint ramp(float x, float y, float u, float v, int... rgb) {
            Color[] colors = new Color[rgb.length];
            float[] stops = new float[rgb.length];
            for (int i = 0; i < rgb.length; i++) {
                colors[i] = new Color(rgb[i]);
                stops[i] = (float)i / (rgb.length - 1);
            }
            return new java.awt.LinearGradientPaint(x, y, u, v, stops, colors);
        }

        void both(Runnable paint) {
            var origin = g.getTransform();
            paint.run();
            g.translate(W, 0);
            g.scale(-1, 1);
            paint.run();
            g.setTransform(origin);
        }

        void at(double x, double y, double angle, double scale, Runnable paint) {
            var origin = g.getTransform();
            g.translate(x, y);
            g.rotate(toRadians(angle));
            g.scale(scale, scale);
            paint.run();
            g.setTransform(origin);
        }

        void fill(java.awt.Shape shape, java.awt.Paint pigment) {
            g.setPaint(pigment);
            g.fill(shape);
        }

        void line(java.awt.Shape shape, double width, java.awt.Paint pigment) {
            g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setPaint(pigment);
            g.draw(shape);
        }

        void circle(double x, double y, double r, java.awt.Paint pigment) {
            fill(new java.awt.geom.Ellipse2D.Double(x-r, y-r, 2*r, 2*r), pigment);
        }

        void flare(double x, double y, int color, float radius) {
            var light = new java.awt.RadialGradientPaint((float)x, (float)y, radius,
                new float[]{0, .12f, .45f, 1}, new Color[]{Color.WHITE, tint(color, 232), tint(color, 67), tint(color, 0)});
            circle(x, y, radius, light);
            line(new java.awt.geom.Line2D.Double(x-radius, y, x+radius, y), 1.7, light);
        }

        void fan() {
            var rim = ramp(135, 0, 768, 0, 0x653315, 0xffdea0, 0xb06627, 0xfff7ce, 0x96592c, 0xffca73);
            for (int y : new int[]{14, 210}) {
                line(path("M 123 " + y + " L 768 " + y), 1.6, rim);
                for (int x = 196; x < 754; x += 28) {
                    at(x, y, 0, 1, () -> fill(path("M -5 0 L 0 -3 5 0 0 3 Z"), new Color(GOLD)));
                }
            }
            at(167, 112, 0, 1, () -> {
                g.scale(1, .73);
                for (int n = -9; n < 9; n++) {
                    final int k = n;
                    at(0, 0, n * 7, 1, () -> {
                        var paper = path("M 0 0 L -151 0 -157 -10 -150 -19 Z");
                        fill(paper, ramp(-157, 0, 0, 0, 0xfdd589, 0xa33e20, 0x621425, 0xb45022, 0x481216));
                        fill(path("M 0 0 L -151 0 -157 -10 Z"), tint(0x270917, 106));
                        line(path("M -150 0 L -157 -10 -150 -19"), 1.8, new Color(IVORY));
                        line(path("M -139 0 L -144 -9 -138 -17 M -130 0 L -135 -8 -129 -16"), 1.2, new Color(GOLD));
                        line(path("M -147 0 L 0 0"), 1.4, new Color(0xdba354));
                        line(path("M -79 0 L -80 -5 -78 -10"), 2, new Color(0xffda82));
                        if (k % 2 == 0) fill(path("M -128 -8 L -111 -13 -87 -6 -111 -2 Z"), new Color(0xffca70));
                    });
                }
                circle(0, 0, 13, new Color(0x391316));
                circle(0, 0, 10, ramp(-8, -10, 8, 10, 0xf6bc54, 0xfff5c8, 0xa64716));
                circle(0, 0, 5, new Color(0x821e1a));
                flare(-2, -2, 0xffb326, 6);
            });
            for (int y : new int[]{23,201}) {
                line(new java.awt.geom.Line2D.Double(153,y,768,y), 3.8, rim);
                clasp(y, 0xe8a046);
            }
            flare(361, 22, 0xffb140, 19);
            flare(686, 201, 0xffbd4f, 15);
        }

        void petal(double angle, double scale, boolean leaf) {
            at(0, 0, angle, scale, () -> {
                var petal = path("M 0 0 C -19 -10 -31 -39 -6 -68 Q -1 -73 4 -68 C 30 -40 14 -7 0 0 Z");
                fill(petal, leaf ? ramp(-17, -31, 15, -35, 0x5a9879, 0xbbdba5, 0x093936, 0x407465)
                    : ramp(-17, -45, 17, -23, 0xffedd4, 0xfffcf5, 0xffe4e2, 0xd8929e, 0x99516a));
                line(petal, 1.25, new Color(0xffe3b8));
                line(path("M 0 0 Q -6 -38 -4 -65"), 1, tint(leaf ? 0xffeead : 0x98304b, 105));
                if (!leaf) line(path("M -2 0 Q -15 -28 -9 -47 M 1 -1 Q 8 -24 3 -40"), .8, tint(0xcc7880, 104));
            });
        }

        void magnolia() {
            var vine = path("M 142 185 C 47 218 36 142 93 79 Q 151 16 327 25 C 430 31 483 7 549 23 Q 608 39 768 16");
            line(vine, 4.5, tint(0x3d2636, 190));
            line(vine, 2.8, ramp(40, 180, 646, 0, 0x774230, 0xffe9aa, 0xedc59a, 0x956447, 0xffefd5, 0xb07646));
            line(path("M 37 150 Q 59 14 250 39 M 85 170 Q 125 213 334 191 C 491 174 534 219 768 195"),
                1.7, new Color(0xffdeb8));
            at(119, 59, 12, 1, () -> { petal(63, 1.18, true); petal(39, .8, true); });
            at(66, 146, 0, 1, () -> { petal(127, 1.17, true); petal(153, .99, true); });
            at(93, 108, -13, 1, () -> {
                for (int i = 0; i < 8; i++) petal(i * 45, 1.06 + .09 * sin(i * 2.5), false);
                for (int i = 0; i < 5; i++) petal(i * 72 + 17, .66, false);
                circle(0, 0, 15, new Color(0x974132));
                for (int i = 0; i < 25; i++) {
                    double d = sqrt(i) * 3.3;
                    circle(d*cos(2.4*i), d*sin(2.4*i), 2.8, new Color(i%2 == 0 ? IVORY : GOLD));
                }
                flare(0, 0, 0xffbd45, 14);
            });
            for (int x : new int[]{180, 284, 438, 627}) {
                double y = x < 230 ? 195 : x < 350 ? 196 : x < 500 ? 189 : 201;
                at(x, y, 0, .34, () -> {
                    petal(72, 1, true);
                    petal(120, .8, true);
                    circle(0, 0, 6, new Color(IVORY));
                });
                flare(x, 25, 0xffdea1, 10);
            }
        }

        // The paired rails meet in one polished inlay, hiding the round ends of the strokes.
        void clasp(int y, int color) {
            if (g.getTransform().getScaleX() > 0) return;
            at(W/2, y, 0, 1, () -> {
                var diamond = path("M -27 0 L 0 -10 27 0 0 10 Z");
                fill(diamond, ramp(-18, -7, 13, 7, color, 0xf6ffff, color));
                line(diamond, 1.6, Color.WHITE);
                fill(path("M -24 0 L 0 0 0 9 Z M 24 0 L 0 0 0 -9 Z"), tint(color, 199));
                flare(0, 0, 0xafffff, 10);
            });
        }

        void speedway() {
            boolean left = g.getTransform().getScaleX() > 0;
            int bright = left ? 0x21fafa : 0xff417f;
            var tube = ramp(30, 0, 768, 0, bright, left ? 0x2060ff : 0xff00ac, 0xc458ff, 0xe5cfff);
            var profile = path("M 768 19 L 151 19 115 32 77 32 22 112 77 192 115 192 151 205 768 205");
            line(profile, 22, tint(0x050619, 237));
            line(profile, 15, tint(bright, 49));
            line(profile, 7, tube);
            line(profile, 1.65, Color.WHITE);
            for (int i = 0; i < 3; i++) {
                at(i*31, 0, 0, 1, () -> {
                    var arrow = path("M 114 47 L 71 112 114 177 98 170 54 112 98 54 Z");
                    fill(arrow, ramp(0, 50, 0, 174, 0x6034ff, bright, 0xffffff, bright, 0x7131ff));
                    line(arrow, 1, tint(bright, 202));
                });
            }
            for (int y : new int[]{33, 191}) {
                for (int i = 0; i < 11; i++) {
                    at(164 + i*13, y, 0, 1, () -> fill(path("M 0 4 L 6 -4 14 -4 8 4 Z"), tint(bright, 200)));
                }
                line(path("M 321 " + y + " L 695 " + y), 1.8, tube);
            }
            clasp(19, 0x9022ff);
            clasp(205, 0x9022ff);
            flare(135, 112, bright, 26);
            flare(530, 205, bright, 19);
        }

        void delft() {
            var blue = ramp(20, 0, 156, 65, 0x367eba, 0x0a2969, 0x3a93cc, 0x091e55);
            for (int y : new int[]{22, 202}) {
                var band = new java.awt.geom.Line2D.Double(122, y, 768, y);
                line(band, 20, new Color(0x12396d));
                line(band, 16, new Color(0xebfafc));
                for (int i = 0; i < 20; i++) {
                    at(128+i*32, y, 0, 1, () ->
                        line(path("M 0 0 L 0 5 21 5 21 -2 15 -2 15 1 M 32 0 L 32 -5 9 -5 9 2 6 2"), 2.2, blue));
                }
                line(band, 1, tint(0x78d3ee, 102));
                clasp(y, 0x073572);
            }
            for (int i = 0; i < 11; i++) {
                at(125, 112, -i*18, 1, () -> {
                    var tile = path("M -15 -88 Q 0 -124 15 -88 L 8 -64 -9 -64 Z");
                    fill(tile, new Color(0xf0fcff));
                    line(tile, 2, blue);
                    fill(path("M 0 -98 Q 16 -81 0 -72 Q -16 -81 0 -98"), blue);
                    circle(0, -84, 2.5, Color.WHITE);
                });
            }
            at(103, 112, 0, 1, () -> {
                circle(0, 0, 73, new Color(0x183666));
                circle(0, 0, 70, ramp(-50,-20,54,50,0xa4cae2,0xffffff,0xd3ebf9));
                for (int i = 0; i < 12; i++) {
                    at(0, 0, i*30, 1, () -> {
                        var lobe = path("M 0 -6 Q -28 -47 0 -67 Q 28 -47 0 -6 Z");
                        fill(lobe, ramp(0,-64,0,-20,0x153376,0x6baacc,0x163771));
                        line(lobe, 1.7, Color.WHITE);
                        line(path("M 0 -22 Q -13 -47 0 -61 Q 12 -45 0 -33"), 1.2, Color.WHITE);
                        circle(0,-49,3,Color.WHITE);
                    });
                }
                circle(0,0,19,Color.WHITE);
                circle(0,0,15,blue);
                for (int i = 0; i < 6; i++) circle(8*cos(i*PI/3),8*sin(i*PI/3),3.4,Color.WHITE);
            });
        }

        void koi() {
            var water = ramp(18, 32, 473, 17, 0x3e9da2, 0xf3ffff, 0x87e6eb, 0x478896, 0xffeda6);
            for (int i = 0; i < 5; i++) at(0, i*4-9, 0, 1, () -> {
                line(path("M 62 146 C 10 75 79 3 245 29 C 411 55 524 18 768 27"), 1.4, water);
                line(path("M 52 164 Q 117 230 285 193 C 450 163 518 225 768 196"), 1.2, water);
            });
            var tail = path("M 98 65 Q 152 46 177 13 Q 183 46 139 56 Q 157 52 184 68 Q 124 59 110 85 Z");
            var fish = path("M 112 56 C 82 69 79 81 114 114 C 170 169 121 213 86 174 Q 76 163 68 140 " +
                "C 40 66 95 51 112 56 Z");
            var red = ramp(35, 61, 149, 154, 0xffdb90, 0xff7621, 0xd3240a, 0xff5b15, 0x9e1109);
            fill(tail, red);
            line(tail, 2, new Color(IVORY));
            fill(path("M 74 111 Q 17 95 19 148 Q 42 151 79 134 M 110 117 Q 136 76 169 102 Q 163 127 130 141"), red);
            line(path("M 110 117 Q 136 76 169 102 Q 163 127 130 141"),1.4,new Color(IVORY));
            for (int i=0; i<6; i++) {
                line(new java.awt.geom.QuadCurve2D.Double(118,128,138,99+i*5,166,102+i),1,tint(IVORY,178));
                line(new java.awt.geom.QuadCurve2D.Double(68,129,43,109+i*6,23,138+i),1,tint(IVORY,181));
                line(new java.awt.geom.QuadCurve2D.Double(106,61,147,48+i*2,174,20+i*3),1,tint(IVORY,181));
            }
            fill(fish, ramp(64, 118, 132, 99, 0xdb8a55, 0xffffe1, 0xf6efe8, 0xd9d1ba));
            var clip = g.getClip();
            g.clip(fish);
            fill(path("M 61 84 Q 106 97 94 71 L 114 50 56 26 Z M 75 110 Q 77 85 102 104 Q 138 120 112 132 " +
                "C 68 137 108 169 43 123 Z M 91 150 Q 103 157 110 139 Q 151 133 125 170 Q 87 179 91 150 Z"), red);
            for (int y=72; y<149; y+=8) for (int x=60; x<138; x+=10) {
                int dx = x+y%16/2;
                line(new java.awt.geom.QuadCurve2D.Double(dx,y,dx+4,y-8,dx+10,y),.8,tint(0xffeca2,170));
            }
            g.setClip(clip);
            line(fish, 1.7, new Color(IVORY));
            for (int x : new int[]{91,130}) {
                circle(x, 165, 4.5, new Color(0x462120));
                circle(x-1, 164, 1.5, Color.WHITE);
            }
            for (int i=0; i<27; i++) {
                int x = 11+seed.nextInt(163), y = 30+seed.nextInt(164);
                if (x<52 || x>145) line(new java.awt.geom.Ellipse2D.Double(x,y,6,6),1.5,water);
            }
            flare(279, 194, 0x35f5ea, 21);
        }

        void vinyl() {
            for (int y : new int[]{20,204}) {
                line(new java.awt.geom.Line2D.Double(124, y, 768, y), 14, new Color(0x160f0b));
                line(new java.awt.geom.Line2D.Double(124, y, 768, y), 9,
                    ramp(0, y-5, 0, y+5, 0x653520, 0xffdd96, 0x995329, 0xfad7a2));
                for (int i=0; i<73; i++) {
                    int x=183+i*8;
                    double length = 3+abs(sin(i*.18)*cos(i*.33))*12;
                    double v = y == 20 ? 28 : 196;
                    line(new java.awt.geom.Line2D.Double(x,v,x,v+(y==20 ? 1 : -1)*length),
                        3.5, new Color(i%11==0 ? 0xff5938 : 0xffcb83));
                }
            }
            at(94,112,0,1,() -> {
                circle(0,0,90,ramp(-74,-53,75,55,0x914029,0xfacb81,0x8d482b,0xffefd4,0xab5528));
                circle(0,0,86,new Color(0x06070d));
                for (int r=33; r<86; r+=3)
                    line(new java.awt.geom.Ellipse2D.Double(-r,-r,2*r,2*r),1.2,new Color(0x35404d));
                for (int angle : new int[]{58,238}) {
                    for (int n=-26; n<27; n++) {
                        var wedge = new java.awt.geom.Arc2D.Double(-84,-84,168,168,angle+n,1.7,java.awt.geom.Arc2D.PIE);
                        fill(wedge, tint(0xc6d9ef,(int)(68*pow(cos(n*PI/54),2))));
                    }
                }
                circle(0,0,32, new Color(IVORY));
                circle(0,0,30, ramp(0,-30,0,30,0xff7137,0xc92019,0x8e101a));
                circle(0,0,8, BRASS);
                circle(0,0,4, new Color(0x291213));
                line(path("M -18 -10 Q 0 -27 18 -10 M -10 17 L 10 17"), 2, new Color(IVORY));
                var arm = path("M 68 -70 L 56 -50 51 2 31 24");
                line(arm,12,new Color(0x111018));
                line(arm,7,BRASS);
                line(arm,1.3,Color.WHITE);
                circle(68,-70,12,BRASS);
                circle(68,-70,7,new Color(0x20151b));
                fill(path("M 29 19 L 38 27 23 42 14 34 Z"),BRASS);
            });
        }
    }

    // Individual cuts, never a complete timestamp. The two ellipses and glints are
    // composed at runtime and stay anchored when a digit changes.
    private void moonDial() throws IOException {
        var ref = ImageIO.read(new File(input, "moon-clock.png"));
        if (ref.getWidth() != 1672 || ref.getHeight() != 941) throw new IOException("Unexpected moon dial");
        var atlas = new BufferedImage(6 * 204, 300, BufferedImage.TYPE_INT_ARGB);
        var g = atlas.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        String[] cuts = {
            "M 217 300 L 226 262 Q 267 207 338 226 C 390 239 408 304 371 350 " +
            "L 267 469 391 467 391 509 215 508 215 477 337 343 C 374 290 343 241 287 255 Q 251 269 217 300 Z",
            "M 510 221 C 643 221 639 515 510 515 C 378 515 378 221 510 221 Z " +
            "M 510 252 C 588 252 587 486 510 486 C 429 486 433 252 510 252 Z",
            "M 853 272 C 870 221 942 205 987 239 C 1026 270 1022 336 962 354 " +
            "C 1046 365 1049 481 966 509 C 910 527 857 504 841 452 L 872 433 " +
            "C 893 503 989 497 989 427 Q 988 366 914 372 L 914 340 " +
            "C 991 343 996 252 928 252 Q 895 251 881 285 Z",
            "M 1156 224 L 1192 222 1106 353 C 1145 305 1244 335 1244 423 " +
            "C 1244 547 1049 548 1049 423 Q 1049 389 1076 346 Z " +
            "M 1146 358 C 1225 358 1225 487 1146 487 C 1065 487 1065 358 1146 358 Z",
            "M 780 260 C 579 284 611 500 789 474 C 682 459 643 325 780 260 Z",
            "M 921 561 Q 956 590 929 624 C 901 593 854 604 843 641 " +
            "C 800 636 783 702 851 709 Q 898 712 962 712 C 1015 711 1026 655 974 643 " +
            "C 995 613 971 570 921 561 Z"
        };
        int[] left = {201, 408, 832, 1045, 614, 804};
        int[] top = {218, 218, 218, 218, 252, 560};
        for (int i = 0; i < cuts.length; i++) {
            var cut = path(cuts[i]);
            cut.setWindingRule(Path2D.WIND_EVEN_ODD);
            var cell = (java.awt.Graphics2D) g.create(i * 204, 0, 204, 300);
            cell.translate(-left[i], -top[i]);
            cell.setPaint(new java.awt.TexturePaint(ref, new java.awt.Rectangle(0, 0, 1672, 941)));
            cell.fill(cut);
            cell.setColor(new Color(255, 255, 255, 200));
            cell.setStroke(new BasicStroke(1.55f));
            cell.draw(cut);
            cell.dispose();
        }
        g.dispose();
        ImageIO.write(atlas, "png", new File(output, "moon_cuts.png"));
        ImageIO.write(ref.getSubimage(569, 319, 32, 96), "png", new File(output, "moon_prism.png"));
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

package app.orchard.tv.ui.home

import android.graphics.Canvas
import android.graphics.RectF
import app.orchard.tv.settings.PlateMaterial
import kotlin.math.sin
import kotlin.random.Random

/** Layer deterministic artwork over the material gradient, inside the same SRC_IN mask as the rim. */
internal fun drawIllustratedFinish(canvas: Canvas, surface: RectF, material: PlateMaterial) {
    val scale = surface.width() / 1000f
    val save = canvas.save()
    canvas.translate(surface.left, surface.top)
    canvas.scale(scale, scale)
    val ink = InlayInk(canvas, surface.height() / scale)
    val random = Random(material.id)
    with(ink) {
        when (material) {
            PlateMaterial.Tide -> {
                wash(0x6C051836, 0x004EABCC, 0x5676E6EF, 0x8C003351)
                glow(660f, height * .31f, 213f, 0x6FFFDB8D)
                repeat(160) { i ->
                    val x = random.nextFloat() * 1000
                    val y = (.14f + .89f * random.nextFloat()) * height
                    val sun = x in 590f..732f
                    line(x, y, x + random.nextFloat() * 36, y, if (sun) 0x97FFE3A1 else 0x3D9AF8FF, .4f + random.nextFloat())
                    if (i % 23 == 0) glint(x, y, 3f, 0xA4FFF5D6)
                }
                repeat(13) { i ->
                    val y = height * (.69f + i * .027f)
                    path(if (i % 4 == 0) 0xA3A3F6FC else 0x4C54C7DD, 1.3f) {
                        for (j in 0..200) {
                            val v = y + 5f * sin(j * .34f + i * .12f) + 6f * sin(j * .11f + i * .26f)
                            if (j == 0) moveTo(0f, v) else lineTo(j * 5f, v)
                        }
                    }
                }
            }
            PlateMaterial.Sunstone -> {
                glow(332f, 9f, 175f, 0xADFFD34D)
                glow(785f, height, 164f, 0x9FF78A27)
                repeat(66) { i ->
                    val x = random.nextFloat() * 1000
                    val y = random.nextFloat() * height
                    val r = 17 + random.nextFloat() * 57
                    path(if (i % 2 == 0) 0x32FFF696 else 0x30412B05) {
                        moveTo(x, y)
                        lineTo(x + r * .26f, y - r * .7f)
                        lineTo(x + r, y - r * .9f)
                        lineTo(x + r * .46f, y + r * .49f)
                        close()
                    }
                    line(x, y, x + r * .26f, y - r * .7f, 0x48FFDC77, .8f)
                    if (i % 6 == 0) glint(x, y, 4f, 0xDEFFF390)
                }
            }
            PlateMaterial.Hoarfrost -> {
                wash(0x7CEFFBFF, 0x147B8CD4, 0xAAADDFFF)
                repeat(3) { j ->
                    val y = height * (.86f + .066f * j)
                    path(if (j == 0) 0x5082C3FB else 0x58F2FFFF) {
                        moveTo(0f, height)
                        repeat(56) { i -> lineTo(i * 19f, y - random.nextFloat() * 19f) }
                        lineTo(1000f, height); close()
                    }
                }
                repeat(250) { i ->
                    val x = random.nextFloat() * 1000
                    val y = random.nextFloat() * height
                    dot(x, y, random.nextFloat() * 1.5f + .4f, 0xBBFAFFFF)
                    if (i % 17 == 0) glint(x, y, 4.2f, 0xFFFFFFFF)
                }
            }
            PlateMaterial.Tea -> {
                wash(0x336ADD64, 0x55D0FFBB, 0x9C0D381F)
                repeat(3) { i ->
                    val baseline = height * (.63f + .145f * i)
                    path(0x4914372C) {
                        moveTo(0f, height)
                        for (j in 0..100) {
                            val peak = .1f * sin(j * .39f + i) + .16f * sin(j * .15f - i)
                            lineTo(j * 10f, baseline + height * peak + 5f * random.nextFloat())
                        }
                        lineTo(1000f, height); close()
                    }
                }
                repeat(48) { i ->
                    val x = random.nextFloat() * 1000
                    val y = random.nextFloat() * height
                    if (i % 3 == 0) leaf(x, y, -42f, 22f, 5f, 0x71466E30, 0x86EDFF9D)
                    else line(x, y, x - 8f, y + 22f, 0x43D8FFB7, .65f)
                }
            }
            PlateMaterial.Horizon -> {
                val skyline = .48f * height
                wash(0x4C321187, 0xA5FE2688, 0xABFF7945, 0xE0110B35, 0xD05F20C9)
                path(0xA2130B3C) {
                    moveTo(0f, skyline)
                    repeat(100) { i ->
                        val x = i * 10f
                        val y = skyline - random.nextFloat() * height * .31f
                        lineTo(x, y); lineTo(x + 10, y)
                    }
                    lineTo(1000f, skyline); close()
                }
                repeat(49) { i ->
                    val d = (i - 24) * 26f
                    line(500f + d * .5f, skyline, 500f + d, height, 0x918B6FFF, 1.05f)
                }
                repeat(9) { i ->
                    val y = skyline + (height - skyline) * i * i / 64f
                    line(0f, y, 1000f, y, 0xB149E8FF, .8f)
                }
                line(0f, skyline, 1000f, skyline, 0xEF9AFFFF, 2f)
            }
            PlateMaterial.Chart -> {
                for (x in 0..1000 step 26) line(x.toFloat(), 0f, x.toFloat(), height, 0x30AFDBC9, .65f)
                for (y in 0..height.toInt() step 20) line(0f, y.toFloat(), 1000f, y.toFloat(), 0x30AFDBC9, .65f)
                for (x in listOf(132f, 500f, 868f)) {
                    at(x, height * .5f) {
                        repeat(12) { i -> at(0f, 0f, i * 15f) {
                            line(0f, -175f, 0f, 175f, 0x53EAB56F, .75f)
                        } }
                        repeat(4) { i -> dot(0f, 0f, 22f + i * 26f, 0x69EDC081, .95f) }
                    }
                }
                repeat(6) { i ->
                    path(0x67EAD793, .76f) {
                        for (j in 0..200) {
                            val y = (.48f + .32f * sin(j * .155f) + .056f * sin(j * .77f + i * .27f)) * height + i * 5f
                            if (j == 0) moveTo(0f, y) else lineTo(j * 5f, y)
                        }
                    }
                }
            }
            PlateMaterial.Glasswork -> {
                val glass = longArrayOf(0x756B31ED, 0x659C1F51, 0x65FF6596, 0x7B1398BC, 0x7EEB9C52)
                val pitch = (height / 4f).coerceIn(18f, 35f)
                for (j in 0..(height / pitch).toInt() + 1) {
                    val y = j * pitch
                    for (i in 0..(500f / pitch).toInt() + 1) {
                        val x = (2 * i + j % 2) * pitch
                        path(glass[random.nextInt(glass.size)]) {
                            moveTo(x, y - pitch); lineTo(x + pitch, y)
                            lineTo(x, y + pitch); lineTo(x - pitch, y); close()
                        }
                        path(0xBFFFCD91, .85f) {
                            moveTo(x - pitch, y); lineTo(x, y - pitch); lineTo(x + pitch, y)
                        }
                        dot(x, y, 2.2f, 0xA1FFF1A8)
                    }
                }
            }
            PlateMaterial.Vermilion -> {
                wash(0x57FF974A, 0x6F700213, 0x46F54B12)
                repeat(5) { i ->
                    val y = height - i * 8f
                    for (j in 0..34) {
                        val x = j * 30f + (i % 2) * 15f
                        repeat(3) { k ->
                            val r = 14f - k * 4
                            path(0x7CFFBF51, .88f) {
                                moveTo(x - r, y)
                                cubicTo(x - r, y - 1.33f * r, x + r, y - 1.33f * r, x + r, y)
                            }
                        }
                    }
                }
                repeat(205) {
                    val x = random.nextFloat() * 1000f
                    val y = random.nextFloat() * height
                    line(x, y, x + 3f * random.nextFloat(), y - .7f, 0xBCFFD379, 1.35f)
                }
            }
            PlateMaterial.Grooves -> {
                wash(0x41C0DDFC, 0x55131722, 0xAC00040C)
                repeat(62) { i ->
                    dot(500f, height * 1.8f, height + 6f * i, if (i % 5 == 0) 0x498DAABB else 0x1BDAE4FD, .85f)
                }
                repeat(143) { i ->
                    val x = i * 7f
                    val a = (.14f + .31f * random.nextFloat()) * height
                    line(x, height / 2f - a, x, height / 2f + a, 0x5297D6FA, 1.8f)
                }
                glow(633f, 0f, 145f, 0x4CA8ECFF)
            }
            PlateMaterial.Lilac -> {
                glow(326f, height, 164f, 0x93DEB4FF)
                glow(817f, 0f, 92f, 0x7974EBC9)
                repeat(84) { i ->
                    val x = random.nextFloat() * 1000
                    val y = random.nextFloat() * height
                    if (i % 3 == 0) {
                        val r = 4f + 13f * random.nextFloat()
                        dot(x, y, r, 0x2BD4C8FF)
                        dot(x, y, r, 0x57999CF3, .7f)
                    } else {
                        leaf(x, y, random.nextFloat() * 360, 14f, 7f, 0x87E8ADF7, 0x73FFC4E9)
                    }
                    if (i % 7 == 0) glint(x, y, 4f, 0xFDFFF4AA)
                }
            }
            else -> Unit
        }
        wash(0x6EFFFFFF, 0x0EFFFFFF, 0x00000000, 0x30070721, 0x45FFFFFF)
    }
    canvas.restoreToCount(save)
}

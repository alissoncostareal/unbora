package com.unbora.app.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.unbora.app.BuildConfig
import com.unbora.app.R
import com.unbora.app.data.Kept
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.max

private const val INSTAGRAM = "com.instagram.android"
private const val WIDTH = 1080
private const val HEIGHT = 1920

/** O toque que monta a figurinha e abre o story. Toques repetidos esperam o primeiro terminar. */
@Composable
fun rememberStory(): (item: Kept, been: Boolean) -> Unit {
    val context = LocalContext.current
    val words = LocalWords.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    return { item, been ->
        if (!busy) {
            busy = true
            scope.launch {
                try {
                    context.openStory(item, words, been)
                } catch (_: IOException) {
                    // sem espaço para a imagem: ainda dá para mandar o texto
                    context.share(item.place)
                } finally {
                    busy = false
                }
            }
        }
    }
}

/**
 * Com o Instagram e o ID da Meta, o fundo e a figurinha vão separados e a pessoa move a figurinha no editor.
 * Sem um dos dois, vai uma imagem só pelo compartilhamento do celular.
 */
private suspend fun Context.openStory(item: Kept, words: Words, been: Boolean) {
    val photo = knownPhoto(item.place)?.let { url ->
        val request = ImageRequest.Builder(this).data(url).size(HEIGHT).allowHardware(false).build()
        SingletonImageLoader.get(this).execute(request).image?.toBitmap()
    }
    val editor = Intent("com.instagram.share.ADD_TO_STORY").setPackage(INSTAGRAM)
    val direct = BuildConfig.META_APP_ID.isNotEmpty() && packageManager.resolveActivity(editor.setType("image/jpeg"), 0) != null
    val intent = withContext(Dispatchers.Default) {
        val art = StoryArt(this@openStory, item, words)
        val background = art.background(photo)
        val sticker = art.sticker(been)
        val folder = File(cacheDir, "story").apply {
            deleteRecursively()
            mkdirs()
        }
        if (direct) {
            val stickerUri = save(sticker, folder, "sticker", Bitmap.CompressFormat.PNG)
            grantUriPermission(INSTAGRAM, stickerUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            editor.setDataAndType(save(background, folder, "fundo", Bitmap.CompressFormat.JPEG), "image/jpeg")
                .putExtra("source_application", BuildConfig.META_APP_ID)
                .putExtra("interactive_asset_uri", stickerUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            Canvas(background).drawBitmap(sticker, (WIDTH - sticker.width) / 2f, (HEIGHT - sticker.height) / 2f, null)
            val uri = save(background, folder, "story", Bitmap.CompressFormat.JPEG)
            val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(item.place.name, uri)
            Intent.createChooser(send, null)
        }
    }
    launch(intent)
}

/** O nome muda a cada vez: quem recebe pode guardar a imagem anterior pelo endereço. */
private fun Context.save(bitmap: Bitmap, folder: File, name: String, format: Bitmap.CompressFormat): Uri {
    val file = File(folder, "$name-${System.currentTimeMillis()}.${if (format == Bitmap.CompressFormat.PNG) "png" else "jpg"}")
    file.outputStream().use { if (!bitmap.compress(format, 92, it)) throw IOException("imagem não gravada") }
    return FileProvider.getUriForFile(this, "$packageName.files", file)
}

/** Desenha em pixels fixos: o tamanho do story não depende da tela nem da fonte escolhida no celular. */
private class StoryArt(context: Context, private val item: Kept, private val words: Words) {
    private val place = item.place
    private val archivo: Typeface = context.resources.getFont(R.font.archivo)
    private val figtree: Typeface = context.resources.getFont(R.font.figtree)
    private val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL

    /** A foto do lugar com o crédito, ou a cor do tipo com o desenho dele. */
    fun background(photo: Bitmap?): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(place.kind.tone.toArgb())
        if (photo == null) {
            canvas.icon(Icons.of(place.kind), 420f, 1050f, 900f, Snow.copy(alpha = 0.2f).toArgb())
            return bitmap
        }
        val scale = max(WIDTH / photo.width.toFloat(), HEIGHT / photo.height.toFloat())
        val (w, h) = photo.width * scale to photo.height * scale
        canvas.drawBitmap(photo, null, RectF((WIDTH - w) / 2, (HEIGHT - h) / 2, (WIDTH + w) / 2, (HEIGHT + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        // acima da faixa de baixo, que o Instagram cobre com os botões dele
        val credit = line(words(R.string.photo_from_site), text(30f, 500, Snow.toArgb()), WIDTH - 2 * CREDIT_SIDE - 40)
        val top = HEIGHT - 330f
        val width = credit.getLineWidth(0) + 40
        val left = if (rtl) WIDTH - CREDIT_SIDE - width else CREDIT_SIDE.toFloat()
        canvas.drawRect(left, top, left + width, top + credit.height + 24, Paint().apply { color = Ground.copy(alpha = 0.8f).toArgb() })
        canvas.text(credit, if (rtl) left + width - 20 - credit.width else left + 20, top + 12)
        return bitmap
    }

    /** Com [been], a figurinha diz que a pessoa esteve lá e o tipo do lugar desce para a linha do bairro. */
    fun sticker(been: Boolean): Bitmap {
        val inner = STICKER - 2 * PAD
        val kind = words.kind(place.kind)
        val top = line(if (been) words(R.string.been_here) else kind, text(40f, 600, Ground.toArgb()), inner - TILE - 32)
        val name = title(place.name, inner)
        val where = line(words.list(kind.takeIf { been }, place.neighborhood, words.name(item.city)), text(38f, 400, PaperMuted.toArgb()), inner)
        val brand = line("unbora.", heading(46f), inner)
        // o story não leva a lugar nenhum ao tocar: o endereço precisa ser lido
        val address = line("unbora.com.br", text(34f, 500, PaperMuted.toArgb()), inner)

        val nameTop = PAD + TILE + 40
        val whereTop = nameTop + name.height + 16
        val ruleTop = whereTop + where.height + 40
        val brandTop = ruleTop + 28
        val bitmap = Bitmap.createBitmap(STICKER, brandTop + brand.height + 40, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Snow.toArgb())

        val tile = if (rtl) STICKER - PAD - TILE else PAD
        canvas.drawRect(tile.toFloat(), PAD.toFloat(), (tile + TILE).toFloat(), (PAD + TILE).toFloat(), Paint().apply { color = place.kind.tone.toArgb() })
        canvas.icon(Icons.of(place.kind), tile + 26f, PAD + 26f, TILE - 52f, Snow.toArgb())
        canvas.text(top, if (rtl) PAD.toFloat() else PAD + TILE + 32f, PAD + (TILE - top.height) / 2f)
        canvas.text(name, PAD.toFloat(), nameTop.toFloat())
        canvas.text(where, PAD.toFloat(), whereTop.toFloat())
        canvas.drawRect(PAD.toFloat(), ruleTop.toFloat(), (STICKER - PAD).toFloat(), ruleTop + 3f, Paint().apply { color = Ground.toArgb() })
        canvas.text(brand, PAD.toFloat(), brandTop.toFloat())
        val end = if (rtl) PAD - (inner - address.getLineWidth(0)) else PAD + inner - address.getLineWidth(0)
        canvas.text(address, end, brandTop + brand.getLineBaseline(0).toFloat() - address.getLineBaseline(0))
        return bitmap
    }

    /** Diminui até caber em três linhas sem partir palavra. */
    private fun title(text: String, width: Int): StaticLayout {
        var size = 104f
        while (size > 56f) {
            val paint = heading(size)
            val whole = text.split(' ').all { paint.measureText(it) <= width }
            if (whole && layout(text, paint, width, Int.MAX_VALUE).lineCount <= 3) break
            size -= 8f
        }
        return layout(text, heading(size), width, 3)
    }

    private fun line(text: String, paint: TextPaint, width: Int) = layout(text, paint, width, 1)

    private fun layout(text: String, paint: TextPaint, width: Int, lines: Int): StaticLayout {
        // nome em letra latina também encosta à direita quando o app está em árabe
        val natural = TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, 0, text.length) == rtl
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(if (natural) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE)
            .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
            .setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build()
    }

    private fun heading(size: Float) = paint(archivo, size, Ground.toArgb(), "'wght' 800, 'wdth' 100")

    private fun text(size: Float, weight: Int, color: Int) = paint(figtree, size, color, "'wght' $weight")

    private fun paint(face: Typeface, size: Float, color: Int, axes: String) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = size
        this.color = color
        fontVariationSettings = axes
    }

    private fun Canvas.text(layout: StaticLayout, x: Float, y: Float) {
        save()
        translate(x, y)
        layout.draw(this)
        restore()
    }

    private fun Canvas.icon(icon: ImageVector, x: Float, y: Float, size: Float, color: Int) {
        // uma camada só: traços translúcidos que se cruzam não escurecem
        val layer = saveLayerAlpha(null, color ushr 24)
        translate(x, y)
        scale(size / icon.viewportWidth, size / icon.viewportHeight)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color or (0xFF shl 24)
            style = Paint.Style.STROKE
            strokeWidth = 1.75f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        icon.root.filterIsInstance<VectorPath>().forEach { drawPath(it.pathData.toPath().asAndroidPath(), stroke) }
        restoreToCount(layer)
    }

    private companion object {
        const val STICKER = 860
        const val PAD = 56
        const val TILE = 112
        const val CREDIT_SIDE = 60
    }
}

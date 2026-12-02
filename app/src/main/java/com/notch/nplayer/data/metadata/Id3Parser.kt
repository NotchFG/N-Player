package com.notch.nplayer.data.metadata

/** Una línea de letra sincronizada (formato SYLT / LRC). */
data class LyricLine(val timeMs: Long, val text: String)

/**
 * Metadatos avanzados leídos directamente del archivo.
 * Complementa a MediaMetadataRetriever (que no expone compositor, disc,
 * letras embebidas ni bitrate exacto de todos los formatos).
 */
data class AdvancedTags(
    var title: String? = null,
    var artist: String? = null,
    var album: String? = null,
    var albumArtist: String? = null,
    var composer: String? = null,
    var genre: String? = null,
    var year: String? = null,
    var track: Int? = null,
    var trackTotal: Int? = null,
    var disc: Int? = null,
    var discTotal: Int? = null,
    var bitrateKbps: Int? = null,
    var sampleRateHz: Int? = null,
    var lyricUnsynced: String? = null,
    var lyricSynced: List<LyricLine>? = null,
    var coverArt: ByteArray? = null,
    var coverMime: String? = null,
    var hasId3v1: Boolean = false,
    var hasId3v2: Boolean = false,
    var hasApeTag: Boolean = false,
) {
    val hasLyrics: Boolean
        get() = !lyricSynced.isNullOrEmpty() || !lyricUnsynced.isNullOrBlank()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AdvancedTags) return false
        return title == other.title && artist == other.artist && album == other.album
    }

    override fun hashCode(): Int = (title ?: "").hashCode() * 31 + (artist ?: "").hashCode()
}

/**
 * Lector de etiquetas MP3: ID3v1, ID3v2.3/v2.4 (texto, APIC, USLT, SYLT) y APEv2,
 * más bitrate/sample rate del primer frame de audio MPEG.
 *
 * Diseñado para ser tolerante: cualquier lectura parcial no lanza excepciones
 * y devuelve lo que se pudo extraer.
 */
object Id3Parser {

    fun parse(path: String): AdvancedTags {
        val tags = AdvancedTags()
        try {
            java.io.RandomAccessFile(path, "r").use { r ->
                val length = r.length()
                if (length < 128) return tags

                // ID3v2 (al inicio)
                val header = ByteArray(3)
                r.seek(0)
                r.readFully(header)
                if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
                    tags.hasId3v2 = true
                    parseId3v2(r, tags)
                }

                // APEv2 (antes del footer ID3v1, al final)
                if (length > 32) {
                    val apeSize = findApeSize(r, length)
                    if (apeSize > 0) {
                        tags.hasApeTag = true
                        parseApe(r, length - apeSize, tags)
                    }
                }

                // ID3v1 (últimos 128 bytes)
                if (length >= 128) {
                    r.seek(length - 128)
                    val tag = ByteArray(3)
                    r.readFully(tag)
                    if (tag[0] == 'T'.code.toByte() && tag[1] == 'A'.code.toByte() && tag[2] == 'G'.code.toByte()) {
                        tags.hasId3v1 = true
                        parseId3v1(r, tags)
                    }
                }

                // Audio MPEG: bitrate + sample rate del primer frame válido
                parseMpegFrameInfo(r, length, tags)
            }
        } catch (_: Exception) {
            // Tolerante: devolvemos lo que se haya extraído
        }
        return tags
    }

    // ───────────────────────────── ID3v2 ─────────────────────────────

    private fun parseId3v2(r: java.io.RandomAccessFile, tags: AdvancedTags) {
        r.seek(0)
        val header = ByteArray(10)
        r.readFully(header)
        val major = header[3].toInt() and 0xFF
        val flags = header[4].toInt() and 0xFF
        val size = synchsafe(header, 6)
        if (size <= 0 || size > 64 * 1024 * 1024) return

        val body = ByteArray(size)
        r.readFully(body)

        // Des-sincronización global (flag bit 7)
        val data = if ((flags and 0x80) != 0) desync(body) else body

        var offset = 0
        // Cabecera extendida
        if ((flags and 0x40) != 0 && data.size > 4) {
            val extSize = if (major >= 4) synchsafe(data, 0) else readBeInt(data, 0)
            offset = if (major >= 4) extSize else extSize + 4
            if (offset < 0 || offset > data.size) offset = 0
        }

        val frameHeaderSize = if (major >= 4) 10 else 10 // 4 ID + 4 size + 2 flags (ambas versiones)
        while (offset + frameHeaderSize <= data.size) {
            val id = String(data, offset, 4, Charsets.ISO_8859_1)
            if (id[0] == '\u0000') break // padding
            if (!id.all { it in 'A'..'Z' || it in '0'..'9' }) break

            val rawSize = readBeInt(data, offset + 4)
            val frameSize = if (major >= 4) synchsafe(data, offset + 4) else rawSize
            if (frameSize <= 0 || offset + frameHeaderSize + frameSize > data.size) break

            val bodyStart = offset + frameHeaderSize
            val frameBody = data.copyOfRange(bodyStart, bodyStart + frameSize)

            try {
                when (id) {
                    "TIT2" -> textOf(frameBody)?.let { tags.title = it }
                    "TPE1" -> textOf(frameBody)?.let { tags.artist = it }
                    "TPE2" -> textOf(frameBody)?.let { tags.albumArtist = it }
                    "TALB" -> textOf(frameBody)?.let { tags.album = it }
                    "TCOM" -> textOf(frameBody)?.let { tags.composer = it }
                    "TCON" -> textOf(frameBody)?.let { tags.genre = cleanGenre(it) }
                    "TYER", "TDRC" -> textOf(frameBody)?.let { tags.year = it.take(4) }
                    "TRCK" -> textOf(frameBody)?.let {
                        val (n, t) = splitNumber(it); tags.track = n; tags.trackTotal = t
                    }
                    "TPOS" -> textOf(frameBody)?.let {
                        val (n, t) = splitNumber(it); tags.disc = n; tags.discTotal = t
                    }
                    "USLT" -> parseUslt(frameBody)?.let {
                        if (tags.lyricUnsynced.isNullOrBlank()) tags.lyricUnsynced = it
                    }
                    "SYLT" -> parseSylt(frameBody)?.let {
                        if (tags.lyricSynced.isNullOrEmpty()) tags.lyricSynced = it
                    }
                    "APIC" -> parseApic(frameBody)?.let { (bytes, mime) ->
                        if (tags.coverArt == null) { tags.coverArt = bytes; tags.coverMime = mime }
                    }
                }
            } catch (_: Exception) {
                // frame corrupto: seguimos con el siguiente
            }

            offset += frameHeaderSize + frameSize
        }
    }

    private fun parseId3v1(r: java.io.RandomAccessFile, tags: AdvancedTags) {
        val buf = ByteArray(128)
        r.readFully(buf)
        fun str(start: Int, len: Int): String =
            String(buf, start, len, Charsets.ISO_8859_1).trim { it <= ' ' || it == '\u0000' }

        fun setIfEmpty(current: String?, value: String): String? =
            if (current.isNullOrBlank() && value.isNotBlank()) value else current

        tags.title = setIfEmpty(tags.title, str(3, 30))
        tags.artist = setIfEmpty(tags.artist, str(33, 30))
        tags.album = setIfEmpty(tags.album, str(63, 30))
        tags.year = setIfEmpty(tags.year, str(93, 4))
        val genreIndex = buf[127].toInt() and 0xFF
        if (tags.genre.isNullOrBlank() && genreIndex < ID3V1_GENRES.size) {
            tags.genre = ID3V1_GENRES[genreIndex]
        }
        // TRCK v1.1: comentario[28..29] = 0x00 + número de pista
        if (tags.track == null && buf[125].toInt() == 0 && buf[126].toInt() != 0) {
            tags.track = buf[126].toInt() and 0xFF
        }
    }

    // ───────────────────────────── APEv2 ─────────────────────────────

    private fun findApeSize(r: java.io.RandomAccessFile, length: Long): Int {
        // Footer APE: "APETAGEX" (8) + version(4) + item count(4) + size(4) + flags(4) + reserved(8) = 32
        val searchFrom = (length - 128 - 32).coerceAtLeast(0)
        val window = ByteArray((length - searchFrom).toInt().coerceAtMost(4096))
        r.seek(searchFrom)
        r.readFully(window)
        for (i in window.size - 32 downTo 0) {
            if (window[i] == 'A'.code.toByte() && window[i + 1] == 'P'.code.toByte() &&
                window[i + 2] == 'E'.code.toByte() && window[i + 3] == 'T'.code.toByte()
            ) {
                val size = readLeInt(window, i + 12)
                val flags = readLeInt(window, i + 20)
                val headerPresent = (flags and 0x80000000.toInt()) != 0
                val total = if (headerPresent) size + 32 else size
                if (total in 32 until length) return total
            }
        }
        return 0
    }

    private fun parseApe(r: java.io.RandomAccessFile, start: Long, tags: AdvancedTags) {
        r.seek(start)
        val size = (r.length() - start - 32).coerceAtMost(256 * 1024).toInt()
        if (size <= 0) return
        val buf = ByteArray(size)
        r.readFully(buf)

        var offset = 0
        // Saltar cabecera APE si la hay
        if (size >= 32 && String(buf, 0, 8, Charsets.ISO_8859_1) == "APETAGEX") {
            offset = 32
        }
        val itemCount = readLeInt(buf, 16) // del footer dentro del buffer si existe
        var count = 0
        while (offset + 8 <= buf.size && count < 256) {
            val itemSize = readLeInt(buf, offset)
            val flags = readLeInt(buf, offset + 4)
            if (itemSize <= 0 || itemSize > buf.size) break
            var keyEnd = offset + 8
            while (keyEnd < buf.size && buf[keyEnd] != 0.toByte()) keyEnd++
            if (keyEnd >= buf.size) break
            val key = String(buf, offset + 8, keyEnd - offset - 8, Charsets.ISO_8859_1)
            val valueStart = keyEnd + 1
            val valueEnd = valueStart + itemSize
            if (valueEnd > buf.size) break
            val isBinary = (flags and 0x00000002) != 0

            if (!isBinary) {
                val value = String(buf, valueStart, itemSize, Charsets.UTF_8).trim()
                fun setIfEmpty(current: String?): String? =
                    if (current.isNullOrBlank() && value.isNotBlank()) value else current
                when (key.lowercase()) {
                    "title" -> tags.title = setIfEmpty(tags.title)
                    "artist" -> tags.artist = setIfEmpty(tags.artist)
                    "album" -> tags.album = setIfEmpty(tags.album)
                    "album artist" -> tags.albumArtist = setIfEmpty(tags.albumArtist)
                    "genre" -> tags.genre = setIfEmpty(tags.genre)
                    "year" -> tags.year = setIfEmpty(tags.year)?.take(4)
                    "composer" -> tags.composer = setIfEmpty(tags.composer)
                    "track" -> if (tags.track == null) {
                        val (n, t) = splitNumber(value); tags.track = n; tags.trackTotal = t
                    }
                    "lyrics" -> if (tags.lyricUnsynced.isNullOrBlank()) tags.lyricUnsynced = value
                }
            } else if (key.startsWith("Cover Art", ignoreCase = true) && tags.coverArt == null) {
                // Binary: nombre de archivo null-terminated + datos
                var nameEnd = valueStart
                while (nameEnd < valueEnd && buf[nameEnd] != 0.toByte()) nameEnd++
                val imageStart = (nameEnd + 1).coerceAtMost(valueEnd)
                if (imageStart < valueEnd) {
                    tags.coverArt = buf.copyOfRange(imageStart, valueEnd)
                    tags.coverMime = if (tags.coverArt!!.size > 3 &&
                        tags.coverArt!![0] == 0xFF.toByte()) "image/jpeg" else "image/png"
                }
            }
            offset = valueEnd
            count++
        }
        if (itemCount > 0) { /* consumido */ }
    }

    // ───────────────────────── Frames de texto / letras / carátula ─────────────────────────

    private fun textOf(body: ByteArray): String? {
        if (body.isEmpty()) return null
        val encoding = body[0].toInt() and 0xFF
        val text = decode(body, 1, body.size - 1, encoding)
        val cleaned = text.trim { it == '\u0000' || it == ' ' }
        return cleaned.ifBlank { null }
    }

    private fun parseUslt(body: ByteArray): String? {
        if (body.size < 5) return null
        val encoding = body[0].toInt() and 0xFF
        // lang (3 bytes) + descripción (null-terminated según encoding)
        val descStart = 4
        val term = if (encoding == 1 || encoding == 2) 2 else 1
        var i = descStart
        while (i + term <= body.size) {
            val isTerminator = if (term == 1) body[i] == 0.toByte()
            else body[i] == 0.toByte() && body[i + 1] == 0.toByte()
            if (isTerminator) break
            i += term
        }
        val textStart = (i + term).coerceAtMost(body.size)
        val lyric = decode(body, textStart, body.size - textStart, encoding).trim()
        return lyric.ifBlank { null }
    }

    private fun parseSylt(body: ByteArray): List<LyricLine>? {
        if (body.size < 8) return null
        val encoding = body[0].toInt() and 0xFF
        val timeStampFormat = body[3].toInt() and 0xFF // 2 = MPEG frames
        val term = if (encoding == 1 || encoding == 2) 2 else 1

        // saltar descriptor null-terminated
        var i = 7
        while (i + term <= body.size) {
            val isTerminator = if (term == 1) body[i] == 0.toByte()
            else body[i] == 0.toByte() && body[i + 1] == 0.toByte()
            if (isTerminator) break
            i += term
        }
        i += term

        val lines = mutableListOf<LyricLine>()
        var currentText = StringBuilder()
        while (i < body.size) {
            // texto null-terminated
            val textStart = i
            while (i < body.size) {
                val isTerminator = if (term == 1) body[i] == 0.toByte()
                else i + 1 < body.size && body[i] == 0.toByte() && body[i + 1] == 0.toByte()
                if (isTerminator) break
                i += term
            }
            val text = decode(body, textStart, i - textStart, encoding).trim()
            i += term
            if (i + 4 > body.size) break
            val stamp = readBeInt(body, i)
            i += 4
            val timeMs = if (timeStampFormat == 2) stamp * 26L / 100L else stamp.toLong() // MPEG frame → ms (aprox)
            if (text.isNotEmpty()) {
                lines.add(LyricLine(timeMs.coerceAtLeast(0), text))
                currentText.append(text).append('\n')
            }
        }
        return lines.takeIf { it.isNotEmpty() }
    }

    private data class ApicResult(val bytes: ByteArray, val mime: String)

    private fun parseApic(body: ByteArray): ApicResult? {
        if (body.size < 6) return null
        val encoding = body[0].toInt() and 0xFF
        var i = 1
        val mimeStart = i
        while (i < body.size && body[i] != 0.toByte()) i++
        val mime = String(body, mimeStart, i - mimeStart, Charsets.ISO_8859_1).ifBlank { "image/jpeg" }
        i++ // null
        if (i >= body.size) return null
        i++ // tipo de picture
        val term = if (encoding == 1 || encoding == 2) 2 else 1
        while (i + term <= body.size) {
            val isTerminator = if (term == 1) body[i] == 0.toByte()
            else body[i] == 0.toByte() && body[i + 1] == 0.toByte()
            if (isTerminator) break
            i += term
        }
        i += term
        if (i >= body.size) return null
        return ApicResult(body.copyOfRange(i, body.size), mime)
    }

    // ───────────────────────── Info de frame MPEG ─────────────────────────

    private fun parseMpegFrameInfo(r: java.io.RandomAccessFile, length: Long, tags: AdvancedTags) {
        val start = if (tags.hasId3v2) {
            r.seek(0)
            val h = ByteArray(10)
            r.readFully(h)
            (synchsafe(h, 6) + 10).toLong().coerceAtMost(length - 4)
        } else 0L

        val scanLen = 8192L
        val buf = ByteArray(minOf(scanLen, length - start).toInt())
        r.seek(start)
        r.readFully(buf)

        var i = 0
        while (i + 4 <= buf.size) {
            if (buf[i].toInt() == 0xFF && (buf[i + 1].toInt() and 0xE0) == 0xE0) {
                val b1 = buf[i + 1].toInt() and 0xFF
                val b2 = buf[i + 2].toInt() and 0xFF
                val b3 = buf[i + 3].toInt() and 0xFF
                val versionBits = (b1 shr 3) and 0x03   // 0=2.5, 1=reserved, 2=2, 3=1
                val layerBits = (b1 shr 1) and 0x03     // 1=III, 2=II, 3=I
                val bitrateIdx = (b2 shr 4) and 0x0F
                val sampleIdx = (b2 shr 2) and 0x03
                val padding = (b2 shr 1) and 0x01
                if (versionBits == 1 || layerBits == 0 || bitrateIdx == 0 ||
                    bitrateIdx == 0x0F || sampleIdx == 3
                ) { i++; continue }

                val mpeg1 = versionBits == 3
                val layer3 = layerBits == 1
                val brTable = if (mpeg1) BR_V1 else BR_V2
                val srTable = if (mpeg1) SR_V1 else SR_V2
                val bitrate = if (layer3) brTable[bitrateIdx] else brTable[bitrateIdx] * 2 / 3
                val sampleRate = srTable[sampleIdx]
                if (bitrate in 8..320 && sampleRate > 0) {
                    tags.bitrateKbps = bitrate
                    tags.sampleRateHz = sampleRate
                    // Duración estimada (solo si aún no tenemos)
                    return
                }
            }
            i++
        }
    }

    // ───────────────────────── Utilidades ─────────────────────────

    private fun decode(bytes: ByteArray, offset: Int, length: Int, encoding: Int): String {
        if (length <= 0) return ""
        val safeOffset = offset.coerceIn(0, bytes.size)
        val safeLen = length.coerceIn(0, bytes.size - safeOffset)
        return when (encoding) {
            0 -> String(bytes, safeOffset, safeLen, Charsets.ISO_8859_1)
            1 -> {
                // UTF-16 con BOM
                if (safeLen >= 2) {
                    val bomLE = bytes[safeOffset] == 0xFF.toByte() && bytes[safeOffset + 1] == 0xFE.toByte()
                    val bomBE = bytes[safeOffset] == 0xFE.toByte() && bytes[safeOffset + 1] == 0xFF.toByte()
                    val cs = when {
                        bomLE -> Charsets.UTF_16LE
                        bomBE -> Charsets.UTF_16BE
                        else -> Charsets.UTF_16
                    }
                    val skip = if (bomLE || bomBE) 2 else 0
                    String(bytes, safeOffset + skip, safeLen - skip, cs)
                } else ""
            }
            2 -> String(bytes, safeOffset, safeLen, Charsets.UTF_16BE)
            else -> String(bytes, safeOffset, safeLen, Charsets.UTF_8)
        }.replace("\u0000", "").trim()
    }

    private fun desync(bytes: ByteArray): ByteArray {
        val out = ByteArray(bytes.size)
        var j = 0
        var i = 0
        while (i < bytes.size) {
            out[j++] = bytes[i]
            if (bytes[i] == 0xFF.toByte() && i + 1 < bytes.size && bytes[i + 1] == 0x00.toByte()) {
                i += 2 // salta el 0x00 insertado
            } else {
                i++
            }
        }
        return out.copyOf(j)
    }

    private fun synchsafe(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun readBeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readLeInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun splitNumber(value: String): Pair<Int?, Int?> {
        val parts = value.split("/")
        val n = parts.getOrNull(0)?.trim()?.toIntOrNull()
        val t = parts.getOrNull(1)?.trim()?.toIntOrNull()
        return n to t
    }

    private fun cleanGenre(raw: String): String {
        // "(17)Rock" → "Rock"
        val paren = Regex("""^\((\d+)\)(.*)$""").find(raw)
        if (paren != null) {
            val idx = paren.groupValues[1].toIntOrNull()
            val name = paren.groupValues[2].trim()
            if (name.isNotBlank()) return name
            if (idx != null && idx in ID3V1_GENRES.indices) return ID3V1_GENRES[idx]
        }
        return raw.trim()
    }

    private val BR_V1 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0)
    private val BR_V2 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0)
    private val SR_V1 = intArrayOf(44100, 48000, 32000, 0)
    private val SR_V2 = intArrayOf(22050, 24000, 16000, 0)

    private val ID3V1_GENRES = arrayOf(
        "Blues", "Classic Rock", "Country", "Dance", "Disco", "Funk", "Grunge", "Hip-Hop",
        "Jazz", "Metal", "New Age", "Oldies", "Other", "Pop", "R&B", "Rap", "Reggae", "Rock",
        "Techno", "Industrial", "Alternative", "Ska", "Death Metal", "Pranks", "Soundtrack",
        "Euro-Techno", "Ambient", "Trip-Hop", "Vocal", "Jazz+Funk", "Fusion", "Trance",
        "Classical", "Instrumental", "Acid", "House", "Game", "Sound Clip", "Gospel", "Noise",
        "Alternative Rock", "Bass", "Soul", "Punk", "Space", "Meditative",
        "Instrumental Pop", "Instrumental Rock", "Ethnic", "Gothic", "Darkwave",
        "Techno-Industrial", "Electronic", "Pop-Folk", "Eurodance", "Dream", "Southern Rock",
        "Comedy", "Cult", "Gangsta", "Top 40", "Christian Rap", "Pop/Funk", "Jungle",
        "Native American", "Cabaret", "New Wave", "Psychedelic", "Rave", "Showtunes",
        "Trailer", "Lo-Fi", "Tribal", "Acid Punk", "Acid Jazz", "Polka", "Retro", "Musical",
        "Rock & Roll", "Hard Rock", "Folk", "Folk-Rock", "National Folk", "Swing", "Fast Fusion",
        "Bebob", "Latin", "Revival", "Celtic", "Bluegrass", "Avantgarde", "Gothic Rock",
        "Progressive Rock", "Psychedelic Rock", "Symphonic Rock", "Slow Rock", "Big Band",
        "Chorus", "Easy Listening", "Acoustic", "Humour", "Speech", "Chanson", "Opera",
        "Chamber Music", "Sonata", "Symphony", "Booty Bass", "Primus", "Porn Groove",
        "Satire", "Slow Jam", "Club", "Tango", "Samba", "Folklore", "Ballad", "Power Ballad",
        "Rhythmic Soul", "Freestyle", "Duet", "Punk Rock", "Drum Solo", "A capella",
        "Euro-House", "Dance Hall", "Goa", "Drum & Bass", "Club-House", "Hardcore", "Terror",
        "Indie", "BritPop", "Negerpunk", "Polsk Punk", "Beat", "Christian Gangsta Rap",
        "Heavy Metal", "Black Metal", "Crossover", "Contemporary Christian", "Christian Rock",
        "Merengue", "Salsa", "Thrash Metal", "Anime", "Jpop", "Synthpop",
    )
}

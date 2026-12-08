package cl.panelauto.core

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Una calle (o el trozo dentro de una celda). Coordenadas en microgrados. */
class Way(
    val cls: Int,
    val oneway: Boolean,
    val lanes: Int,
    val maxspeed: Int,
    val name: String,
    val turnLanes: String,
    val lon: IntArray,
    val lat: IntArray,
    /** False: copia en sentido contrario de una calle de doble sentido; no se dibuja. */
    val draw: Boolean = true,
)

/** Lector de chile-roads.bin (formato en tools/roadfile.py). */
class RoadFile(file: File) {
    private val raf = RandomAccessFile(file, "r")
    private val cellSize: Int
    private val index = HashMap<Long, LongArray>() // clave celda -> [offset, largo]
    private val cache = object : LinkedHashMap<Long, List<Way>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, List<Way>>?) = size > 64
    }

    init {
        val head = read(0, 14)
        require(head.get().toInt() == 'P'.code && head.get().toInt() == 'A'.code &&
            head.get().toInt() == 'R'.code && head.get().toInt() == '1'.code) { "archivo de mapa inválido" }
        head.short // versión
        cellSize = head.int
        val n = head.int
        val idx = read(14, n * 20)
        repeat(n) {
            val cx = idx.int; val cy = idx.int
            val off = idx.long; val len = idx.int.toLong() and 0xffffffffL
            index[key(cx, cy)] = longArrayOf(off, len)
        }
    }

    private fun key(cx: Int, cy: Int) = (cx.toLong() shl 32) or (cy.toLong() and 0xffffffffL)

    private fun read(off: Long, len: Int): ByteBuffer {
        val b = ByteArray(len)
        synchronized(raf) { raf.seek(off); raf.readFully(b) }
        return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
    }

    fun cellOf(e6: Int): Int = Math.floorDiv(e6, cellSize)

    /** Calles de la celda del punto y sus 8 vecinas. */
    fun waysNear(latE6: Int, lonE6: Int): List<Way> = waysAround(latE6, lonE6, 1)

    /** Calles en un cuadrado de (2r+1)² celdas alrededor del punto. */
    fun waysAround(latE6: Int, lonE6: Int, r: Int): List<Way> {
        val cx = cellOf(lonE6); val cy = cellOf(latE6)
        val out = ArrayList<Way>()
        for (dy in -r..r) for (dx in -r..r) out.addAll(cell(cx + dx, cy + dy))
        return out
    }

    private fun cell(cx: Int, cy: Int): List<Way> {
        val k = key(cx, cy)
        synchronized(cache) { cache[k]?.let { return it } }
        val entry = index[k] ?: return emptyList()
        val b = read(entry[0], entry[1].toInt())
        val n = b.short.toInt() and 0xffff
        val ways = ArrayList<Way>(n)
        repeat(n) {
            val cls = b.get().toInt() and 0xff
            val flags = b.get().toInt() and 0xff
            val lanes = b.get().toInt() and 0xff
            val ms = b.get().toInt() and 0xff
            val name = str(b, Charsets.UTF_8)
            val turn = str(b, Charsets.US_ASCII)
            val np = b.short.toInt() and 0xffff
            val lon = IntArray(np); val lat = IntArray(np)
            lon[0] = b.int; lat[0] = b.int
            for (i in 1 until np) { lon[i] = lon[i - 1] + b.short; lat[i] = lat[i - 1] + b.short }
            ways.add(Way(cls, flags and 1 == 1, lanes, ms, name, turn, lon, lat, flags and 2 == 0))
        }
        synchronized(cache) { cache[k] = ways }
        return ways
    }

    private fun str(b: ByteBuffer, cs: java.nio.charset.Charset): String {
        val len = b.get().toInt() and 0xff
        val bytes = ByteArray(len); b.get(bytes)
        return String(bytes, cs)
    }

    fun close() = raf.close()
}

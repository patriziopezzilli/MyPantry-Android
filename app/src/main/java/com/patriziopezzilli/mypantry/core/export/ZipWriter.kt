package com.patriziopezzilli.mypantry.core.export

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Instant
import java.time.ZoneId
import java.util.zip.CRC32

class ZipWriter(
    dateMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
) {
    private data class Entry(
        val name: ByteArray,
        val crc: Long,
        val size: Int,
        val offset: Int
    )

    private val archive = ByteArrayOutputStream()
    private val entries = mutableListOf<Entry>()
    private val dosTime: Int
    private val dosDate: Int

    init {
        val dt = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDateTime()
        dosTime = (dt.hour shl 11) or (dt.minute shl 5) or (dt.second / 2)
        dosDate = (maxOf(0, dt.year - 1980) shl 9) or (dt.monthValue shl 5) or dt.dayOfMonth
    }

    fun addFile(path: String, data: ByteArray) {
        val name = path.toByteArray(Charsets.UTF_8)
        val crc = CRC32().apply { update(data) }.value
        val offset = archive.size()

        writeUint32(archive, 0x04034B50L)
        writeUint16(archive, 20)
        writeUint16(archive, 0x0800)
        writeUint16(archive, 0)
        writeUint16(archive, dosTime)
        writeUint16(archive, dosDate)
        writeUint32(archive, crc)
        writeUint32(archive, data.size.toLong())
        writeUint32(archive, data.size.toLong())
        writeUint16(archive, name.size)
        writeUint16(archive, 0)
        archive.write(name)
        archive.write(data)
        entries.add(Entry(name, crc, data.size, offset))
    }

    fun finalizeArchive(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(archive.toByteArray())
        val dirOffset = out.size()

        for (entry in entries) {
            writeUint32(out, 0x02014B50L)
            writeUint16(out, 20)
            writeUint16(out, 20)
            writeUint16(out, 0x0800)
            writeUint16(out, 0)
            writeUint16(out, dosTime)
            writeUint16(out, dosDate)
            writeUint32(out, entry.crc)
            writeUint32(out, entry.size.toLong())
            writeUint32(out, entry.size.toLong())
            writeUint16(out, entry.name.size)
            writeUint16(out, 0)
            writeUint16(out, 0)
            writeUint16(out, 0)
            writeUint16(out, 0)
            writeUint32(out, 0L)
            writeUint32(out, entry.offset.toLong())
            out.write(entry.name)
        }

        val dirSize = out.size() - dirOffset
        writeUint32(out, 0x06054B50L)
        writeUint16(out, 0)
        writeUint16(out, 0)
        writeUint16(out, entries.size)
        writeUint16(out, entries.size)
        writeUint32(out, dirSize.toLong())
        writeUint32(out, dirOffset.toLong())
        writeUint16(out, 0)
        return out.toByteArray()
    }

    private fun writeUint16(out: ByteArrayOutputStream, value: Int) {
        val buf = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value.toShort())
        out.write(buf.array())
    }

    private fun writeUint32(out: ByteArrayOutputStream, value: Long) {
        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value.toInt())
        out.write(buf.array())
    }
}

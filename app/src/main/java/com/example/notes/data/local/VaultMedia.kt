package com.example.notes.data.local

import android.content.Context
import android.media.MediaDataSource
import android.media.MediaPlayer
import android.system.Os
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import com.google.crypto.tink.StreamingAead
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import com.google.crypto.tink.streamingaead.StreamingAeadConfig
import com.google.crypto.tink.streamingaead.StreamingAeadKeyTemplates
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.SeekableByteChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Keep the same path so a failed database upgrade cannot orphan a recording.
// Readers understand both formats, including after a note is unlocked.
internal object VaultMedia {
    private lateinit var app: Context
    private val magic = "ScribblyMedia01\n".toByteArray()
    fun init(context: Context) { app = context.applicationContext }

    private val cipher: StreamingAead by lazy {
        StreamingAeadConfig.register()
        val manager = AndroidKeysetManager.Builder()
            .withSharedPref(app, "keyset", "scribbly-media")
            .withKeyTemplate(StreamingAeadKeyTemplates.AES256_GCM_HKDF_1MB)
            .withMasterKeyUri("android-keystore://scribbly.media.v1")
            .build()
        check(manager.isUsingKeystore) { "Device keystore required" }
        manager.keysetHandle.getPrimitive(StreamingAead::class.java)
    }

    private fun encrypted(file: File): Boolean = file.inputStream().use {
        val header = ByteArray(magic.size)
        it.read(header) == header.size && header.contentEquals(magic)
    }

    @Synchronized fun protect(path: String?) {
        if (path == null) return
        val file = File(path).canonicalFile
        if (!file.isFile || file.parentFile?.parentFile != app.filesDir.canonicalFile ||
            file.parentFile?.name !in setOf("images", "audio", "scribbles") || encrypted(file)) return
        val tmp = File.createTempFile(".vault-", ".tmp", file.parentFile)
        try {
            tmp.outputStream().use { out ->
                out.write(magic)
                cipher.newEncryptingStream(out, file.name.toByteArray()).use { stream ->
                    file.inputStream().use { it.copyTo(stream) }
                }
            }
            java.io.RandomAccessFile(tmp, "rw").use { it.fd.sync() }
            // Verify all segments before atomically replacing the original.
            var count = 0L
            stream(tmp, file.name).use { input ->
                val buf = ByteArray(65536)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    count += n
                }
            }
            check(count == file.length())
            Os.rename(tmp.path, file.path)
        } finally { tmp.delete() }
    }

    private fun stream(file: File, name: String) = file.inputStream().let { input ->
        try {
            input.channel.position(magic.size.toLong())
            cipher.newDecryptingStream(input, name.toByteArray())
        } catch (e: Exception) { input.close(); throw e }
    }

    @Composable fun image(path: String): Any? = produceState<Any?>(null, path) {
        value = null
        value = withContext(Dispatchers.IO) {
            val file = File(path)
            try {
                if (encrypted(file)) stream(file, file.name).use { it.readBytes() } else file
            } catch (_: IOException) { null }
        }
    }.value

    fun play(player: MediaPlayer, path: String) {
        val file = File(path)
        if (!encrypted(file)) { player.setDataSource(path); return }
        val input = FileInputStream(file)
        try {
            input.channel.position(magic.size.toLong())
            val source = cipher.newSeekableDecryptingChannel(Payload(input.channel), file.name.toByteArray())
            // Tink chooses the matching key on first read, before MediaPlayer asks for size.
            source.read(ByteBuffer.allocate(1))
            source.position(0)
            player.setDataSource(Audio(source))
        } catch (e: Exception) { input.close(); throw e }
    }

    // Tink seeks to offset zero while selecting the correct key. Hide our format marker.
    private class Payload(private val raw: SeekableByteChannel) : SeekableByteChannel by raw {
        override fun size() = raw.size() - magic.size
        override fun position() = raw.position() - magic.size
        override fun position(newPosition: Long): SeekableByteChannel {
            require(newPosition >= 0)
            raw.position(newPosition + magic.size)
            return this
        }
    }

    private class Audio(private val channel: SeekableByteChannel) : MediaDataSource() {
        @Synchronized override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (size == 0) return 0
            if (position >= channel.size()) return -1
            channel.position(position)
            return channel.read(ByteBuffer.wrap(buffer, offset, size))
        }
        override fun getSize() = channel.size()
        override fun close() = channel.close()
    }
}

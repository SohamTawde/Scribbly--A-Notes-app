package com.example.notes.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The device-bound key protects stored fields. UI authentication is separate. */
internal object VaultFields {
    private const val alias = "scribbly.vault.v1"
    private val key: SecretKey by lazy {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(alias, null) as? SecretKey ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setKeySize(256)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
                generateKey()
            }
    }

    val columns = listOf("title", "content", "audioFilePath", "imageUri", "scribblePath")

    fun seal(field: String, value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(field.toByteArray())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(value.toByteArray()), Base64.NO_WRAP)
    }

    private fun open(field: String, value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        require(bytes.size >= 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(field.toByteArray())
        return cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString()
    }

    fun transform(n: NoteEntity, encrypt: Boolean): NoteEntity {
        if (!n.isLocked) return n
        if (encrypt) {
            listOf(n.audioFilePath, n.imageUri, n.scribblePath).forEach(VaultMedia::protect)
        }
        fun field(name: String, text: String) = if (encrypt) seal(name, text) else open(name, text)
        return n.copy(title = field("title", n.title), content = field("content", n.content),
            audioFilePath = n.audioFilePath?.let { field("audioFilePath", it) },
            imageUri = n.imageUri?.let { field("imageUri", it) },
            scribblePath = n.scribblePath?.let { field("scribblePath", it) })
    }
}

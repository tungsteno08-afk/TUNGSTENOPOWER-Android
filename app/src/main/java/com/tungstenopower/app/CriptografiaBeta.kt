package com.tungstenopower.app

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Implementa el núcleo de cifrado AES-GCM con Android Keystore.
 * Gestiona el formato binario versionado y la autenticación mediante AAD.
 */
internal object CriptografiaBeta {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "TungstenoBetaKey"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_LENGTH_BIT = 128
    private const val GCM_TAG_SIZE_BYTE = TAG_LENGTH_BIT / 8
    private const val MAGIC_NUMBER = 0x544E4750 // TNGP
    private const val VERSION = 1.toByte()
    private const val IV_SIZE_EXPECTED = 12
    private const val HEADER_SIZE_FIXED = 4 + 1 + 4 + 8 + 1 // Magic + Ver + Len + Fecha + IV_Size

    fun obtenerInformacionHardware(): String {
        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!keyStore.containsAlias(KEY_ALIAS)) return "Clave no generada"
            val key = keyStore.getKey(KEY_ALIAS, null) as SecretKey
            val factory = java.security.KeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val keyInfo = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (keyInfo.isInsideSecureHardware) "Hardware (TEE/StrongBox)" else "Software"
        }.getOrDefault("Error al consultar hardware")
    }

    private fun obtenerOGenerarClave(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null)?.let { return it as SecretKey }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun cifrar(datos: ByteArray, aad: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, obtenerOGenerarClave())
        cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(datos)
        val iv = cipher.iv ?: throw IllegalStateException("Cipher no generó IV")
        if (iv.size != IV_SIZE_EXPECTED) throw IllegalStateException("IV generado con tamaño inesperado")

        val buffer = ByteBuffer.allocate(HEADER_SIZE_FIXED + iv.size + ciphertext.size)
        buffer.putInt(MAGIC_NUMBER)
        buffer.put(VERSION)
        buffer.putInt(buffer.capacity())
        buffer.putLong(System.currentTimeMillis())
        buffer.put(iv.size.toByte())
        buffer.put(iv)
        buffer.put(ciphertext)
        return buffer.array()
    }

    fun descifrar(paquete: ByteArray, aad: ByteArray): ByteArray {
        val buffer = ByteBuffer.wrap(paquete)
        
        // 1. Validar tamaño mínimo de encabezado
        if (paquete.size < HEADER_SIZE_FIXED) throw IllegalArgumentException("Paquete truncado (sin encabezado completo)")
        
        // 2. Validar Magic Number
        val magic = buffer.getInt()
        if (magic != MAGIC_NUMBER) throw IllegalArgumentException("Identificador mágico incorrecto")
        
        // 3. Validar Versión
        val version = buffer.get()
        if (version != VERSION) throw IllegalArgumentException("Versión de cifrado no soportada")
        
        // 4. Validar longitud declarada vs real y límites
        val longitudDeclarada = buffer.getInt()
        if (longitudDeclarada != paquete.size) throw IllegalArgumentException("La longitud declarada no coincide con el tamaño real")
        if (longitudDeclarada < HEADER_SIZE_FIXED + IV_SIZE_EXPECTED + GCM_TAG_SIZE_BYTE) {
            throw IllegalArgumentException("Longitud insuficiente para contener IV y Tag GCM")
        }
        if (longitudDeclarada > 1024 * 1024) throw IllegalArgumentException("El paquete supera el límite de 1MB")
        
        // 5. Ignorar fecha (ya leída por posición)
        val fecha = buffer.getLong()
        
        // 6. Validar IV Size estricto
        val ivSize = buffer.get().toInt() and 0xFF
        if (ivSize != IV_SIZE_EXPECTED) throw IllegalArgumentException("Tamaño de IV inválido (se esperaba 12)")
        
        // 7. Verificar que queden bytes para IV + Ciphertext (incluyendo Tag)
        if (buffer.remaining() < IV_SIZE_EXPECTED + GCM_TAG_SIZE_BYTE) {
            throw IllegalArgumentException("Contenido insuficiente para IV y etiqueta GCM")
        }
        
        val iv = ByteArray(IV_SIZE_EXPECTED)
        buffer.get(iv)
        
        val ciphertextConTag = ByteArray(buffer.remaining())
        if (ciphertextConTag.size < GCM_TAG_SIZE_BYTE) {
            throw IllegalArgumentException("Contenido cifrado demasiado corto para contener el Tag GCM")
        }
        buffer.get(ciphertextConTag)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(TAG_LENGTH_BIT, iv)
        cipher.init(Cipher.DECRYPT_MODE, obtenerOGenerarClave(), spec)
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertextConTag)
    }

    fun invalidarClave() {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS)
        }
    }
}

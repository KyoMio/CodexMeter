package com.kmnexus.codexmeter.data.secure

interface PayloadCipher {
    fun encrypt(plaintext: ByteArray): EncryptedPayload

    fun decrypt(ciphertext: ByteArray, nonce: ByteArray): ByteArray
}

class EncryptedPayload(
    val ciphertext: ByteArray,
    val nonce: ByteArray,
)

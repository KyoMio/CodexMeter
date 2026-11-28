package com.kmnexus.codexmeter.data.secure

data class ProviderSessionEnvelope(
    val providerId: String,
    val localAccountId: String,
    val providerAccountId: String?,
    val schemaVersion: Int,
    val payloadCiphertext: ByteArray,
    val payloadNonce: ByteArray,
    val createdAt: String,
    val updatedAt: String,
)

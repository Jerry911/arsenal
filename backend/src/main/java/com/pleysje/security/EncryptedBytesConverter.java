package com.pleysje.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Transparently encrypts a binary column (photos, documents, signatures) with {@link CryptoService}. */
@Converter
public class EncryptedBytesConverter implements AttributeConverter<byte[], byte[]> {

    private final CryptoService crypto;

    /** Created by Hibernate through Spring, so every application context uses its own key. */
    public EncryptedBytesConverter(CryptoService crypto) {
        this.crypto = crypto;
    }

    @Override
    public byte[] convertToDatabaseColumn(byte[] attribute) {
        return crypto.encryptBytes(attribute);
    }

    @Override
    public byte[] convertToEntityAttribute(byte[] dbData) {
        return crypto.decryptBytes(dbData);
    }
}

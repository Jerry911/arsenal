package com.pleysje.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Transparently encrypts a binary column (photos, documents, signatures) with {@link CryptoService}. */
@Converter
public class EncryptedBytesConverter implements AttributeConverter<byte[], byte[]> {

    @Override
    public byte[] convertToDatabaseColumn(byte[] attribute) {
        return CryptoService.instance().encryptBytes(attribute);
    }

    @Override
    public byte[] convertToEntityAttribute(byte[] dbData) {
        return CryptoService.instance().decryptBytes(dbData);
    }
}

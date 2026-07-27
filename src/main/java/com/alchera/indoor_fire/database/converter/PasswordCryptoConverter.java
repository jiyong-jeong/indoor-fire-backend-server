package com.alchera.indoor_fire.database.converter;

import com.alchera.indoor_fire.util.crypto.PasswordCryptoUtil;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Converter
@Component
@Slf4j
public class PasswordCryptoConverter implements AttributeConverter<String, String> {

    private static PasswordCryptoUtil passwordCryptoUtil;

    @Autowired
    public void setPasswordCryptoUtil(PasswordCryptoUtil passwordCryptoUtil) {
        PasswordCryptoConverter.passwordCryptoUtil = passwordCryptoUtil;
    }

    @Override
    public String convertToDatabaseColumn(String plainText) {
        if (passwordCryptoUtil == null) {
            log.warn("PasswordCryptoUtil is not initialized, returning plain text");
            return plainText;
        }
        return passwordCryptoUtil.encrypt(plainText);
    }

    @Override
    public String convertToEntityAttribute(String encryptedText) {
        if (passwordCryptoUtil == null) {
            log.warn("PasswordCryptoUtil is not initialized, returning encrypted text");
            return encryptedText;
        }
        if (encryptedText == null || encryptedText.isEmpty()) {
            return encryptedText;
        }
        try {
            return passwordCryptoUtil.decrypt(encryptedText);
        } catch (Exception e) {
            log.warn("Failed to decrypt password, returning as plain text: {}", e.getMessage());
            return encryptedText;
        }
    }
}
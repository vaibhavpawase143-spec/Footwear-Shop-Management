package com.footwear.saas.modules.backup.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

@Service
public class BackupEncryptionService {

    private static final Logger log = LoggerFactory.getLogger(BackupEncryptionService.class);
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int IV_LENGTH_BYTES = 12;

    @Value("${app.backup.secret-key:DefaultFootwearSaasEnterpriseBackupEncryptionKey2026}")
    private String masterSecretKey;

    private SecretKey deriveKey(String secret) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha256.digest(secret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (Exception e) {
            throw new RuntimeException("Could not derive AES key", e);
        }
    }

    /**
     * Encrypts plaintext bytes using AES-256 GCM with a random 12-byte IV prepended.
     */
    public byte[] encrypt(byte[] plainData) {
        try {
            SecretKey key = deriveKey(masterSecretKey);
            byte[] iv = new byte[IV_LENGTH_BYTES];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, spec);

            byte[] cipherText = cipher.doFinal(plainData);

            // Prepend IV to ciphertext
            byte[] output = new byte[iv.length + cipherText.length];
            System.arraycopy(iv, 0, output, 0, iv.length);
            System.arraycopy(cipherText, 0, output, iv.length, cipherText.length);
            return output;
        } catch (Exception e) {
            log.error("AES-256-GCM encryption failed", e);
            throw new RuntimeException("Encryption error: " + e.getMessage(), e);
        }
    }

    /**
     * Decrypts AES-256 GCM encrypted payload with prepended IV.
     */
    public byte[] decrypt(byte[] encryptedData) {
        try {
            if (encryptedData.length < IV_LENGTH_BYTES) {
                throw new IllegalArgumentException("Encrypted data too short");
            }
            SecretKey key = deriveKey(masterSecretKey);
            byte[] iv = Arrays.copyOfRange(encryptedData, 0, IV_LENGTH_BYTES);
            byte[] cipherText = Arrays.copyOfRange(encryptedData, IV_LENGTH_BYTES, encryptedData.length);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, spec);

            return cipher.doFinal(cipherText);
        } catch (Exception e) {
            log.error("AES-256-GCM decryption failed", e);
            throw new RuntimeException("Decryption error: " + e.getMessage(), e);
        }
    }

    /**
     * Computes SHA-256 hex string for checksum verification.
     */
    public String computeSha256Checksum(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to calculate SHA-256 checksum", e);
        }
    }
}

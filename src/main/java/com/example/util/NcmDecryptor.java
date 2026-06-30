package com.example.util;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.Base64;

/**
 * NCM (NetEase Cloud Music) file decryption utility.
 * Decrypts .ncm files to standard audio formats (MP3/FLAC).
 */
@Component
public class NcmDecryptor {

    private static final byte[] NCM_HEADER = "CTENFDAM".getBytes();
    private static final byte[] CORE_KEY = {
        (byte)0x68, (byte)0x7A, (byte)0x48, (byte)0x52, (byte)0x41, (byte)0x6D, (byte)0x73, (byte)0x6F,
        (byte)0x35, (byte)0x6B, (byte)0x49, (byte)0x6E, (byte)0x62, (byte)0x61, (byte)0x78, (byte)0x68
    };
    private static final byte[] MOD_KEY = {
        (byte)0x23, (byte)0x31, (byte)0x34, (byte)0x6C, (byte)0x6A, (byte)0x6B, (byte)0x5F, (byte)0x21,
        (byte)0x5C, (byte)0x5D, (byte)0x26, (byte)0x30, (byte)0x55, (byte)0x3C, (byte)0x27, (byte)0x28
    };
    private static final byte[] KEY_BOX = {
        (byte)0x4F, (byte)0x47, (byte)0x53, (byte)0x59, (byte)0x5A, (byte)0x4D, (byte)0x4E, (byte)0x4C,
        (byte)0x46, (byte)0x54, (byte)0x48, (byte)0x45, (byte)0x51, (byte)0x43, (byte)0x4B, (byte)0x50
    };

    private SecretKeySpec coreSecretKey;
    private SecretKeySpec modSecretKey;

    @PostConstruct
    public void init() {
        coreSecretKey = new SecretKeySpec(CORE_KEY, "AES");
        modSecretKey = new SecretKeySpec(MOD_KEY, "AES");
    }

    /**
     * Decrypt a .ncm file and return the decrypted audio data.
     */
    public DecryptResult decrypt(byte[] ncmData, String originalFilename) throws Exception {
        ByteArrayInputStream bis = new ByteArrayInputStream(ncmData);
        DataInputStream dis = new DataInputStream(bis);

        // 1. Verify header
        byte[] header = new byte[8];
        dis.readFully(header);
        if (!Arrays.equals(header, NCM_HEADER)) {
            throw new IllegalArgumentException("Invalid NCM file header");
        }

        // 2. Skip 2 bytes (gap)
        dis.skipBytes(2);

        // 3. Read encrypted key length and data
        int keyLength = Integer.reverseBytes(dis.readInt());
        byte[] encryptedKey = new byte[keyLength];
        dis.readFully(encryptedKey);

        // 4. Decrypt key
        byte[] decryptedKey = decryptKey(encryptedKey);

        // 5. Skip 4 bytes (gap after key)
        byte[] keyBox = buildKeyBox(decryptedKey);

        // 6. Read metadata
        int metaFlag = dis.readByte() & 0xFF;
        byte[] metadata = null;
        boolean hasMetadata = (metaFlag == 0x01);
        if (hasMetadata) {
            int metaDataLength = Integer.reverseBytes(dis.readInt());
            byte[] encryptedMeta = new byte[metaDataLength];
            dis.readFully(encryptedMeta);
            metadata = decryptMetadata(encryptedMeta);
            // Skip CRC32 checksum (4 bytes)
            dis.skipBytes(4);
        } else {
            dis.skipBytes(1); // skip flag position
        }

        // 7. Skip image data
        int imageLength = Integer.reverseBytes(dis.readInt());
        byte[] imageData = new byte[imageLength];
        if (imageLength > 0) {
            dis.readFully(imageData);
        }

        // 8. Decrypt audio data
        ByteArrayOutputStream audioOut = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        int index = 0;
        while ((read = dis.read(buffer)) != -1) {
            for (int i = 0; i < read; i++) {
                int j = (index + 1) & 0xFF;
                int k = (keyBox[j] + keyBox[(keyBox[j] + j) & 0xFF]) & 0xFF;
                audioOut.write(buffer[i] ^ keyBox[k]);
                index = j;
            }
        }
        dis.close();

        byte[] audioData = audioOut.toByteArray();
        String format = detectFormat(audioData);

        return new DecryptResult(audioData, format, metadata, imageData);
    }

    private byte[] decryptKey(byte[] encryptedKey) throws Exception {
        // XOR with KEY_BOX first
        for (int i = 0; i < encryptedKey.length; i++) {
            encryptedKey[i] ^= KEY_BOX[i & 0x0F];
        }

        // AES-128-ECB decrypt
        Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, coreSecretKey);
        byte[] decrypted = cipher.doFinal(encryptedKey);

        // Remove padding and take last 17 bytes for the actual key
        int padIndex = 0;
        for (int i = decrypted.length - 1; i >= 0; i--) {
            if (decrypted[i] == (byte) 0x00) {
                padIndex = i;
                break;
            }
        }

        if (padIndex > 0) {
            return Arrays.copyOfRange(decrypted, padIndex - 17, padIndex);
        }
        return decrypted;
    }

    private byte[] buildKeyBox(byte[] key) {
        byte[] box = new byte[256];
        for (int i = 0; i < 256; i++) {
            box[i] = (byte) i;
        }
        int j = 0;
        for (int i = 0; i < 256; i++) {
            j = (j + (box[i] & 0xFF) + (key[i % key.length] & 0xFF)) & 0xFF;
            byte temp = box[i];
            box[i] = box[j];
            box[j] = temp;
        }
        return box;
    }

    private byte[] decryptMetadata(byte[] encryptedMeta) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, modSecretKey);
        byte[] decrypted = cipher.doFinal(encryptedMeta);

        // Remove '163 key' prefix and ':' separator
        String metaStr = new String(decrypted, "GBK");
        if (metaStr.startsWith("music:")) {
            metaStr = metaStr.substring(6);
            // Try to parse JSON
            int jsonStart = metaStr.indexOf('{');
            int jsonEnd = metaStr.lastIndexOf('}');
            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                return metaStr.substring(jsonStart, jsonEnd + 1).getBytes("GBK");
            }
        }
        return decrypted;
    }

    private String detectFormat(byte[] audioData) {
        if (audioData.length > 3 &&
            audioData[0] == 'f' && audioData[1] == 'L' && audioData[2] == 'a' && audioData[3] == 'C') {
            return "flac";
        }
        if (audioData.length > 2 &&
            audioData[0] == (byte)0xFF && (audioData[1] & 0xE0) == 0xE0) {
            return "mp3";
        }
        // Default based on header detection
        if (audioData.length > 4) {
            String header = new String(Arrays.copyOfRange(audioData, 0, 4));
            switch (header) {
                case "RIFF": return "wav";
                case "OggS": return "ogg";
                case "fLaC": return "flac";
            }
        }
        return "mp3";
    }

    public static class DecryptResult {
        private final byte[] audioData;
        private final String format;
        private final byte[] metadata;
        private final byte[] coverImage;

        public DecryptResult(byte[] audioData, String format, byte[] metadata, byte[] coverImage) {
            this.audioData = audioData;
            this.format = format;
            this.metadata = metadata;
            this.coverImage = coverImage;
        }

        public byte[] getAudioData() { return audioData; }
        public String getFormat() { return format; }
        public byte[] getMetadata() { return metadata; }
        public byte[] getCoverImage() { return coverImage; }
        public String getMetadataString() {
            if (metadata != null) {
                return new String(metadata, java.nio.charset.StandardCharsets.UTF_8);
            }
            return null;
        }
    }
}

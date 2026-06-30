package com.example.service;

import com.example.util.NcmDecryptor;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NcmConvertService {

    private static final Logger log = LoggerFactory.getLogger(NcmConvertService.class);
    private final NcmDecryptor ncmDecryptor;

    @Value("${app.upload.dir:uploads/ncm}")
    private String uploadDir;

    @Value("${app.convert.dir:uploads/converted}")
    private String convertDir;

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(Path.of(uploadDir));
            Files.createDirectories(Path.of(convertDir));
        } catch (IOException e) {
            log.error("Failed to create upload directories", e);
        }
    }

    /**
     * Convert a single .ncm file.
     */
    public ConvertResult convertSingle(MultipartFile file) throws Exception {
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase().endsWith(".ncm")) {
            throw new IllegalArgumentException("File must be .ncm format");
        }

        // Decrypt
        NcmDecryptor.DecryptResult result = ncmDecryptor.decrypt(file.getBytes(), originalName);

        // Generate output filename
        String baseName = originalName.replaceAll("(?i)\\.ncm$", "");
        String outputName = baseName + "." + result.getFormat();
        String uuid = UUID.randomUUID().toString().substring(0, 8);
        String safeName = uuid + "_" + sanitizeFilename(outputName);

        // Save decrypted file
        Path outputPath = Path.of(convertDir, safeName);
        Files.write(outputPath, result.getAudioData());

        // Save cover image if exists
        String coverPath = null;
        if (result.getCoverImage() != null && result.getCoverImage().length > 0) {
            String coverName = uuid + "_cover.jpg";
            Path coverOutputPath = Path.of(convertDir, coverName);
            Files.write(coverOutputPath, result.getCoverImage());
            coverPath = "/api/convert/file/" + coverName;
        }

        // Parse metadata
        String metadataJson = result.getMetadataString();

        return new ConvertResult(
                safeName,
                outputPath.toString(),
                result.getFormat(),
                result.getAudioData().length,
                originalName,
                metadataJson,
                coverPath
        );
    }

    /**
     * Convert multiple .ncm files (batch).
     */
    public List<ConvertResult> convertBatch(List<MultipartFile> files) throws Exception {
        List<ConvertResult> results = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                results.add(convertSingle(file));
            } catch (Exception e) {
                log.error("Failed to convert file: {}", file.getOriginalFilename(), e);
                results.add(new ConvertResult(
                        file.getOriginalFilename(),
                        null,
                        null,
                        0,
                        file.getOriginalFilename(),
                        "Error: " + e.getMessage(),
                        null
                ));
            }
        }
        return results;
    }

    /**
     * Get converted file as bytes.
     */
    public byte[] getConvertedFile(String filename) throws IOException {
        Path path = Path.of(convertDir, filename);
        return Files.readAllBytes(path);
    }

    private String sanitizeFilename(String name) {
        return name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    public record ConvertResult(
            String filename,
            String filePath,
            String format,
            long size,
            String originalName,
            String metadata,
            String coverPath
    ) {}
}

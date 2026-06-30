package com.example.controller;

import com.example.dto.ApiResponse;
import com.example.service.NcmConvertService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@RestController
@RequestMapping("/api/convert")
@RequiredArgsConstructor
public class ConvertController {

    private final NcmConvertService convertService;

    @PostMapping("/single")
    public ResponseEntity<?> convertSingle(@RequestParam("file") MultipartFile file) {
        try {
            NcmConvertService.ConvertResult result = convertService.convertSingle(file);
            return ResponseEntity.ok(ApiResponse.success("Conversion successful", result));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(ApiResponse.error(500, "Conversion failed: " + e.getMessage()));
        }
    }

    @PostMapping("/batch")
    public ResponseEntity<?> convertBatch(@RequestParam("files") List<MultipartFile> files) {
        try {
            List<NcmConvertService.ConvertResult> results = convertService.convertBatch(files);
            long successCount = results.stream().filter(r -> r.filePath() != null).count();
            return ResponseEntity.ok(ApiResponse.success(
                    String.format("Batch conversion complete: %d/%d successful", successCount, results.size()),
                    results
            ));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(ApiResponse.error(500, e.getMessage()));
        }
    }

    @GetMapping("/file/{filename}")
    public ResponseEntity<Resource> getConvertedFile(@PathVariable String filename) {
        try {
            byte[] data = convertService.getConvertedFile(filename);
            Path path = Path.of("uploads", "converted", filename);
            Resource resource = new FileSystemResource(path.toFile());

            String contentType = Files.probeContentType(path);
            if (contentType == null) contentType = "application/octet-stream";

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "inline; filename=\"" + filename + "\"")
                    .body(resource);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }
}

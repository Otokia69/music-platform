package com.example.controller;

import com.example.dto.ApiResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.util.Map;

@RestController
@RequestMapping("/api/i18n")
public class I18nController {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @GetMapping("/{lang}")
    public ResponseEntity<?> getTranslation(@PathVariable String lang) {
        try {
            String path = "i18n/" + lang + ".json";
            InputStream is = new ClassPathResource(path).getInputStream();
            Map<String, Object> translations = objectMapper.readValue(is, new TypeReference<>() {});
            return ResponseEntity.ok(ApiResponse.success(translations));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(404, "Language not found: " + lang));
        }
    }
}

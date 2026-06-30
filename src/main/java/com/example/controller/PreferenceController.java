package com.example.controller;

import com.example.dto.ApiResponse;
import com.example.model.UserPreference;
import com.example.service.PreferenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/preferences")
@RequiredArgsConstructor
public class PreferenceController {

    private final PreferenceService preferenceService;

    @GetMapping
    public ResponseEntity<?> getPreferences(@RequestAttribute("userId") Long userId) {
        return preferenceService.getPreferences(userId)
                .map(pref -> ResponseEntity.ok(ApiResponse.success(pref)))
                .orElse(ResponseEntity.ok(ApiResponse.success("No preferences set", null)));
    }

    @PostMapping
    public ResponseEntity<?> savePreferences(
            @RequestAttribute("userId") Long userId,
            @RequestBody Map<String, Set<String>> body) {
        Set<String> genres = body.get("genres");
        Set<String> artists = body.get("artists");
        Set<String> scenes = body.get("scenes");

        UserPreference saved = preferenceService.savePreferences(userId, genres, artists, scenes);
        return ResponseEntity.ok(ApiResponse.success("Preferences saved", saved));
    }

    @GetMapping("/status")
    public ResponseEntity<?> hasPreferences(@RequestAttribute("userId") Long userId) {
        boolean has = preferenceService.hasPreferences(userId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("hasPreferences", has)));
    }
}

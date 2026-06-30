package com.example.controller;

import com.example.dto.ApiResponse;
import com.example.model.Song;
import com.example.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @GetMapping
    public ResponseEntity<?> getRecommendations(
            @RequestAttribute("userId") Long userId,
            @RequestParam(defaultValue = "20") int limit) {
        List<Song> recommendations = recommendationService.getRecommendations(userId, limit);
        return ResponseEntity.ok(ApiResponse.success(recommendations));
    }

    @GetMapping("/categorized")
    public ResponseEntity<?> getCategorizedRecommendations(
            @RequestAttribute("userId") Long userId) {
        Map<String, List<Song>> categorized = recommendationService.getCategorizedRecommendations(userId);
        return ResponseEntity.ok(ApiResponse.success(categorized));
    }

    @GetMapping("/similar/{songId}")
    public ResponseEntity<?> getSimilarSongs(
            @PathVariable Long songId,
            @RequestParam(defaultValue = "10") int limit) {
        List<Song> similar = recommendationService.getSimilarSongs(songId, limit);
        return ResponseEntity.ok(ApiResponse.success(similar));
    }

    @PostMapping("/listen/{songId}")
    public ResponseEntity<?> recordListening(
            @RequestAttribute("userId") Long userId,
            @PathVariable Long songId) {
        recommendationService.recordListening(userId, songId);
        return ResponseEntity.ok(ApiResponse.success("Listening recorded"));
    }
}

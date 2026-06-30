package com.example.controller;

import com.example.dto.ApiResponse;
import com.example.model.Song;
import com.example.model.SongFeedback;
import com.example.service.FeedbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @PostMapping("/{songId}/{action}")
    public ResponseEntity<?> recordFeedback(
            @RequestAttribute("userId") Long userId,
            @PathVariable Long songId,
            @PathVariable String action) {
        try {
            SongFeedback feedback = feedbackService.recordFeedback(userId, songId, action);
            return ResponseEntity.ok(ApiResponse.success("Feedback recorded", feedback));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, e.getMessage()));
        }
    }

    @GetMapping("/liked")
    public ResponseEntity<?> getLikedSongs(@RequestAttribute("userId") Long userId) {
        List<Song> liked = feedbackService.getLikedSongs(userId);
        return ResponseEntity.ok(ApiResponse.success(liked));
    }

    @GetMapping("/status/{songId}")
    public ResponseEntity<?> getFeedbackStatus(
            @RequestAttribute("userId") Long userId,
            @PathVariable Long songId) {
        String status = feedbackService.getUserFeedback(userId, songId);
        Map<String, Object> stats = feedbackService.getFeedbackStats(songId);
        stats.put("userAction", status);
        return ResponseEntity.ok(ApiResponse.success(stats));
    }
}

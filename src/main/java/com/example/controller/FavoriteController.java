package com.example.controller;

import com.example.dto.ApiResponse;
import com.example.model.Song;
import com.example.service.FavoriteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/favorites")
@RequiredArgsConstructor
public class FavoriteController {

    private final FavoriteService favoriteService;

    /** Add a song to favorites. */
    @PostMapping("/{songId}")
    public ResponseEntity<?> addFavorite(
            @RequestAttribute("userId") Long userId,
            @PathVariable Long songId) {
        try {
            var favorite = favoriteService.addFavorite(userId, songId);
            return ResponseEntity.ok(ApiResponse.success("Added to favorites", favorite));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(400, e.getMessage()));
        }
    }

    /** Remove a song from favorites. */
    @DeleteMapping("/{songId}")
    public ResponseEntity<?> removeFavorite(
            @RequestAttribute("userId") Long userId,
            @PathVariable Long songId) {
        boolean removed = favoriteService.removeFavorite(userId, songId);
        if (removed) {
            return ResponseEntity.ok(ApiResponse.success("Removed from favorites"));
        } else {
            return ResponseEntity.ok(ApiResponse.success("Not in favorites", null));
        }
    }

    /** Get all favorited songs for the current user. */
    @GetMapping
    public ResponseEntity<?> getFavorites(@RequestAttribute("userId") Long userId) {
        List<Song> songs = favoriteService.getFavoriteSongs(userId);
        return ResponseEntity.ok(ApiResponse.success(songs));
    }

    /** Check if a specific song is favorited. */
    @GetMapping("/check/{songId}")
    public ResponseEntity<?> checkFavorite(
            @RequestAttribute("userId") Long userId,
            @PathVariable Long songId) {
        boolean favorited = favoriteService.isFavorited(userId, songId);
        return ResponseEntity.ok(ApiResponse.success(Map.of("favorited", favorited)));
    }

    /** Get favorited song IDs for batch checking. */
    @GetMapping("/ids")
    public ResponseEntity<?> getFavoritedIds(@RequestAttribute("userId") Long userId) {
        List<Long> ids = favoriteService.getFavoritedSongIds(userId);
        return ResponseEntity.ok(ApiResponse.success(ids));
    }
}

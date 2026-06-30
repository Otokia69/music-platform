package com.example.controller;

import com.example.dto.ApiResponse;
import com.example.model.Playlist;
import com.example.service.PlaylistService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/playlists")
@RequiredArgsConstructor
public class PlaylistController {

    private final PlaylistService playlistService;

    @GetMapping
    public ResponseEntity<?> getUserPlaylists(@RequestAttribute("userId") Long userId) {
        return ResponseEntity.ok(ApiResponse.success(playlistService.getUserPlaylists(userId)));
    }

    @GetMapping("/public")
    public ResponseEntity<?> getPublicPlaylists() {
        return ResponseEntity.ok(ApiResponse.success(playlistService.getPublicPlaylists()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getPlaylist(@PathVariable Long id) {
        try {
            Playlist playlist = playlistService.getPlaylistById(id);
            return ResponseEntity.ok(ApiResponse.success(playlist));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(404, e.getMessage()));
        }
    }

    @PostMapping
    public ResponseEntity<?> createPlaylist(
            @RequestAttribute("userId") Long userId,
            @RequestBody Map<String, String> body) {
        String name = body.get("name");
        String description = body.get("description");
        Boolean isPublic = body.containsKey("public") ? Boolean.parseBoolean(body.get("public")) : true;
        Playlist playlist = playlistService.createPlaylist(userId, name, description, isPublic);
        return ResponseEntity.ok(ApiResponse.success("Playlist created", playlist));
    }

    @PostMapping("/{playlistId}/songs/{songId}")
    public ResponseEntity<?> addSongToPlaylist(
            @PathVariable Long playlistId,
            @PathVariable Long songId) {
        Playlist playlist = playlistService.addSongToPlaylist(playlistId, songId);
        return ResponseEntity.ok(ApiResponse.success("Song added", playlist));
    }

    @DeleteMapping("/{playlistId}/songs/{songId}")
    public ResponseEntity<?> removeSongFromPlaylist(
            @PathVariable Long playlistId,
            @PathVariable Long songId) {
        Playlist playlist = playlistService.removeSongFromPlaylist(playlistId, songId);
        return ResponseEntity.ok(ApiResponse.success("Song removed", playlist));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletePlaylist(@PathVariable Long id) {
        playlistService.deletePlaylist(id);
        return ResponseEntity.ok(ApiResponse.success("Playlist deleted"));
    }
}

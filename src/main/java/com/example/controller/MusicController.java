package com.example.controller;

import com.example.dto.ApiResponse;
import com.example.model.Song;
import com.example.service.MusicService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/songs")
@RequiredArgsConstructor
public class MusicController {

    private final MusicService musicService;

    @GetMapping
    public ResponseEntity<?> getAllSongs() {
        List<Song> songs = musicService.getAllSongs();
        return ResponseEntity.ok(ApiResponse.success(songs));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getSong(@PathVariable Long id) {
        try {
            Song song = musicService.getSongById(id);
            return ResponseEntity.ok(ApiResponse.success(song));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(404, e.getMessage()));
        }
    }

    @GetMapping("/search")
    public ResponseEntity<?> searchSongs(@RequestParam String q) {
        List<Song> results = musicService.searchByTitle(q);
        results.addAll(musicService.searchByArtist(q));
        return ResponseEntity.ok(ApiResponse.success(results.stream().distinct().toList()));
    }

    @GetMapping("/genre/{genre}")
    public ResponseEntity<?> getByGenre(@PathVariable String genre) {
        return ResponseEntity.ok(ApiResponse.success(musicService.getSongsByGenre(genre)));
    }

    @GetMapping("/top")
    public ResponseEntity<?> getTopSongs() {
        return ResponseEntity.ok(ApiResponse.success(musicService.getTopSongs()));
    }

    @GetMapping("/genres")
    public ResponseEntity<?> getAllGenres() {
        return ResponseEntity.ok(ApiResponse.success(musicService.getAllGenres()));
    }

    @PostMapping
    public ResponseEntity<?> addSong(@RequestBody Song song) {
        return ResponseEntity.ok(ApiResponse.success(musicService.addSong(song)));
    }

    @PostMapping("/{id}/like")
    public ResponseEntity<?> likeSong(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(musicService.likeSong(id)));
    }
}

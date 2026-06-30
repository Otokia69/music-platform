package com.example.service;

import com.example.model.Favorite;
import com.example.model.Song;
import com.example.repository.FavoriteRepository;
import com.example.repository.SongRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final SongRepository songRepository;

    /**
     * Add a song to user's favorites. Handles dedup — if already favorited, does nothing.
     */
    @Transactional
    public Favorite addFavorite(Long userId, Long songId) {
        // 1. Song validation
        if (!songRepository.existsById(songId)) {
            throw new IllegalArgumentException("Song not found with id: " + songId);
        }

        // 2. Dup check
        if (favoriteRepository.existsByUserIdAndSongId(userId, songId)) {
            // Already favorited — return existing
            return favoriteRepository.findByUserIdAndSongId(userId, songId).orElse(null);
        }

        // 3. Save
        Favorite favorite = Favorite.builder()
                .userId(userId)
                .songId(songId)
                .build();
        return favoriteRepository.save(favorite);
    }

    /**
     * Remove a song from user's favorites.
     */
    @Transactional
    public boolean removeFavorite(Long userId, Long songId) {
        if (!favoriteRepository.existsByUserIdAndSongId(userId, songId)) {
            return false;
        }
        favoriteRepository.deleteByUserIdAndSongId(userId, songId);
        return true;
    }

    /**
     * Get all favorited songs for a user (full Song objects).
     */
    public List<Song> getFavoriteSongs(Long userId) {
        return favoriteRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(fav -> songRepository.findById(fav.getSongId()).orElse(null))
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * Check if a specific song is favorited by the user.
     */
    public boolean isFavorited(Long userId, Long songId) {
        return favoriteRepository.existsByUserIdAndSongId(userId, songId);
    }

    /**
     * Get count of user's favorites.
     */
    public long getFavoriteCount(Long userId) {
        return favoriteRepository.countByUserId(userId);
    }

    /**
     * Batch check which songs are favorited.
     */
    public List<Long> getFavoritedSongIds(Long userId) {
        return favoriteRepository.findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(Favorite::getSongId)
                .collect(Collectors.toList());
    }
}

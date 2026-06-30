package com.example.service;

import com.example.model.*;
import com.example.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private final ListeningHistoryRepository historyRepository;
    private final SongRepository songRepository;
    private final UserService userService;
    private final PreferenceService preferenceService;
    private final FeedbackService feedbackService;
    private final FavoriteService favoriteService;

    /**
     * Record a listening event for a user.
     */
    public void recordListening(Long userId, Long songId) {
        User user = userService.getUserById(userId);
        Song song = songRepository.findById(songId)
                .orElseThrow(() -> new RuntimeException("Song not found"));

        Optional<ListeningHistory> existing = historyRepository.findByUserAndSong(user, song);
        if (existing.isPresent()) {
            ListeningHistory history = existing.get();
            history.setPlayCount(history.getPlayCount() + 1);
            history.setLastPlayedAt(LocalDateTime.now());
            historyRepository.save(history);
        } else {
            ListeningHistory history = ListeningHistory.builder()
                    .user(user)
                    .song(song)
                    .playCount(1)
                    .build();
            historyRepository.save(history);
        }

        song.setPlayCount(song.getPlayCount() + 1);
        songRepository.save(song);
    }

    /**
     * Get personalized recommendations using multi-factor scoring.
     * Uses song IDs as map keys to avoid JPA entity identity issues.
     */
    public List<Song> getRecommendations(Long userId, int limit) {
        User user = userService.getUserById(userId);
        List<ListeningHistory> history = historyRepository.findByUserOrderByLastPlayedAtDesc(user);
        Set<Long> listenedSongIds = history.stream()
                .map(h -> h.getSong().getId())
                .collect(Collectors.toSet());

        Set<Long> dislikedIds = new HashSet<>(feedbackService.getDislikedSongIds(userId));

        // Use song ID as map key to avoid JPA entity identity issues with HashMap
        Map<Long, Double> scoredSongIds = new HashMap<>();
        Map<Long, Song> songCache = new HashMap<>();

        // Helper to add score to a song
        java.util.function.BiConsumer<Song, Double> addScore = (song, score) -> {
            if (!listenedSongIds.contains(song.getId()) && !dislikedIds.contains(song.getId())) {
                scoredSongIds.merge(song.getId(), score, Double::sum);
                songCache.putIfAbsent(song.getId(), song);
            }
        };

        // === FACTOR 1: Listening History (weight up to 3.0) ===
        List<String> genreFromHistory = historyRepository.findPreferredGenresByUser(user);
        List<String> artistFromHistory = historyRepository.findPreferredArtistsByUser(user);

        if (!genreFromHistory.isEmpty()) {
            for (int i = 0; i < Math.min(genreFromHistory.size(), 3); i++) {
                double weight = 3.0 - i * 0.5;
                List<Song> gs = songRepository.findByGenre(genreFromHistory.get(i));
                for (Song s : gs) {
                    addScore.accept(s, weight);
                }
            }
        }

        if (!artistFromHistory.isEmpty()) {
            for (int i = 0; i < Math.min(artistFromHistory.size(), 2); i++) {
                double weight = 3.5 - i * 0.5;
                List<Song> as = songRepository.findByArtistContainingIgnoreCase(artistFromHistory.get(i));
                for (Song s : as) {
                    addScore.accept(s, weight);
                }
            }
        }

        // === FACTOR 2: User Preferences (weight 2.5) ===
        Set<String> prefGenres = preferenceService.getPreferredGenres(userId);
        Set<String> prefArtists = preferenceService.getFavoriteArtists(userId);

        if (!prefGenres.isEmpty()) {
            for (String genre : prefGenres) {
                List<Song> gs = songRepository.findByGenre(genre);
                for (Song s : gs) {
                    addScore.accept(s, 2.5);
                }
            }
        }

        if (!prefArtists.isEmpty()) {
            for (String artist : prefArtists) {
                List<Song> as = songRepository.findByArtistContainingIgnoreCase(artist);
                for (Song s : as) {
                    addScore.accept(s, 3.0);
                }
            }
        }

        // === FACTOR 3: Feedback likes — similar genre (weight 1.5) ===
        List<Song> likedSongs = feedbackService.getLikedSongs(userId);
        for (Song liked : likedSongs) {
            if (liked.getGenre() != null) {
                List<Song> similarGenre = songRepository.findByGenre(liked.getGenre());
                for (Song s : similarGenre) {
                    if (!s.getId().equals(liked.getId())) {
                        addScore.accept(s, 1.5);
                    }
                }
            }
        }

        // === FACTOR 4: Favorited songs — similar genre/artist (weight 2.0) ===
        List<Song> favoritedSongs = favoriteService.getFavoriteSongs(userId);
        for (Song fav : favoritedSongs) {
            if (fav.getGenre() != null) {
                List<Song> similarGenre = songRepository.findByGenre(fav.getGenre());
                for (Song s : similarGenre) {
                    if (!s.getId().equals(fav.getId())) {
                        addScore.accept(s, 2.0);
                    }
                }
            }
            if (fav.getArtist() != null) {
                List<Song> sameArtist = songRepository.findByArtistContainingIgnoreCase(fav.getArtist());
                for (Song s : sameArtist) {
                    if (!s.getId().equals(fav.getId())) {
                        addScore.accept(s, 2.5);
                    }
                }
            }
        }

        // === FACTOR 5: Discovery — top songs (weight 0.5) ===
        List<Song> topSongs = songRepository.findTopByPlayCount();
        for (Song s : topSongs) {
            if (!listenedSongIds.contains(s.getId()) && !dislikedIds.contains(s.getId()) && !scoredSongIds.containsKey(s.getId())) {
                scoredSongIds.put(s.getId(), 0.5);
                songCache.putIfAbsent(s.getId(), s);
            }
        }

        // === FALLBACK: Always return top songs if still empty ===
        if (scoredSongIds.isEmpty()) {
            return topSongs.stream()
                    .filter(s -> !dislikedIds.contains(s.getId()))
                    .limit(limit)
                    .collect(Collectors.toList());
        }

        // Sort by score descending and return
        return scoredSongIds.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(limit)
                .map(e -> songCache.get(e.getKey()))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * Get categorized recommendations: group results by genre/mood.
     */
    public Map<String, List<Song>> getCategorizedRecommendations(Long userId) {
        List<Song> allRecs = getRecommendations(userId, 50);
        Map<String, List<Song>> categorized = new LinkedHashMap<>();

        for (Song song : allRecs) {
            String category = song.getGenre() != null ? song.getGenre() : "Other";
            categorized.computeIfAbsent(category, k -> new ArrayList<>()).add(song);
        }

        // Sort categories by size
        return categorized.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }

    public List<Song> getSimilarSongs(Long songId, int limit) {
        Song song = songRepository.findById(songId)
                .orElseThrow(() -> new RuntimeException("Song not found"));

        Set<Long> exclude = new HashSet<>();
        exclude.add(songId);

        Map<Long, Double> scoredSongIds = new HashMap<>();
        Map<Long, Song> songCache = new HashMap<>();

        java.util.function.BiConsumer<Song, Double> addScore = (s, score) -> {
            if (!exclude.contains(s.getId())) {
                scoredSongIds.merge(s.getId(), score, Double::sum);
                songCache.putIfAbsent(s.getId(), s);
            }
        };

        if (song.getGenre() != null) {
            List<Song> sameGenre = songRepository.findByGenre(song.getGenre());
            for (Song s : sameGenre) {
                addScore.accept(s, 2.0);
            }
        }

        if (song.getArtist() != null) {
            List<Song> sameArtist = songRepository.findByArtistContainingIgnoreCase(song.getArtist());
            for (Song s : sameArtist) {
                addScore.accept(s, 3.0);
            }
        }

        return scoredSongIds.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(limit)
                .map(e -> songCache.get(e.getKey()))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    public List<ListeningHistory> getListeningHistory(Long userId) {
        User user = userService.getUserById(userId);
        return historyRepository.findByUserOrderByLastPlayedAtDesc(user);
    }
}

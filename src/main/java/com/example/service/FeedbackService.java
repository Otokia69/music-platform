package com.example.service;

import com.example.model.SongFeedback;
import com.example.model.Song;
import com.example.repository.SongFeedbackRepository;
import com.example.repository.SongRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FeedbackService {

    private final SongFeedbackRepository feedbackRepository;
    private final SongRepository songRepository;

    public SongFeedback recordFeedback(Long userId, Long songId, String action) {
        if (!action.equals("like") && !action.equals("dislike")) {
            throw new IllegalArgumentException("Action must be 'like' or 'dislike'");
        }

        // Check if feedback already exists, upsert
        Optional<SongFeedback> existing = feedbackRepository.findByUserIdAndSongId(userId, songId);
        if (existing.isPresent()) {
            SongFeedback fb = existing.get();
            fb.setAction(action);
            return feedbackRepository.save(fb);
        }

        SongFeedback feedback = SongFeedback.builder()
                .userId(userId)
                .songId(songId)
                .action(action)
                .build();
        SongFeedback saved = feedbackRepository.save(feedback);

        // Update song like count
        if (action.equals("like")) {
            songRepository.findById(songId).ifPresent(song -> {
                song.setLikeCount(song.getLikeCount() + 1);
                songRepository.save(song);
            });
        }

        return saved;
    }

    public List<Song> getLikedSongs(Long userId) {
        List<SongFeedback> liked = feedbackRepository.findByUserIdAndAction(userId, "like");
        return liked.stream()
                .map(fb -> songRepository.findById(fb.getSongId()).orElse(null))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    public List<Long> getDislikedSongIds(Long userId) {
        return feedbackRepository.findByUserIdAndAction(userId, "dislike")
                .stream()
                .map(SongFeedback::getSongId)
                .collect(Collectors.toList());
    }

    public Map<String, Object> getFeedbackStats(Long songId) {
        long likes = feedbackRepository.countBySongIdAndAction(songId, "like");
        long dislikes = feedbackRepository.countBySongIdAndAction(songId, "dislike");
        Map<String, Object> stats = new HashMap<>();
        stats.put("likes", likes);
        stats.put("dislikes", dislikes);
        return stats;
    }

    /**
     * Get user feedback status for a specific song.
     */
    public String getUserFeedback(Long userId, Long songId) {
        return feedbackRepository.findByUserIdAndSongId(userId, songId)
                .map(SongFeedback::getAction)
                .orElse(null);
    }
}

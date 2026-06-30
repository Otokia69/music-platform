package com.example.repository;

import com.example.model.SongFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SongFeedbackRepository extends JpaRepository<SongFeedback, Long> {
    List<SongFeedback> findByUserId(Long userId);
    Optional<SongFeedback> findByUserIdAndSongId(Long userId, Long songId);
    long countBySongIdAndAction(Long songId, String action);
    List<SongFeedback> findByUserIdAndAction(Long userId, String action);
}

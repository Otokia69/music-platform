package com.example.repository;

import com.example.model.ListeningHistory;
import com.example.model.Song;
import com.example.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ListeningHistoryRepository extends JpaRepository<ListeningHistory, Long> {
    List<ListeningHistory> findByUserOrderByLastPlayedAtDesc(User user);

    Optional<ListeningHistory> findByUserAndSong(User user, Song song);

    @Query("SELECT lh.song FROM ListeningHistory lh WHERE lh.user = ?1 GROUP BY lh.song ORDER BY SUM(lh.playCount) DESC")
    List<Song> findMostPlayedSongsByUser(User user);

    @Query("SELECT lh.song.genre FROM ListeningHistory lh WHERE lh.user = ?1 GROUP BY lh.song.genre ORDER BY SUM(lh.playCount) DESC")
    List<String> findPreferredGenresByUser(User user);

    @Query("SELECT lh.song.artist FROM ListeningHistory lh WHERE lh.user = ?1 GROUP BY lh.song.artist ORDER BY SUM(lh.playCount) DESC")
    List<String> findPreferredArtistsByUser(User user);
}

package com.example.repository;

import com.example.model.Playlist;
import com.example.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PlaylistRepository extends JpaRepository<Playlist, Long> {
    List<Playlist> findByUser(User user);
    List<Playlist> findByIsPublicTrue();
    List<Playlist> findByUserId(Long userId);
    long countByUserId(Long userId);
}

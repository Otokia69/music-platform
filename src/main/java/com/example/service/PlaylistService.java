package com.example.service;

import com.example.model.Playlist;
import com.example.model.Song;
import com.example.model.User;
import com.example.repository.PlaylistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class PlaylistService {

    private final PlaylistRepository playlistRepository;
    private final UserService userService;
    private final MusicService musicService;

    public Playlist createPlaylist(Long userId, String name, String description, Boolean isPublic) {
        User user = userService.getUserById(userId);
        Playlist playlist = Playlist.builder()
                .name(name)
                .description(description)
                .user(user)
                .isPublic(isPublic != null ? isPublic : true)
                .songs(new LinkedHashSet<>())
                .build();
        return playlistRepository.save(playlist);
    }

    public Playlist getPlaylistById(Long playlistId) {
        return playlistRepository.findById(playlistId)
                .orElseThrow(() -> new RuntimeException("Playlist not found"));
    }

    public List<Playlist> getUserPlaylists(Long userId) {
        User user = userService.getUserById(userId);
        return playlistRepository.findByUser(user);
    }

    public List<Playlist> getPublicPlaylists() {
        return playlistRepository.findByIsPublicTrue();
    }

    public Playlist addSongToPlaylist(Long playlistId, Long songId) {
        Playlist playlist = getPlaylistById(playlistId);
        Song song = musicService.getSongById(songId);
        playlist.getSongs().add(song);
        return playlistRepository.save(playlist);
    }

    public Playlist removeSongFromPlaylist(Long playlistId, Long songId) {
        Playlist playlist = getPlaylistById(playlistId);
        Song song = musicService.getSongById(songId);
        playlist.getSongs().remove(song);
        return playlistRepository.save(playlist);
    }

    public void deletePlaylist(Long playlistId) {
        playlistRepository.deleteById(playlistId);
    }

    public Playlist updatePlaylist(Long playlistId, String name, String description) {
        Playlist playlist = getPlaylistById(playlistId);
        if (name != null) playlist.setName(name);
        if (description != null) playlist.setDescription(description);
        return playlistRepository.save(playlist);
    }
}

package com.example.service;

import com.example.model.UserPreference;
import com.example.repository.UserPreferenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class PreferenceService {

    private final UserPreferenceRepository preferenceRepository;

    public UserPreference savePreferences(Long userId, Set<String> genres, Set<String> artists, Set<String> scenes) {
        UserPreference pref = preferenceRepository.findByUserId(userId)
                .orElse(UserPreference.builder()
                        .userId(userId)
                        .preferredGenres(new HashSet<>())
                        .favoriteArtists(new HashSet<>())
                        .listeningScenes(new HashSet<>())
                        .build());

        if (genres != null) pref.setPreferredGenres(genres);
        if (artists != null) pref.setFavoriteArtists(artists);
        if (scenes != null) pref.setListeningScenes(scenes);

        return preferenceRepository.save(pref);
    }

    public Optional<UserPreference> getPreferences(Long userId) {
        return preferenceRepository.findByUserId(userId);
    }

    public boolean hasPreferences(Long userId) {
        return preferenceRepository.existsByUserId(userId);
    }

    public Set<String> getPreferredGenres(Long userId) {
        return preferenceRepository.findByUserId(userId)
                .map(UserPreference::getPreferredGenres)
                .orElse(new HashSet<>());
    }

    public Set<String> getFavoriteArtists(Long userId) {
        return preferenceRepository.findByUserId(userId)
                .map(UserPreference::getFavoriteArtists)
                .orElse(new HashSet<>());
    }
}

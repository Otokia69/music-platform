package com.example.config;

import com.example.service.MusicService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class DataInitializer {

    private final MusicService musicService;

    @PostConstruct
    public void init() {
        musicService.addSampleSongs();
    }
}

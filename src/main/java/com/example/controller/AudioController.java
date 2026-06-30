package com.example.controller;

import com.example.model.Song;
import com.example.service.MusicService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.sound.sampled.*;
import java.io.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serves placeholder audio for demo songs.
 * Generates a simple melodic tone based on song metadata.
 * In production, replace with real audio file streaming.
 */
@RestController
@RequestMapping("/api/audio")
@RequiredArgsConstructor
public class AudioController {

    private final MusicService musicService;
    private final ConcurrentHashMap<Long, byte[]> audioCache = new ConcurrentHashMap<>();

    @GetMapping("/{songId}")
    public ResponseEntity<byte[]> getAudio(@PathVariable Long songId) {
        try {
            Song song = musicService.getSongById(songId);
            byte[] audio = audioCache.computeIfAbsent(songId, id -> generateTone(song));
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"song-" + songId + ".wav\"")
                    .contentType(MediaType.parseMediaType("audio/wav"))
                    .body(audio);
        } catch (Exception e) {
            return ResponseEntity.notFound().build();
        }
    }

    private byte[] generateTone(Song song) {
        // Generate a short melodic WAV based on song metadata
        int sampleRate = 44100;
        double duration = 15.0; // 15 seconds
        int numSamples = (int) (sampleRate * duration);
        byte[] wavBytes = new byte[44 + numSamples * 2]; // 44-byte header + 16-bit samples

        // Create a simple melody from song ID and genre
        double baseFreq = 220 + (song.getId() % 24) * 10; // 220-450 Hz based on song ID
        String genre = song.getGenre() != null ? song.getGenre() : "Pop";

        // Apply genre filter (simulated)
        double filter = switch (genre) {
            case "Rock", "Grunge" -> 1.2;
            case "Jazz", "Soul" -> 0.8;
            case "Hip-Hop", "R&B" -> 0.6;
            case "Classical", "Folk" -> 0.7;
            default -> 1.0;
        };

        // Write WAV header (PCM 16-bit mono)
        writeWavHeader(wavBytes, sampleRate, numSamples);

        // Generate samples with simple melody pattern
        for (int i = 0; i < numSamples; i++) {
            double t = (double) i / sampleRate;
            // Simple melody: cycle through 3 notes every 2 seconds
            int noteIndex = (int) (t / 2) % 3;
            double freq = baseFreq * (noteIndex == 0 ? 1.0 : noteIndex == 1 ? 1.25 : 1.5);
            // Generate tone with harmonics
            double sample = Math.sin(2 * Math.PI * freq * t) * 0.4 * filter
                          + Math.sin(2 * Math.PI * freq * 2 * t) * 0.15 * filter
                          + Math.sin(2 * Math.PI * freq * 3 * t) * 0.05 * filter;
            // Apply fade in/out
            double fade = Math.min(1.0, Math.min(t / 0.1, (duration - t) / 0.1));
            sample *= fade;
            // Clamp and convert to 16-bit
            sample = Math.max(-1.0, Math.min(1.0, sample));
            short val = (short) (sample * Short.MAX_VALUE);
            int pos = 44 + i * 2;
            wavBytes[pos] = (byte) (val & 0xFF);
            wavBytes[pos + 1] = (byte) ((val >> 8) & 0xFF);
        }

        return wavBytes;
    }

    private void writeWavHeader(byte[] header, int sampleRate, int numSamples) {
        int byteRate = sampleRate * 2; // 16-bit mono = 2 bytes per sample
        int dataSize = numSamples * 2;

        // RIFF header
        header[0] = 'R'; header[1] = 'I'; header[2] = 'F'; header[3] = 'F';
        writeInt(header, 4, 36 + dataSize);
        header[8] = 'W'; header[9] = 'A'; header[10] = 'V'; header[11] = 'E';

        // fmt chunk
        header[12] = 'f'; header[13] = 'm'; header[14] = 't'; header[15] = ' ';
        writeInt(header, 16, 16); // chunk size
        writeShort(header, 20, 1); // PCM format
        writeShort(header, 22, 1); // mono
        writeInt(header, 24, sampleRate);
        writeInt(header, 28, byteRate);
        writeShort(header, 32, 2); // block align
        writeShort(header, 34, 16); // bits per sample

        // data chunk
        header[36] = 'd'; header[37] = 'a'; header[38] = 't'; header[39] = 'a';
        writeInt(header, 40, dataSize);
    }

    private void writeInt(byte[] buf, int offset, int value) {
        buf[offset] = (byte) (value & 0xFF);
        buf[offset + 1] = (byte) ((value >> 8) & 0xFF);
        buf[offset + 2] = (byte) ((value >> 16) & 0xFF);
        buf[offset + 3] = (byte) ((value >> 24) & 0xFF);
    }

    private void writeShort(byte[] buf, int offset, int value) {
        buf[offset] = (byte) (value & 0xFF);
        buf[offset + 1] = (byte) ((value >> 8) & 0xFF);
    }
}

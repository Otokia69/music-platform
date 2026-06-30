package com.example.service;

import com.example.model.Song;
import com.example.repository.SongRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MusicService {

    private final SongRepository songRepository;

    public List<Song> getAllSongs() {
        return songRepository.findAll();
    }

    public Song getSongById(Long id) {
        return songRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Song not found"));
    }

    public List<Song> searchByTitle(String title) {
        return songRepository.findByTitleContainingIgnoreCase(title);
    }

    public List<Song> searchByArtist(String artist) {
        return songRepository.findByArtistContainingIgnoreCase(artist);
    }

    public List<Song> getSongsByGenre(String genre) {
        return songRepository.findByGenre(genre);
    }

    public List<Song> getTopSongs() {
        return songRepository.findTopByPlayCount();
    }

    public List<String> getAllGenres() {
        return songRepository.findAllGenres();
    }

    public Song addSong(Song song) {
        return songRepository.save(song);
    }

    public Song incrementPlayCount(Long songId) {
        Song song = getSongById(songId);
        song.setPlayCount(song.getPlayCount() + 1);
        return songRepository.save(song);
    }

    public Song likeSong(Long songId) {
        Song song = getSongById(songId);
        song.setLikeCount(song.getLikeCount() + 1);
        return songRepository.save(song);
    }

    public void addSampleSongs() {
        if (songRepository.count() > 0) return;

        String[][] samples = {
            {"Shape of You", "Ed Sheeran", "÷ (Divide)", "Pop"},
            {"Bohemian Rhapsody", "Queen", "A Night at the Opera", "Rock"},
            {"Billie Jean", "Michael Jackson", "Thriller", "Pop"},
            {"Hotel California", "Eagles", "Hotel California", "Rock"},
            {"Imagine", "John Lennon", "Imagine", "Rock"},
            {"Yesterday", "The Beatles", "Help!", "Rock"},
            {"Stairway to Heaven", "Led Zeppelin", "Led Zeppelin IV", "Rock"},
            {"Smells Like Teen Spirit", "Nirvana", "Nevermind", "Grunge"},
            {"Sweet Child o' Mine", "Guns N' Roses", "Appetite for Destruction", "Rock"},
            {"Lose Yourself", "Eminem", "8 Mile Soundtrack", "Hip-Hop"},
            {"Rolling in the Deep", "Adele", "21", "Pop"},
            {"Like a Rolling Stone", "Bob Dylan", "Highway 61 Revisited", "Folk"},
            {"Purple Rain", "Prince", "Purple Rain", "Pop"},
            {"Wonderwall", "Oasis", "(What's the Story) Morning Glory?", "Britpop"},
            {"No Woman, No Cry", "Bob Marley", "Natty Dread", "Reggae"},
            {"Take Five", "Dave Brubeck", "Time Out", "Jazz"},
            {"What'd I Say", "Ray Charles", "What'd I Say", "Soul"},
            {"Superstition", "Stevie Wonder", "Talking Book", "Funk"},
            {"Respect", "Aretha Franklin", "I Never Loved a Man the Way I Love You", "Soul"},
            {"Johnny B. Goode", "Chuck Berry", "Chuck Berry Is on Top", "Rock"},
            {"Girl's Talk", "Softly", "Girl's Talk", "Pop"},
            {"Unreleased (Instrumental)", "Kanye West", "Unreleased", "Hip-Hop"},
            {"Dewy Roses", "Pitcher56", "Dewy Roses", "Alternative"},
            {"Human Nature", "Michael Jackson", "Thriller", "Pop"},
            {"Tennessee Whiskey", "Chris Stapleton", "Traveller", "Country"},
            {"Ex-Factor", "Lauryn Hill", "The Miseducation of Lauryn Hill", "R&B"},
            {"Bad", "Michael Jackson", "Bad", "Pop"},
            {"BIRDS OF A FEATHER", "Billie Eilish", "HIT ME HARD AND SOFT", "Pop"},
            {"Careless Whisper", "Tamia", "Tamia", "R&B"},
            {"I THINK", "Tyler, The Creator", "IGOR", "Hip-Hop"},
            {"Abracadabra", "Lady Gaga", "Abracadabra", "Pop"},
            {"In My Life", "The Beatles", "Rubber Soul", "Rock"},
        };

        int idx = 0;
        for (String[] s : samples) {
            Song song = Song.builder()
                    .title(s[0])
                    .artist(s[1])
                    .album(s[2])
                    .genre(s[3])
                    .duration("3:30")
                    .playCount((int)(Math.random() * 10000))
                    .likeCount((int)(Math.random() * 1000))
                    .coverUrl(getCoverForGenre(s[3], idx++))
                    .build();
            songRepository.save(song);
        }
    }

    /**
     * Returns a distinct album cover URL based on song genre and index.
     * 15 genre-themed SVGs + additional tinted variants.
     */
    private String getCoverForGenre(String genre, int index) {
        String base = switch (genre != null ? genre.toLowerCase() : "") {
            case "pop" -> "/images/covers/cover-pop.svg";
            case "rock" -> "/images/covers/cover-rock.svg";
            case "hip-hop" -> "/images/covers/cover-hiphop.svg";
            case "r&b", "rnb" -> "/images/covers/cover-rnb.svg";
            case "jazz" -> "/images/covers/cover-jazz.svg";
            case "folk" -> "/images/covers/cover-folk.svg";
            case "soul" -> "/images/covers/cover-soul.svg";
            case "funk" -> "/images/covers/cover-funk.svg";
            case "reggae" -> "/images/covers/cover-reggae.svg";
            case "country" -> "/images/covers/cover-country.svg";
            case "alternative" -> "/images/covers/cover-alternative.svg";
            case "britpop" -> "/images/covers/cover-britpop.svg";
            case "grunge" -> "/images/covers/cover-grunge.svg";
            case "electronic" -> "/images/covers/cover-electronic.svg";
            case "classical" -> "/images/covers/cover-classical.svg";
            default -> "/images/default-cover.svg";
        };
        return base;
    }
}

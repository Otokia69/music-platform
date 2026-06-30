package com.example.dto;

import lombok.Data;

@Data
public class SongDTO {
    private Long id;
    private String title;
    private String artist;
    private String album;
    private String coverUrl;
    private String audioUrl;
    private String duration;
    private String genre;
    private Integer playCount;
    private Integer likeCount;
}

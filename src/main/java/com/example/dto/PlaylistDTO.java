package com.example.dto;

import lombok.Data;
import java.util.Set;

@Data
public class PlaylistDTO {
    private Long id;
    private String name;
    private String description;
    private String coverUrl;
    private String username;
    private Boolean isPublic;
    private int songCount;
    private Set<SongDTO> songs;
}

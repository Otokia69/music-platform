package com.example.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "listening_history")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ListeningHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "song_id", nullable = false)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Song song;

    @Builder.Default
    @Column(nullable = false)
    private Integer playCount = 1;

    @Builder.Default
    private LocalDateTime lastPlayedAt = LocalDateTime.now();

    @Builder.Default
    private LocalDateTime firstPlayedAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        if (firstPlayedAt == null) firstPlayedAt = LocalDateTime.now();
        if (lastPlayedAt == null) lastPlayedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        lastPlayedAt = LocalDateTime.now();
    }
}

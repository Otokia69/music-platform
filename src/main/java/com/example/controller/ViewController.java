package com.example.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ViewController {

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String register() {
        return "register";
    }

    @GetMapping("/dashboard")
    public String dashboard() {
        return "dashboard";
    }

    @GetMapping("/library")
    public String library() {
        return "library";
    }

    @GetMapping("/playlist")
    public String playlist() {
        return "playlist";
    }

    @GetMapping("/playlist/{id}")
    public String playlistDetail() {
        return "playlist-detail";
    }

    @GetMapping("/recommendations")
    public String recommendations() {
        return "recommendations";
    }

    @GetMapping("/convert")
    public String convert() {
        return "convert";
    }

    @GetMapping("/favorites")
    public String favorites() {
        return "favorites";
    }

    @GetMapping("/drag-play")
    public String dragPlay() {
        return "drag-play";
    }
}

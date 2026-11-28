package com.YoutubeMcp.YoutubeMcp.playlist;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import tools.jackson.databind.ObjectMapper;

@Configuration
@Profile("youtube")
public class PlaylistConfiguration {

    @Bean
    PlaylistProposals playlistProposals(ObjectMapper mapper,
            @Value("${youtube.playlist.state-file:.local/youtube-playlist-proposals.json}") String stateFile,
            @Value("${youtube.playlist.proposal-lifetime:PT30M}") Duration lifetime) {
        return new PlaylistProposals(Clock.systemUTC(), lifetime, Path.of(stateFile), mapper);
    }
}
